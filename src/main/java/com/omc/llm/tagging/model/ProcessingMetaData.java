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
public class ProcessingMetaData {
    private long processingTimeMs;
    private boolean usedPhoBERT;
    private boolean usedGPT4;
    private boolean usedClaude;
    private boolean usedVnCore;
    private boolean fromCache;
    private String processingStrategy;
    private Map<String, Object> debugInfo;
}
