package com.omc.llm.tagging.model;

public enum TagType {
    EXPLICIT,       // Từ content trực tiếp
    IMPLICIT,       // Suy luận từ context
    CONTEXTUAL,     // Từ AI reasoning
    SEMANTIC        // Từ semantic similarity
}
