package com.omc.llm.tagging.controller;

import com.omc.llm.tagging.model.TaggingRequest;
import com.omc.llm.tagging.model.TaggingResult;
import com.omc.llm.tagging.service.VietnameseTaggingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/tagging")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class TaggingController {

    private final VietnameseTaggingService taggingService;

    @PostMapping("/generate")
    public ResponseEntity<TaggingResult> generateTags(
            @RequestBody TaggingRequest request) {

        log.info("Received tagging request: query='{}', content length={}",
                request.getUserSearchQuery(),
                request.getProductContent() != null ? request.getProductContent().length() : 0);

        try {
            TaggingResult result = taggingService.generateOptimalTags(request);

            log.info("Generated {} total tags for request {}",
                    result.getExplicitTags().size() + result.getImplicitTags().size() +
                            result.getContextualTags().size() + result.getSemanticTags().size(),
                    result.getRequestId());

            return ResponseEntity.ok(result);

        } catch (Exception e) {
            log.error("Error processing tagging request", e);
            return ResponseEntity.internalServerError()
                    .body(TaggingResult.builder()
                            .requestId(request.getRequestId())
                            .relevanceScore(0.0)
                            .confidenceScore(0.0)
                            .build());
        }
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> healthCheck() {
        return ResponseEntity.ok(Map.of(
                "status", "healthy",
                "timestamp", System.currentTimeMillis(),
                "service", "vietnamese-tagging-service"
        ));
    }

    @PostMapping("/bulk")
    public ResponseEntity<Map<String, TaggingResult>> generateBulkTags(
            @RequestBody Map<String, TaggingRequest> requests) {

        log.info("Received bulk tagging request with {} items", requests.size());

        Map<String, TaggingResult> results = requests.entrySet()
                .parallelStream()
                .collect(java.util.stream.Collectors.toConcurrentMap(
                        Map.Entry::getKey,
                        entry -> taggingService.generateOptimalTags(entry.getValue())
                ));

        return ResponseEntity.ok(results);
    }
}
