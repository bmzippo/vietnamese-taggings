package com.omc.llm.tagging.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
public class RealVnCoreNLPService {

    @Value("${ai.vncorenlp.model-path}")
    private String vnCoreNLPModelPath;
    
    @Value("${ai.phobert.model-path}")
    private String phoBertModelPath;

    private boolean isVnCoreNLPReady = false;
    private boolean isPhoBertReady = false;
    private Set<String> stopWords;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private String pythonCommand = "/usr/local/bin/python3";

    @PostConstruct
    public void initialize() {
        log.info("Initializing Real VnCoreNLP and PhoBERT Services...");
        
        checkVnCoreNLPAvailability();
        checkPhoBertAvailability();
        initializeStopWords();
        
        log.info("VnCoreNLP ready: {}, PhoBERT ready: {}", isVnCoreNLPReady, isPhoBertReady);
    }

    /**
     * Extract Vietnamese tags using real VnCoreNLP model
     */
    public Set<String> extractVietnameseTags(String text) {
        if (text == null || text.trim().isEmpty()) {
            return Collections.emptySet();
        }

        Set<String> tags = new HashSet<>();

        // Try VnCoreNLP first
        if (isVnCoreNLPReady) {
            try {
                Set<String> vnCoreTags = processWithVnCoreNLP(text);
                tags.addAll(vnCoreTags);
                log.debug("VnCoreNLP extracted {} tags", vnCoreTags.size());
            } catch (Exception e) {
                log.warn("VnCoreNLP processing failed: {}", e.getMessage());
            }
        }

        // Try PhoBERT for semantic understanding
        if (isPhoBertReady) {
            try {
                Set<String> phobertTags = processWithPhoBERT(text);
                tags.addAll(phobertTags);
                log.debug("PhoBERT extracted {} tags", phobertTags.size());
            } catch (Exception e) {
                log.warn("PhoBERT processing failed: {}", e.getMessage());
            }
        }

        // Filter and clean tags
        return tags.stream()
                .filter(tag -> !stopWords.contains(tag.toLowerCase()))
                .filter(tag -> tag.length() >= 2)
                .filter(this::isValidTag)
                .collect(Collectors.toSet());
    }

