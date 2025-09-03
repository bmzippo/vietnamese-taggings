package com.omc.llm.tagging.model;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.fasterxml.jackson.annotation.JsonInclude;

import jakarta.persistence.*;


@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SemanticTag {
    private String tag;
    private double confidence;
    private String source;  // phobert, gpt4, claude, vncore
    private TagType type;   // EXPLICIT, IMPLICIT, CONTEXTUAL, SEMANTIC
}