package com.omc.llm.tagging.service;

import edu.stanford.nlp.ling.CoreAnnotations;
import edu.stanford.nlp.ling.CoreLabel;
import edu.stanford.nlp.pipeline.Annotation;
import edu.stanford.nlp.pipeline.StanfordCoreNLP;
import edu.stanford.nlp.util.CoreMap;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.*;

/**
 * Stanford CoreNLP Service for Vietnamese NLP
 * Provides tokenization, POS tagging, and NER
 */
@Slf4j
@Service
public class StanfordVietnameseNlpService {

    @Value("${ai.models.corenlp.language:vi}")
    private String language;

    private StanfordCoreNLP pipeline;

    @PostConstruct
    public void initialize() {
        try {
            log.info("🤖 Initializing Stanford CoreNLP for Vietnamese...");
            
            // Configure Stanford CoreNLP for Vietnamese
            Properties props = new Properties();
            props.setProperty("annotators", "tokenize,ssplit,pos,lemma,ner");
            props.setProperty("tokenize.language", "vi");
            props.setProperty("pos.model", "edu/stanford/nlp/models/pos-tagger/vietnamese/vietnamese-bidirectional-distsim.tagger");
            props.setProperty("ner.model", "edu/stanford/nlp/models/ner/vietnamese.4class.distsim.crf.ser.gz");
            props.setProperty("ner.applyNumericClassifiers", "false");
            props.setProperty("ner.useSUTime", "false");
            
            pipeline = new StanfordCoreNLP(props);
            
            log.info("✅ Stanford CoreNLP Vietnamese initialized successfully");
            
        } catch (Exception e) {
            log.error("❌ Failed to initialize Stanford CoreNLP", e);
            // Fall back to English model if Vietnamese not available
            initializeFallbackPipeline();
        }
    }

    private void initializeFallbackPipeline() {
        try {
            log.warn("⚠️ Falling back to English CoreNLP model...");
            
            Properties props = new Properties();
            props.setProperty("annotators", "tokenize,ssplit,pos,lemma,ner");
            
            pipeline = new StanfordCoreNLP(props);
            
            log.info("✅ Fallback CoreNLP pipeline initialized");
            
        } catch (Exception e) {
            log.error("❌ Failed to initialize fallback pipeline", e);
            throw new RuntimeException("Cannot initialize any CoreNLP pipeline", e);
        }
    }

    @PreDestroy
    public void cleanup() {
        log.info("🧹 Cleaning up Stanford CoreNLP");
    }

    /**
     * Extract entities and linguistic features from Vietnamese text
     */
    public List<EntityResult> extractEntities(String text) {
        try {
            log.debug("🔍 Extracting entities from text: {}", text.substring(0, Math.min(text.length(), 100)));
            
            Annotation annotation = new Annotation(text);
            pipeline.annotate(annotation);
            
            List<EntityResult> entities = new ArrayList<>();
            
            List<CoreMap> sentences = annotation.get(CoreAnnotations.SentencesAnnotation.class);
            
            for (CoreMap sentence : sentences) {
                List<CoreLabel> tokens = sentence.get(CoreAnnotations.TokensAnnotation.class);
                
                for (CoreLabel token : tokens) {
                    String word = token.get(CoreAnnotations.TextAnnotation.class);
                    String pos = token.get(CoreAnnotations.PartOfSpeechAnnotation.class);
                    String ner = token.get(CoreAnnotations.NamedEntityTagAnnotation.class);
                    String lemma = token.get(CoreAnnotations.LemmaAnnotation.class);
                    
                    // Only include significant entities
                    if (isSignificantEntity(word, pos, ner)) {
                        entities.add(EntityResult.builder()
                                .text(word)
                                .posTag(pos)
                                .nerTag(ner)
                                .lemma(lemma)
                                .startPosition(token.beginPosition())
                                .endPosition(token.endPosition())
                                .confidence(calculateConfidence(pos, ner))
                                .build());
                    }
                }
            }
            
            log.debug("✅ Extracted {} entities", entities.size());
            return entities;
            
        } catch (Exception e) {
            log.error("❌ Error extracting entities", e);
            return new ArrayList<>();
        }
    }