    /**
     * Process text using VnCoreNLP for tokenization and NER
     */
    private Set<String> processWithVnCoreNLP(String text) throws Exception {
        Set<String> tags = new HashSet<>();
        
        try {
            String scriptPath = System.getProperty("user.dir") + "/scripts/vncorenlp_processor.py";
            
            ProcessBuilder pb = new ProcessBuilder(pythonCommand, scriptPath, 
                text, vnCoreNLPModelPath);
            pb.directory(new File(System.getProperty("user.dir")));
            
            Process process = pb.start();
            boolean finished = process.waitFor(60, TimeUnit.SECONDS);
            
            if (!finished) {
                process.destroyForcibly();
                log.warn("VnCoreNLP processing timed out");
                return tags;
            }
            
            if (process.exitValue() == 0) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream()))) {
                    String output = reader.readLine();
                    JsonNode result = objectMapper.readTree(output);
                    
                    if (result.get("success").asBoolean()) {
                        // Extract tokens
                        JsonNode tokensNode = result.get("tokens");
                        if (tokensNode != null && tokensNode.isArray()) {
                            for (JsonNode token : tokensNode) {
                                String word = token.asText();
                                if (word.length() > 1) {
                                    tags.add(word);
                                }
                            }
                        }
                        
                        // Extract entities
                        JsonNode entitiesNode = result.get("entities");
                        if (entitiesNode != null && entitiesNode.isArray()) {
                            for (JsonNode entity : entitiesNode) {
                                String entityText = entity.get("text").asText();
                                if (entityText.length() > 1) {
                                    tags.add(entityText);
                                }
                            }
                        }
                    }
                }
            } else {
                // Read error output
                try (BufferedReader errorReader = new BufferedReader(
                        new InputStreamReader(process.getErrorStream()))) {
                    String errorLine;
                    while ((errorLine = errorReader.readLine()) != null) {
                        log.warn("VnCoreNLP error: {}", errorLine);
                    }
                }
            }
            
        } catch (Exception e) {
            log.error("Error processing with VnCoreNLP: {}", e.getMessage());
            throw e;
        }
        
        return tags;
    }

    /**
     * Process text using PhoBERT for semantic tag extraction
     */
    private Set<String> processWithPhoBERT(String text) throws Exception {
        Set<String> tags = new HashSet<>();
        
        try {
            String scriptPath = System.getProperty("user.dir") + "/scripts/phobert_processor.py";
            
            ProcessBuilder pb = new ProcessBuilder(pythonCommand, scriptPath, 
                phoBertModelPath, "extract_tags", text);
            pb.directory(new File(System.getProperty("user.dir")));
            
            Process process = pb.start();
            boolean finished = process.waitFor(60, TimeUnit.SECONDS);
            
            if (!finished) {
                process.destroyForcibly();
                log.warn("PhoBERT processing timed out");
                return tags;
            }
            
            if (process.exitValue() == 0) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream()))) {
                    String output = reader.readLine();
                    JsonNode result = objectMapper.readTree(output);
                    
                    if (result.get("success").asBoolean()) {
                        JsonNode tagsNode = result.get("semantic_tags");
                        if (tagsNode != null && tagsNode.isArray()) {
                            for (JsonNode tag : tagsNode) {
                                tags.add(tag.asText());
                            }
                        }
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
            log.error("Error processing with PhoBERT: {}", e.getMessage());
            throw e;
        }
        
        return tags;
    }

    /**
     * Check if VnCoreNLP model is available
     */
    private void checkVnCoreNLPAvailability() {
        try {
            if (vnCoreNLPModelPath != null && Files.exists(Paths.get(vnCoreNLPModelPath))) {
                String scriptPath = System.getProperty("user.dir") + "/scripts/vncorenlp_processor.py";
                
                // Check if script exists
                if (!new File(scriptPath).exists()) {
                    log.warn("VnCoreNLP processor script not found: {}", scriptPath);
                    return;
                }
                
                // Test VnCoreNLP with actual script
                ProcessBuilder pb = new ProcessBuilder(pythonCommand, scriptPath, 
                    "test text", vnCoreNLPModelPath);
                pb.directory(new File(System.getProperty("user.dir")));
                
                Process process = pb.start();
                boolean finished = process.waitFor(60, java.util.concurrent.TimeUnit.SECONDS);
                
                if (!finished) {
                    process.destroyForcibly();
                    log.warn("VnCoreNLP test timed out");
                    return;
                }
                
                if (process.exitValue() == 0) {
                    isVnCoreNLPReady = true;
                    log.info("VnCoreNLP is available at: {}", vnCoreNLPModelPath);
                } else {
                    // Read error output
                    try (BufferedReader errorReader = new BufferedReader(
                            new InputStreamReader(process.getErrorStream()))) {
                        String errorLine;
                        while ((errorLine = errorReader.readLine()) != null) {
                            log.warn("VnCoreNLP test error: {}", errorLine);
                        }
                    }
                    log.warn("VnCoreNLP Python package not found. Install: pip install vncorenlp");
                }
            } else {
                log.warn("VnCoreNLP model path not found: {}", vnCoreNLPModelPath);
            }
        } catch (Exception e) {
            log.error("Error checking VnCoreNLP availability", e);
        }
    }

    /**
     * Check if PhoBERT model is available
     */
    private void checkPhoBertAvailability() {
        try {
            if (phoBertModelPath != null && Files.exists(Paths.get(phoBertModelPath))) {
                // Test if transformers package is available
                ProcessBuilder pb = new ProcessBuilder("python3", "-c", 
                    "import torch; from transformers import AutoModel, AutoTokenizer; print('OK')");
                Process process = pb.start();
                int exitCode = process.waitFor();
                
                if (exitCode == 0) {
                    isPhoBertReady = true;
                    log.info("PhoBERT is available at: {}", phoBertModelPath);
                } else {
                    log.warn("PyTorch/Transformers not found. Install: pip install torch transformers");
                }
            } else {
                log.warn("PhoBERT model path not found: {}", phoBertModelPath);
            }
        } catch (Exception e) {
            log.error("Error checking PhoBERT availability", e);
        }
    }

    /**
     * Validate if a tag is meaningful
     */
    private boolean isValidTag(String tag) {
        if (tag == null || tag.length() < 2) return false;
        
        // Skip pure numbers unless they look meaningful
        if (tag.matches("^\\d+$")) {
            int num = Integer.parseInt(tag);
            return (num >= 1990 && num <= 2030) || tag.length() >= 4;
        }
        
        // Must contain at least one letter
        return tag.matches(".*[a-zA-Zàáạảãâầấậẩẫăằắặẳẵèéẹẻẽêềếệểễìíịỉĩòóọỏõôồốộổỗơờớợởỡùúụủũưừứựửữỳýỵỷỹđ].*");
    }

    /**
     * Initialize Vietnamese stop words
     */
    private void initializeStopWords() {
        stopWords = Set.of(
            // Vietnamese function words
            "là", "và", "của", "có", "được", "này", "đó", "một", "các",
            "cho", "với", "từ", "trong", "về", "đến", "khi", "mà", "như",
            "để", "sẽ", "bị", "do", "nếu", "theo", "sau", "trước", "giữa",
            "rất", "khá", "hơn", "nhất", "cũng", "đã", "đang", "sắp",
            
            // English function words
            "the", "a", "an", "and", "or", "but", "in", "on", "at", "to",
            "for", "of", "with", "by", "is", "are", "was", "were", "be",
            
            // Common meaningless words
            "cm", "mm", "kg", "g", "ml", "l", "_", "-", "."
        );
    }

    /**
     * Check if VnCoreNLP is available for processing
     */
    public boolean isVnCoreNLPAvailable() {
        return isVnCoreNLPReady || isPhoBertReady; // Available if either model works
    }
}
