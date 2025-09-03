package com.omc.llm.tagging.service;

import com.omc.llm.tagging.model.ProcessingMetaData;
import com.omc.llm.tagging.model.ProductCategory;
import com.omc.llm.tagging.model.TaggingRequest;
import com.omc.llm.tagging.model.TaggingResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class VietnameseTaggingService {

    private final VnCoreNLPService vnCoreNLPService;
    private final RealVnCoreNLPService smartVietnameseProcessor;
    private final PhoBERTService phoBERTService;
    private final LLMTaggingService llmTaggingService;
    private final CacheService cacheService;

    public TaggingResult generateOptimalTags(TaggingRequest request) {
        long startTime = System.currentTimeMillis();

        // Generate unique request ID
        String requestId = UUID.randomUUID().toString();
        request.setRequestId(requestId);

        log.info("Starting tag generation for request: {}", requestId);

        // Check cache first
        TaggingResult cachedResult = cacheService.getCachedTags(request);
        if (cachedResult != null) {
            log.info("Returning cached result for request: {}", requestId);
            cachedResult.getMetadata().setFromCache(true);
            return cachedResult;
        }

        TaggingResult result = TaggingResult.builder()
                .requestId(requestId)
                .createdAt(LocalDateTime.now())
                .explicitTags(new HashSet<>())
                .implicitTags(new HashSet<>())
                .contextualTags(new HashSet<>())
                .semanticTags(new HashSet<>())
                .phobertTags(new HashSet<>())
                .vnCoreTags(new HashSet<>())
                .tagScores(new HashMap<>())
                .build();

        ProcessingMetaData metadata = ProcessingMetaData.builder()
                .processingStrategy("hybrid-tier1")
                .debugInfo(new HashMap<>())
                .build();

        try {
            // Phase 1: Fast local processing (VnCoreNLP)
            CompletableFuture<Set<String>> vnCoreTask = CompletableFuture.supplyAsync(() -> {
                try {
                    metadata.setUsedVnCore(true);
                    
                    // Use Smart Vietnamese Processor if available, fallback to basic service
                    Set<String> vnCoreTags;
                    if (smartVietnameseProcessor.isVnCoreNLPAvailable()) {
                        vnCoreTags = smartVietnameseProcessor.extractVietnameseTags(
                                request.getUserSearchQuery() + " " + request.getProductContent()
                        );
                        log.debug("Smart Vietnamese Processor extracted {} tags", vnCoreTags.size());
                    } else {
                        vnCoreTags = vnCoreNLPService.extractBasicTags(
                                request.getUserSearchQuery() + " " + request.getProductContent()
                        );
                        log.debug("Basic VnCoreNLP extracted {} tags", vnCoreTags.size());
                    }
                    
                    return vnCoreTags;
                } catch (Exception e) {
                    log.error("VnCoreNLP processing failed", e);
                    return Collections.emptySet();
                }
            });

            // Phase 2: PhoBERT processing (parallel)
            CompletableFuture<Set<String>> phobertTask = CompletableFuture.supplyAsync(() -> {
                try {
                    metadata.setUsedPhoBERT(true);
                    Set<String> phobertTags = phoBERTService.extractSemanticTags(
                            request.getProductContent()
                    );
                    log.debug("PhoBERT extracted {} tags", phobertTags.size());
                    return phobertTags;
                } catch (Exception e) {
                    log.error("PhoBERT processing failed", e);
                    return Collections.emptySet();
                }
            });

            // Phase 3: LLM processing (only if needed)
            CompletableFuture<TaggingResult> llmTask = null;
            if (needsDeepContextAnalysis(request)) {
                llmTask = llmTaggingService.generateContextualTagsAsync(request);
                metadata.setUsedGPT4(true);
            }

            // Wait for fast processing to complete
            Set<String> vnCoreTags = vnCoreTask.get(30, TimeUnit.SECONDS);
            result.setVnCoreTags(vnCoreTags);
            result.getExplicitTags().addAll(vnCoreTags);

            Set<String> phobertTags = phobertTask.get(30, TimeUnit.SECONDS);
            result.setPhobertTags(phobertTags);
            result.getSemanticTags().addAll(phobertTags);

            // Process LLM results if available
            if (llmTask != null) {
                try {
                    TaggingResult llmResult = llmTask.get(30, TimeUnit.SECONDS);
                    if (llmResult != null) {
                        result.getContextualTags().addAll(llmResult.getContextualTags());
                        result.getImplicitTags().addAll(llmResult.getImplicitTags());
                        result.getSemanticTags().addAll(llmResult.getSemanticTags());

                        if (llmResult.getTagScores() != null) {
                            result.getTagScores().putAll(llmResult.getTagScores());
                        }

                        result.setConfidenceScore(llmResult.getConfidenceScore());
                    }
                } catch (Exception e) {
                    log.warn("LLM processing timeout or failed, using local results only", e);
                    metadata.setUsedGPT4(false);
                }
            }

            // Phase 4: Post-processing and scoring
            postProcessTags(result, request);
            calculateRelevanceScore(result, request);

        } catch (Exception e) {
            log.error("Error in tag generation pipeline", e);
        }

        // Set metadata
        long processingTime = System.currentTimeMillis() - startTime;
        metadata.setProcessingTimeMs(processingTime);
        result.setMetadata(metadata);

        // Cache result
        cacheService.cacheTaggingResult(request, result);

        log.info("Tag generation completed for request: {} in {}ms",
                requestId, processingTime);

        return result;
    }

    private boolean needsDeepContextAnalysis(TaggingRequest request) {
        // Determine if we need expensive LLM processing
        String query = request.getUserSearchQuery();
        
        // Handle null query
        if (query == null || query.trim().isEmpty()) {
            return false;
        }

        // Use LLM if:
        // 1. Complex query (multiple criteria)
        // 2. Ambiguous terms
        // 3. Requires inference
        // 4. High-value product

        return query.split(" ").length > 5 ||
                containsAmbiguousTerms(query) ||
                request.isRequiresDeepAnalysis() ||
                isHighValueProduct(request);
    }

    private boolean containsAmbiguousTerms(String query) {
        if (query == null || query.trim().isEmpty()) {
            return false;
        }
        
        Set<String> ambiguousTerms = Set.of(
                "sang trọng", "cao cấp", "đẹp", "tốt", "chất lượng",
                "phù hợp", "thích hợp", "gần", "xa", "thuận tiện"
        );

        String lowerQuery = query.toLowerCase();
        return ambiguousTerms.stream().anyMatch(lowerQuery::contains);
    }

    private boolean isHighValueProduct(TaggingRequest request) {
        // Check if this is a high-value product that deserves premium processing
        String content = request.getProductContent();
        if (content == null || content.trim().isEmpty()) {
            return false;
        }
        
        String lowerContent = content.toLowerCase();
        return lowerContent.contains("luxury") ||
                lowerContent.contains("premium") ||
                lowerContent.contains("cao cấp") ||
                lowerContent.contains("sang trọng");
    }

    private void postProcessTags(TaggingResult result, TaggingRequest request) {
        // Clean and normalize tags
        Set<String> allTags = new HashSet<>();
        allTags.addAll(result.getExplicitTags());
        allTags.addAll(result.getImplicitTags());
        allTags.addAll(result.getContextualTags());
        allTags.addAll(result.getSemanticTags());

        // Remove duplicates, normalize, filter
        Set<String> cleanedTags = allTags.stream()
                .filter(Objects::nonNull)
                .map(String::toLowerCase)
                .map(String::trim)
                .filter(tag -> tag.length() > 1)
                .filter(tag -> !isStopWord(tag))
                .collect(Collectors.toSet());

        // Apply domain-specific rules
        cleanedTags = applyDomainRules(cleanedTags, request.getCategory());

        // Update result with cleaned tags
        result.setExplicitTags(cleanedTags);
    }

    private Set<String> applyDomainRules(Set<String> tags, ProductCategory category) {
        Set<String> enhancedTags = new HashSet<>(tags);

        if (category == ProductCategory.RESTAURANT) {
            // Add restaurant-specific implicit tags
            if (tags.contains("sang trọng")) {
                enhancedTags.addAll(Set.of("fine dining", "upscale", "formal"));
            }
            if (tags.contains("trẻ em")) {
                enhancedTags.addAll(Set.of("family restaurant", "kid menu", "spacious"));
            }
        }

        return enhancedTags;
    }

    private void calculateRelevanceScore(TaggingResult result, TaggingRequest request) {
        // Calculate overall relevance score
        double semanticScore = calculateSemanticRelevance(result, request);
        double tagCoverageScore = calculateTagCoverage(result, request);
        double confidenceScore = result.getConfidenceScore() > 0 ? result.getConfidenceScore() : 0.7;

        double relevanceScore = (semanticScore * 0.4) + (tagCoverageScore * 0.3) + (confidenceScore * 0.3);
        result.setRelevanceScore(Math.max(0.0, Math.min(1.0, relevanceScore)));
    }

    private double calculateSemanticRelevance(TaggingResult result, TaggingRequest request) {
        // Use PhoBERT to calculate semantic similarity if available
        try {
            String allTags = String.join(" ", result.getExplicitTags());
            return phoBERTService.calculateSemanticSimilarity(
                    request.getUserSearchQuery(),
                    allTags
            );
        } catch (Exception e) {
            return 0.7; // Default score
        }
    }

    private double calculateTagCoverage(TaggingResult result, TaggingRequest request) {
        // Calculate how well tags cover the query terms
        String[] queryTerms = request.getUserSearchQuery().toLowerCase().split("\\s+");
        Set<String> allTags = new HashSet<>();
        allTags.addAll(result.getExplicitTags());
        allTags.addAll(result.getImplicitTags());
        allTags.addAll(result.getContextualTags());

        int coveredTerms = 0;
        for (String term : queryTerms) {
            if (allTags.stream().anyMatch(tag -> tag.contains(term) || term.contains(tag))) {
                coveredTerms++;
            }
        }

        return queryTerms.length > 0 ? (double) coveredTerms / queryTerms.length : 0.0;
    }

    private boolean isStopWord(String word) {
        Set<String> stopWords = Set.of(
                "là", "và", "của", "có", "được", "này", "đó", "một", "các",
                "cho", "với", "từ", "trong", "về", "đến", "khi", "mà", "như"
        );
        return stopWords.contains(word);
    }
}