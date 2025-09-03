package com.omc.llm.tagging.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.fasterxml.jackson.annotation.JsonInclude;

import jakarta.persistence.*;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TaggingRequest {
    private String userSearchQuery;
    private String productContent;
    private String productTitle;
    private ProductCategory category;
    private Map<String, Object> context;
    private boolean requiresDeepAnalysis;
    private String requestId;
}
