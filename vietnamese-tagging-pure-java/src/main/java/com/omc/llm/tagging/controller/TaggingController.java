package com.omc.llm.tagging.controller;

import com.omc.llm.tagging.model.BulkTaggingRequest;
import com.omc.llm.tagging.model.TaggingRequest;
import com.omc.llm.tagging.model.TaggingResult;
import com.omc.llm.tagging.service.VietnameseTaggingPureJavaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * REST Controller for Pure Java Vietnamese Tagging Service
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/tagging")
@RequiredArgsConstructor
@Validated
public class TaggingController {

    private final VietnameseTaggingPureJavaService taggingService;

    /**
     * Health check endpoint
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        try {
            Map<String, Object> health = taggingService.getHealthStatus();
            return ResponseEntity.ok(health);
        } catch (Exception e) {
            log.error("Health check failed", e);
            Map<String, Object> errorHealth = Map.of(
                    "status", "unhealthy",
                    "error", e.getMessage()
            );
            return ResponseEntity.status(503).body(errorHealth);
        }
    }

    /**
     * Generate tags for a single product
     */
    @PostMapping("/generate")
    public ResponseEntity<TaggingResult> generateTags(@Valid @RequestBody TaggingRequest request) {
        try {
            log.info("📨 Received tagging request for query: {}", request.getUserSearchQuery());
            
            TaggingResult result = taggingService.generateTags(request);
            
            log.info("✅ Generated tags successfully: {} explicit tags", 
                    result.getExplicitTags().size());
            
            return ResponseEntity.ok(result);
            
        } catch (IllegalArgumentException e) {
            log.warn("❌ Invalid request: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
            
        } catch (Exception e) {
            log.error("❌ Error processing tagging request", e);
            return ResponseEntity.status(500).build();
        }
    }

    /**
     * Generate tags for multiple products in bulk
     */
    @PostMapping("/bulk")
    public ResponseEntity<Map<String, TaggingResult>> bulkGenerateTags(
            @Valid @RequestBody BulkTaggingRequest bulkRequest) {
        try {
            log.info("📦 Received bulk tagging request for {} products", 
                    bulkRequest.getRequests().size());
            
            Map<String, TaggingResult> results = new ConcurrentHashMap<>();
            
            if (bulkRequest.getEnableParallelProcessing()) {
                // Process in parallel
                Map<String, CompletableFuture<TaggingResult>> futures = new HashMap<>();
                
                for (Map.Entry<String, TaggingRequest> entry : bulkRequest.getRequests().entrySet()) {
                    String productId = entry.getKey();
                    TaggingRequest request = entry.getValue();
                    
                    futures.put(productId, CompletableFuture.supplyAsync(() -> 
                            taggingService.generateTags(request)
                    ));
                }
                
                // Wait for all to complete
                for (Map.Entry<String, CompletableFuture<TaggingResult>> entry : futures.entrySet()) {
                    try {
                        results.put(entry.getKey(), entry.getValue().get());
                    } catch (Exception e) {
                        log.error("Error processing product {}", entry.getKey(), e);
                        // Create error result
                        TaggingResult errorResult = TaggingResult.builder()
                                .explicitTags(java.util.List.of())
                                .semanticTags(java.util.List.of())
                                .entityTags(java.util.List.of())
                                .build();
                        results.put(entry.getKey(), errorResult);
                    }
                }
                
            } else {
                // Process sequentially
                for (Map.Entry<String, TaggingRequest> entry : bulkRequest.getRequests().entrySet()) {
                    try {
                        String productId = entry.getKey();
                        TaggingRequest request = entry.getValue();
                        
                        TaggingResult result = taggingService.generateTags(request);
                        results.put(productId, result);
                        
                    } catch (Exception e) {
                        log.error("Error processing product {}", entry.getKey(), e);
                        // Continue with other products
                    }
                }
            }
            
            log.info("✅ Bulk processing completed: {}/{} products processed successfully", 
                    results.size(), bulkRequest.getRequests().size());
            
            return ResponseEntity.ok(results);
            
        } catch (Exception e) {
            log.error("❌ Error processing bulk tagging request", e);
            return ResponseEntity.status(500).build();
        }
    }

    /**
     * Get service information
     */
    @GetMapping("/info")
    public ResponseEntity<Map<String, Object>> getServiceInfo() {
        Map<String, Object> info = Map.of(
                "service", "Vietnamese Tagging Service",
                "version", "pure-java-1.0",
                "description", "Pure Java Vietnamese product tagging using ONNX Runtime and Stanford CoreNLP",
                "features", java.util.List.of(
                        "PhoBERT ONNX semantic analysis",
                        "Stanford CoreNLP entity extraction",
                        "Vietnamese language support",
                        "No Python dependencies",
                        "High performance caching",
                        "Parallel processing"
                ),
                "endpoints", Map.of(
                        "health", "/api/v1/tagging/health",
                        "single", "/api/v1/tagging/generate",
                        "bulk", "/api/v1/tagging/bulk",
                        "info", "/api/v1/tagging/info"
                )
        );
        
        return ResponseEntity.ok(info);
    }

    /**
     * Test endpoint with sample data
     */
    @GetMapping("/test")
    public ResponseEntity<TaggingResult> test() {
        try {
            TaggingRequest testRequest = TaggingRequest.builder()
                    .userSearchQuery("áo thun nam")
                    .productContent("Áo thun nam cotton chất lượng cao, phù hợp mùa hè, nhiều màu sắc")
                    .maxTags(10)
                    .confidenceThreshold(0.3)
                    .build();
            
            TaggingResult result = taggingService.generateTags(testRequest);
            
            return ResponseEntity.ok(result);
            
        } catch (Exception e) {
            log.error("Test endpoint failed", e);
            return ResponseEntity.status(500).build();
        }
    }
}