    /**
     * Extract meaningful tags from Vietnamese text
     */
    public List<String> extractTags(String searchQuery, String productContent) {
        try {
            log.debug("🏷️ Extracting tags from search query and content");
            
            // Process both search query and product content
            List<EntityResult> queryEntities = extractEntities(searchQuery);
            List<EntityResult> contentEntities = extractEntities(productContent);
            
            Set<String> tags = new HashSet<>();
            
            // Extract tags from entities
            for (EntityResult entity : queryEntities) {
                tags.addAll(extractTagsFromEntity(entity, true)); // Higher weight for search query
            }
            
            for (EntityResult entity : contentEntities) {
                tags.addAll(extractTagsFromEntity(entity, false));
            }
            
            // Add Vietnamese-specific product tags
            tags.addAll(extractVietnameseProductTags(searchQuery + " " + productContent));
            
            List<String> result = new ArrayList<>(tags);
            Collections.shuffle(result); // Randomize order
            
            log.debug("✅ Extracted {} tags", result.size());
            return result.stream().limit(15).toList();
            
        } catch (Exception e) {
            log.error("❌ Error extracting tags", e);
            return new ArrayList<>();
        }
    }

    /**
     * Check if entity is significant for tagging
     */
    private boolean isSignificantEntity(String word, String pos, String ner) {
        if (word == null || word.length() < 2) return false;
        
        // Include nouns, proper nouns, and named entities
        if (pos != null && (pos.startsWith("N") || pos.startsWith("NNP"))) return true;
        
        // Include named entities
        if (ner != null && !ner.equals("O")) return true;
        
        // Include Vietnamese product-related words
        return isVietnameseProductWord(word);
    }

    /**
     * Extract tags from a single entity
     */
    private Set<String> extractTagsFromEntity(EntityResult entity, boolean fromSearchQuery) {
        Set<String> tags = new HashSet<>();
        
        String text = entity.getText().toLowerCase();
        
        // Add the entity itself if significant
        if (entity.getConfidence() > 0.5) {
            tags.add(text);
        }
        
        // Add lemma if different from text
        if (entity.getLemma() != null && !entity.getLemma().equals(text)) {
            tags.add(entity.getLemma().toLowerCase());
        }
        
        // Add NER-based tags
        if (entity.getNerTag() != null && !entity.getNerTag().equals("O")) {
            tags.add(mapNerToVietnamese(entity.getNerTag()));
        }
        
        // Add Vietnamese synonyms and variations
        tags.addAll(getVietnameseSynonyms(text));
        
        return tags;
    }

    /**
     * Extract Vietnamese product-specific tags
     */
    private Set<String> extractVietnameseProductTags(String text) {
        Set<String> tags = new HashSet<>();
        String lowerText = text.toLowerCase();
        
        // Vietnamese brand mappings
        Map<String, Set<String>> brandMappings = Map.of(
            "samsung", Set.of("samsung", "galaxy", "điện thoại samsung"),
            "iphone", Set.of("apple", "iphone", "ios", "điện thoại apple"),
            "nike", Set.of("nike", "giày nike", "thể thao nike"),
            "adidas", Set.of("adidas", "giày adidas", "thể thao adidas"),
            "sony", Set.of("sony", "tai nghe sony", "điện tử sony")
        );
        
        // Product category mappings
        Map<String, Set<String>> categoryMappings = Map.of(
            "áo", Set.of("thời trang", "quần áo", "may mặc"),
            "giày", Set.of("footwear", "giày dép", "thời trang"),
            "điện thoại", Set.of("smartphone", "mobile", "công nghệ"),
            "laptop", Set.of("máy tính", "computer", "công nghệ"),
            "túi", Set.of("bag", "phụ kiện", "thời trang")
        );
        
        // Vietnamese color mappings
        Map<String, Set<String>> colorMappings = Map.of(
            "đỏ", Set.of("red", "màu đỏ"),
            "xanh", Set.of("blue", "green", "màu xanh"),
            "vàng", Set.of("yellow", "màu vàng"),
            "đen", Set.of("black", "màu đen"),
            "trắng", Set.of("white", "màu trắng")
        );
        
        // Apply mappings
        for (Map.Entry<String, Set<String>> entry : brandMappings.entrySet()) {
            if (lowerText.contains(entry.getKey())) {
                tags.addAll(entry.getValue());
            }
        }
        
        for (Map.Entry<String, Set<String>> entry : categoryMappings.entrySet()) {
            if (lowerText.contains(entry.getKey())) {
                tags.addAll(entry.getValue());
            }
        }
        
        for (Map.Entry<String, Set<String>> entry : colorMappings.entrySet()) {
            if (lowerText.contains(entry.getKey())) {
                tags.addAll(entry.getValue());
            }
        }
        
        return tags;
    }

