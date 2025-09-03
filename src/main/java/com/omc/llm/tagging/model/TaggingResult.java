package com.omc.llm.tagging.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.fasterxml.jackson.annotation.JsonInclude;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;


@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TaggingResult {
    private String requestId;
    private Set<String> explicitTags;        // Tags trực tiếp từ content
    private Set<String> implicitTags;        // Tags suy luận từ context
    private Set<String> contextualTags;      // Tags từ AI reasoning
    private Set<String> semanticTags;        // Tags từ semantic similarity
    private Set<String> phobertTags;         // Tags từ PhoBERT
    private Set<String> vnCoreTags;          // Tags từ VnCoreNLP
    private double relevanceScore;
    private double confidenceScore;
    private Map<String, Double> tagScores;   // Score cho từng tag
    private ProcessingMetaData metadata;
    private LocalDateTime createdAt;
}