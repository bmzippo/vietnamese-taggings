package com.omc.llm.tagging.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Bulk tagging request model
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkTaggingRequest {
    
    private Map<String, TaggingRequest> requests;
    @Builder.Default
    private Boolean enableParallelProcessing = true;
}
