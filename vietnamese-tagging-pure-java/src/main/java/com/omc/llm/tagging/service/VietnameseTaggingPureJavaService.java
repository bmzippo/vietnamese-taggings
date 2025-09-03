package com.omc.llm.tagging.service;

import com.omc.llm.tagging.model.TaggingRequest;
import com.omc.llm.tagging.model.TaggingResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Main Vietnamese Tagging Service - Pure Java Edition
 * Combines PhoBERT ONNX and Stanford CoreNLP for comprehensive tagging
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VietnameseTaggingPureJavaService {

    private final PhoBertOnnxService phoBertService;
    private final StanfordVietnameseNlpService nlpService;

    /**
     * Generate tags for Vietnamese product using pure Java AI models
     */
    @Cacheable(value = "taggingCache", key = "#request.userSearchQuery + '_' + #request.productContent.hashCode()")
    public TaggingResult generateTags(TaggingRequest request) {
        long startTime = System.currentTimeMillis();
        
        try {
            log.info("🏷️ Generating tags for query: {}", request.getUserSearchQuery());
            
            // Validate input
            validateRequest(request);
            
            // Process in parallel using CompletableFuture
            CompletableFuture<List<String>> semanticTagsFuture = CompletableFuture.supplyAsync(() -> 
                extractSemanticTags(request)
            );
            
            CompletableFuture<List<TaggingResult.EntityTag>> entityTagsFuture = CompletableFuture.supplyAsync(() -> 
                extractEntityTags(request)
            );
            
            CompletableFuture<List<String>> nlpTagsFuture = CompletableFuture.supplyAsync(() -> 
                extractNlpTags(request)
            );
            
            // Wait for all tasks to complete
            CompletableFuture<Void> allTasks = CompletableFuture.allOf(
                semanticTagsFuture, entityTagsFuture, nlpTagsFuture
            );
            
            allTasks.join();
            
            // Combine results
            List<String> semanticTags = semanticTagsFuture.get();
            List<TaggingResult.EntityTag> entityTags = entityTagsFuture.get();
            List<String> nlpTags = nlpTagsFuture.get();
            
            // Merge and deduplicate explicit tags
            Set<String> allTags = new HashSet<>();
            allTags.addAll(semanticTags);
            allTags.addAll(nlpTags);
            
            List<String> explicitTags = allTags.stream()
                    .filter(tag -> tag.length() > 1)
                    .distinct()
                    .sorted()
                    .limit(request.getMaxTags())
                    .collect(Collectors.toList());
            
            // Convert semantic tags to structured format
            List<TaggingResult.SemanticTag> structuredSemanticTags = semanticTags.stream()
                    .map(tag -> TaggingResult.SemanticTag.builder()
                            .tag(tag)
                            .confidence(0.8)
                            .source("phobert-onnx")
                            .build())
                    .collect(Collectors.toList());
            
            long processingTime = System.currentTimeMillis() - startTime;
            
            // Build result
            TaggingResult result = TaggingResult.builder()
                    .explicitTags(explicitTags)
                    .semanticTags(structuredSemanticTags)
                    .entityTags(entityTags)
                    .metadata(TaggingResult.ProcessingMetadata.builder()
                            .processingTimeMs(processingTime)
                            .timestamp(LocalDateTime.now())
                            .modelVersion("pure-java-1.0")
                            .statistics(buildStatistics(explicitTags, semanticTags, entityTags))
                            .fromCache(false)
                            .build())
                    .build();
            
            log.info("✅ Generated {} explicit tags, {} semantic tags, {} entity tags in {}ms", 
                    explicitTags.size(), semanticTags.size(), entityTags.size(), processingTime);
            
            return result;
            
        } catch (Exception e) {
            log.error("❌ Error generating tags", e);
            throw new RuntimeException("Failed to generate tags", e);
        }
    }

    /**
     * Extract semantic tags using PhoBERT ONNX
     */
    private List<String> extractSemanticTags(TaggingRequest request) {
        try {
            if (!phoBertService.isReady()) {
                log.warn("⚠️ PhoBERT service not ready, skipping semantic analysis");
                return new ArrayList<>();
            }
            
            return phoBertService.extractSemanticTags(
                    request.getUserSearchQuery(), 
                    request.getProductContent()
            );
            
        } catch (Exception e) {
            log.error("Error extracting semantic tags", e);
            return new ArrayList<>();
        }
    }

    /**
     * Extract entity tags using Stanford CoreNLP
     */
    private List<TaggingResult.EntityTag> extractEntityTags(TaggingRequest request) {
        try {
            if (!nlpService.isReady()) {
                log.warn("⚠️ NLP service not ready, skipping entity extraction");
                return new ArrayList<>();
            }
            
            String combinedText = request.getUserSearchQuery() + " " + request.getProductContent();
            List<StanfordVietnameseNlpService.EntityResult> entities = nlpService.extractEntities(combinedText);
            
            return entities.stream()
                    .filter(entity -> entity.getConfidence() > request.getConfidenceThreshold())
                    .map(entity -> TaggingResult.EntityTag.builder()
                            .entity(entity.getText())
                            .type(entity.getNerTag())
                            .confidence(entity.getConfidence())
                            .startPosition(entity.getStartPosition())
                            .endPosition(entity.getEndPosition())
                            .build())
                    .collect(Collectors.toList());
            
        } catch (Exception e) {
            log.error("Error extracting entity tags", e);
            return new ArrayList<>();
        }
    }

    /**
     * Extract NLP-based tags using Stanford CoreNLP
     */
    private List<String> extractNlpTags(TaggingRequest request) {
        try {
            if (!nlpService.isReady()) {
                log.warn("⚠️ NLP service not ready, skipping NLP analysis");
                return new ArrayList<>();
            }
            
            return nlpService.extractTags(
                    request.getUserSearchQuery(), 
                    request.getProductContent()
            );
            
        } catch (Exception e) {
            log.error("Error extracting NLP tags", e);
            return new ArrayList<>();
        }
    }

    /**
     * Validate tagging request
     */
    private void validateRequest(TaggingRequest request) {
        if (request.getUserSearchQuery() == null || request.getUserSearchQuery().trim().isEmpty()) {
            throw new IllegalArgumentException("User search query is required");
        }
        
        if (request.getProductContent() == null || request.getProductContent().trim().isEmpty()) {
            throw new IllegalArgumentException("Product content is required");
        }
        
        if (request.getMaxTags() == null || request.getMaxTags() < 1) {
            request.setMaxTags(10);
        }
        
        if (request.getConfidenceThreshold() == null) {
            request.setConfidenceThreshold(0.3);
        }
    }

    /**
     * Build statistics for processing metadata
     */
    private Map<String, Object> buildStatistics(List<String> explicitTags, 
                                               List<String> semanticTags, 
                                               List<TaggingResult.EntityTag> entityTags) {
        Map<String, Object> stats = new HashMap<>();
        stats.put("explicitTagCount", explicitTags.size());
        stats.put("semanticTagCount", semanticTags.size());
        stats.put("entityTagCount", entityTags.size());
        stats.put("phoBertReady", phoBertService.isReady());
        stats.put("nlpReady", nlpService.isReady());
        stats.put("modelType", "pure-java");
        
        // Add model-specific statistics
        stats.putAll(phoBertService.getStatistics());
        stats.putAll(nlpService.getStatistics());
        
        return stats;
    }

    /**
     * Check if service is ready
     */
    public boolean isReady() {
        return phoBertService.isReady() || nlpService.isReady();
    }

    /**
     * Get service health status
     */
    public Map<String, Object> getHealthStatus() {
        Map<String, Object> health = new HashMap<>();
        health.put("status", isReady() ? "healthy" : "unhealthy");
        health.put("timestamp", LocalDateTime.now());
        
        Map<String, Object> services = new HashMap<>();
        services.put("phobert", Map.of(
                "ready", phoBertService.isReady(),
                "type", "onnx-runtime"
        ));
        services.put("nlp", Map.of(
                "ready", nlpService.isReady(),
                "type", "stanford-corenlp"
        ));
        
        health.put("services", services);
        health.put("version", "pure-java-1.0");
        
        return health;
    }
}
