package com.omc.llm.tagging.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.fasterxml.jackson.annotation.JsonInclude;

import jakarta.persistence.*;
import java.time.LocalDateTime;


@Entity
@Table(name = "cached_tags")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CachedTag {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String queryHash;

    @Lob
    private String tagsJson;

    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
}