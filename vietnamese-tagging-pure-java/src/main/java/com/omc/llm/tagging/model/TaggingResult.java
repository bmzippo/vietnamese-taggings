package com.omc.llm.tagging.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Response model for tagging generation
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaggingResult {
    
    private List<String> explicitTags;
    private List<SemanticTag> semanticTags;
    private List<EntityTag> entityTags;
    private ProcessingMetadata metadata;
    
    /**
     * Semantic tag with confidence score
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SemanticTag {
        private String tag;
        private Double confidence;
        private String source; // "phobert", "corenlp", "combined"
    }
    
    /**
     * Named entity tag
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EntityTag {
        private String entity;
        private String type; // PERSON, ORGANIZATION, LOCATION, etc.
        private Double confidence;
        private Integer startPosition;
        private Integer endPosition;
    }
    
    /**
     * Processing metadata
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProcessingMetadata {
        private Long processingTimeMs;
        private LocalDateTime timestamp;
        private String modelVersion;
        private Map<String, Object> statistics;
        private Boolean fromCache;
    }
}
