package com.omc.llm.tagging.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request model for tagging generation
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaggingRequest {
    
    @NotBlank(message = "User search query is required")
    @Size(max = 500, message = "Search query must not exceed 500 characters")
    private String userSearchQuery;
    
    @NotBlank(message = "Product content is required")
    @Size(max = 2000, message = "Product content must not exceed 2000 characters")
    private String productContent;
    
    // Optional parameters
    @Builder.Default
    private Integer maxTags = 10;
    @Builder.Default
    private Double confidenceThreshold = 0.3;
    @Builder.Default
    private Boolean includeSemanticTags = true;
    @Builder.Default
    private Boolean includeEntityTags = true;
}