    /**
     * Check if word is Vietnamese product-related
     */
    private boolean isVietnameseProductWord(String word) {
        Set<String> productWords = Set.of(
            "áo", "quần", "giày", "túi", "mũ", "vớ", "găng",
            "điện", "thoại", "laptop", "máy", "tính", "tai", "nghe",
            "samsung", "apple", "nike", "adidas", "sony", "lg",
            "đỏ", "xanh", "vàng", "đen", "trắng", "tím", "hồng",
            "nam", "nữ", "trẻ", "em", "người", "lớn"
        );
        
        return productWords.contains(word.toLowerCase());
    }

    /**
     * Calculate confidence score for entity
     */
    private Double calculateConfidence(String pos, String ner) {
        double confidence = 0.5;
        
        // Higher confidence for proper nouns
        if (pos != null && pos.startsWith("NNP")) {
            confidence += 0.3;
        }
        
        // Higher confidence for named entities
        if (ner != null && !ner.equals("O")) {
            confidence += 0.2;
        }
        
        return Math.min(confidence, 1.0);
    }

    /**
     * Map NER tags to Vietnamese
     */
    private String mapNerToVietnamese(String nerTag) {
        return switch (nerTag) {
            case "PERSON" -> "người";
            case "ORGANIZATION" -> "tổ chức";
            case "LOCATION" -> "địa điểm";
            case "MISC" -> "khác";
            default -> nerTag.toLowerCase();
        };
    }

    /**
     * Get Vietnamese synonyms for a word
     */
    private Set<String> getVietnameseSynonyms(String word) {
        Map<String, Set<String>> synonyms = Map.of(
            "áo", Set.of("shirt", "top", "clothing"),
            "quần", Set.of("pants", "trousers", "bottom"),
            "giày", Set.of("shoes", "footwear"),
            "điện thoại", Set.of("smartphone", "mobile", "phone"),
            "laptop", Set.of("máy tính xách tay", "computer"),
            "túi", Set.of("bag", "handbag")
        );
        
        return synonyms.getOrDefault(word.toLowerCase(), Set.of());
    }

    /**
     * Check if service is ready
     */
    public boolean isReady() {
        return pipeline != null;
    }

    /**
     * Get service statistics
     */
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("language", language);
        stats.put("ready", isReady());
        return stats;
    }

    /**
     * Entity extraction result
     */
    public static class EntityResult {
        private String text;
        private String posTag;
        private String nerTag;
        private String lemma;
        private Integer startPosition;
        private Integer endPosition;
        private Double confidence;

        // Builder pattern
        public static EntityResultBuilder builder() {
            return new EntityResultBuilder();
        }

        // Getters
        public String getText() { return text; }
        public String getPosTag() { return posTag; }
        public String getNerTag() { return nerTag; }
        public String getLemma() { return lemma; }
        public Integer getStartPosition() { return startPosition; }
        public Integer getEndPosition() { return endPosition; }
        public Double getConfidence() { return confidence; }

        public static class EntityResultBuilder {
            private String text;
            private String posTag;
            private String nerTag;
            private String lemma;
            private Integer startPosition;
            private Integer endPosition;
            private Double confidence;

            public EntityResultBuilder text(String text) { this.text = text; return this; }
            public EntityResultBuilder posTag(String posTag) { this.posTag = posTag; return this; }
            public EntityResultBuilder nerTag(String nerTag) { this.nerTag = nerTag; return this; }
            public EntityResultBuilder lemma(String lemma) { this.lemma = lemma; return this; }
            public EntityResultBuilder startPosition(Integer startPosition) { this.startPosition = startPosition; return this; }
            public EntityResultBuilder endPosition(Integer endPosition) { this.endPosition = endPosition; return this; }
            public EntityResultBuilder confidence(Double confidence) { this.confidence = confidence; return this; }

            public EntityResult build() {
                EntityResult result = new EntityResult();
                result.text = this.text;
                result.posTag = this.posTag;
                result.nerTag = this.nerTag;
                result.lemma = this.lemma;
                result.startPosition = this.startPosition;
                result.endPosition = this.endPosition;
                result.confidence = this.confidence;
                return result;
            }
        }
    }
}
