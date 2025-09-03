package com.omc.llm.tagging.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class PhoBERTService {

    @Value("${ai.phobert.model-path}")
    private String phobertModelPath;

    @Value("${ai.phobert.enabled:true}")
    private boolean phobertEnabled;

    private boolean isPhoBertReady = false;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private String pythonCommand = "/usr/local/bin/python3";
    private String scriptPath;

    @PostConstruct
    public void initialize() {
        log.info("Initializing PhoBERT...");
        
        try {
            // Check if model path exists
            if (phobertModelPath != null && new File(phobertModelPath).exists()) {
                                // Set script path
                scriptPath = System.getProperty("user.dir") + "/scripts/phobert_processor.py";
                
                // Check if script exists
                if (new File(scriptPath).exists()) {
                    // Test PhoBERT model
                    isPhoBertReady = phobertEnabled && testPhoBertModel();
                } else {
                    log.warn("PhoBERT processor script not found: {}", scriptPath);
                    isPhoBertReady = false;
                }
            } else {
                log.warn("PhoBERT model path not found: {}", phobertModelPath);
                isPhoBertReady = false;
            }
            
        } catch (Exception e) {
            log.error("Error initializing PhoBERT: {}", e.getMessage());
            isPhoBertReady = false;
        }
        
        log.info("PhoBERT initialized successfully. Ready: {}", isPhoBertReady);
    }

    private void testPythonEnvironment() {
        try {
            ProcessBuilder pb = new ProcessBuilder(pythonCommand, "-c", 
                "import torch; import transformers; print('OK')");
            Process process = pb.start();
            boolean finished = process.waitFor(10, TimeUnit.SECONDS);
            
            if (!finished) {
                process.destroyForcibly();
                log.warn("Python environment test timed out");
            } else if (process.exitValue() != 0) {
                log.warn("Python dependencies not available for PhoBERT");
            }
        } catch (Exception e) {
            log.warn("Error testing Python environment: {}", e.getMessage());
        }
    }

    private boolean testPhoBertModel() {
        try {
            ProcessBuilder pb = new ProcessBuilder(pythonCommand, scriptPath, 
                phobertModelPath, "extract_tags", "test text");
            pb.directory(new File(System.getProperty("user.dir")));
            
            Process process = pb.start();
            boolean finished = process.waitFor(60, TimeUnit.SECONDS);  // Increase timeout for model loading
            
            if (!finished) {
                process.destroyForcibly();
                log.warn("PhoBERT model test timed out");
                return false;
            }
            
            if (process.exitValue() == 0) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream()))) {
                    String output = reader.readLine();
                    JsonNode result = objectMapper.readTree(output);
                    return result.get("success").asBoolean();
                }
            } else {
                // Read error output
                try (BufferedReader errorReader = new BufferedReader(
                        new InputStreamReader(process.getErrorStream()))) {
                    String errorLine;
                    while ((errorLine = errorReader.readLine()) != null) {
                        log.warn("PhoBERT test error: {}", errorLine);
                    }
                }
            }
            
        } catch (Exception e) {
            log.warn("Error testing PhoBERT model: {}", e.getMessage());
        }
        
        return false;
    }

    private Set<String> extractTagsWithPhoBERT(String text) {
        if (!isPhoBertReady || text == null || text.trim().isEmpty()) {
            return fallbackExtraction(text);
        }
        
        try {
            ProcessBuilder pb = new ProcessBuilder(pythonCommand, scriptPath, 
                phobertModelPath, "extract_tags", text);
            pb.directory(new File(System.getProperty("user.dir")));
            
            Process process = pb.start();
            boolean finished = process.waitFor(60, TimeUnit.SECONDS);
            
            if (!finished) {
                process.destroyForcibly();
                log.warn("PhoBERT extraction timed out, using fallback");
                return fallbackExtraction(text);
            }
            
            if (process.exitValue() == 0) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream()))) {
                    String output = reader.readLine();
                    JsonNode result = objectMapper.readTree(output);
                    
                    if (result.get("success").asBoolean()) {
                        Set<String> tags = new HashSet<>();
                        JsonNode tagsNode = result.get("semantic_tags");
                        if (tagsNode.isArray()) {
                            for (JsonNode tag : tagsNode) {
                                tags.add(tag.asText());
                            }
                        }
                        return tags;
                    }
                }
            } else {
                // Read error output
                try (BufferedReader errorReader = new BufferedReader(
                        new InputStreamReader(process.getErrorStream()))) {
                    String errorLine;
                    while ((errorLine = errorReader.readLine()) != null) {
                        log.warn("PhoBERT error: {}", errorLine);
                    }
                }
            }
            
        } catch (Exception e) {
            log.error("Error running PhoBERT extraction: {}", e.getMessage());
        }
        
        return fallbackExtraction(text);
    }

    private Set<String> fallbackExtraction(String text) {
        if (text == null || text.trim().isEmpty()) {
            return new HashSet<>();
        }
        
        // Simple word extraction as fallback
        String[] words = text.toLowerCase()
                .replaceAll("[^\\p{L}\\p{N}\\s]", " ")
                .split("\\s+");
        
        Set<String> tags = new HashSet<>();
        for (String word : words) {
            if (word.length() > 1) {
                tags.add(word);
            }
        }
        
        return tags;
    }

    public Set<String> extractSemanticTags(String text) {
        return extractTagsWithPhoBERT(text);
    }

    public double calculateSemanticSimilarity(String text1, String text2) {
        if (!isPhoBertReady || text1 == null || text2 == null) {
            return calculateFallbackSimilarity(text1, text2);
        }
        
        try {
            ProcessBuilder pb = new ProcessBuilder(pythonCommand, scriptPath, 
                phobertModelPath, "similarity", text1, text2);
            pb.directory(new File(System.getProperty("user.dir")));
            
            Process process = pb.start();
            boolean finished = process.waitFor(60, TimeUnit.SECONDS);
            
            if (!finished) {
                process.destroyForcibly();
                log.warn("PhoBERT similarity calculation timed out, using fallback");
                return calculateFallbackSimilarity(text1, text2);
            }
            
            if (process.exitValue() == 0) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream()))) {
                    String output = reader.readLine();
                    JsonNode result = objectMapper.readTree(output);
                    
                    if (result.get("success").asBoolean()) {
                        return result.get("similarity").asDouble();
                    }
                }
            }
            
        } catch (Exception e) {
            log.error("Error calculating PhoBERT similarity: {}", e.getMessage());
        }
        
        return calculateFallbackSimilarity(text1, text2);
    }

    private double calculateFallbackSimilarity(String text1, String text2) {
        // Simple similarity based on common words as fallback
        if (text1 == null || text2 == null) return 0.0;
        
        Set<String> words1 = new HashSet<>(Arrays.asList(text1.toLowerCase().split("\s+")));
        Set<String> words2 = new HashSet<>(Arrays.asList(text2.toLowerCase().split("\s+")));
        
        Set<String> intersection = new HashSet<>(words1);
        intersection.retainAll(words2);
        
        Set<String> union = new HashSet<>(words1);
        union.addAll(words2);
        
        return union.isEmpty() ? 0.0 : (double) intersection.size() / union.size();
    }

    public boolean isPhoBertAvailable() {
        return isPhoBertReady;
    }
}
