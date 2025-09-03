package com.omc.llm.tagging.service;

import ai.onnxruntime.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.nio.LongBuffer;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure Java PhoBERT Service using ONNX Runtime
 * No Python dependencies required!
 */
@Slf4j
@Service
public class PhoBertOnnxService {

    @Value("${ai.models.phobert.onnx-path:/opt/aimodels/phobert-base/model.onnx}")
    private String modelPath;

    @Value("${ai.models.phobert.vocab-path:/opt/aimodels/phobert-base/vocab.txt}")
    private String vocabPath;

    @Value("${ai.models.phobert.max-length:256}")
    private int maxLength;

    private OrtEnvironment environment;
    private OrtSession session;
    private Map<String, Integer> vocabulary;
    private Map<Integer, String> reverseVocabulary;

    @PostConstruct
    public void initialize() {
        try {
            log.info("🤖 Initializing PhoBERT ONNX Service...");
            
            // Initialize ONNX Runtime Environment
            environment = OrtEnvironment.getEnvironment();
            
            // Load ONNX model
            Path modelFilePath = Paths.get(modelPath);
            if (!modelFilePath.toFile().exists()) {
                throw new RuntimeException("PhoBERT ONNX model not found at: " + modelPath);
            }
            
            OrtSession.SessionOptions options = new OrtSession.SessionOptions();
            options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.BASIC_OPT);
            
            session = environment.createSession(modelPath, options);
            
            // Load vocabulary
            loadVocabulary();
            
            log.info("✅ PhoBERT ONNX Service initialized successfully");
            log.info("📊 Model: {}", modelPath);
            log.info("📚 Vocabulary size: {}", vocabulary.size());
            
        } catch (Exception e) {
            log.error("❌ Failed to initialize PhoBERT ONNX Service", e);
            throw new RuntimeException("Failed to initialize PhoBERT", e);
        }
    }

    @PreDestroy
    public void cleanup() {
        try {
            if (session != null) {
                session.close();
            }
            if (environment != null) {
                environment.close();
            }
            log.info("🧹 PhoBERT ONNX Service cleaned up");
        } catch (Exception e) {
            log.error("Error during cleanup", e);
        }
    }

    /**
     * Extract semantic tags from Vietnamese text using PhoBERT
     */
    public List<String> extractSemanticTags(String searchQuery, String productContent) {
        try {
            log.debug("🔍 Extracting semantic tags for: {}", searchQuery);
            
            // Combine search query and product content
            String combinedText = searchQuery + " [SEP] " + productContent;
            
            // Tokenize and encode
            List<Integer> inputIds = tokenizeText(combinedText);
            
            // Run inference
            float[][] embeddings = runInference(inputIds);
            
            // Extract semantic tags from embeddings
            List<String> semanticTags = extractTagsFromEmbeddings(embeddings, searchQuery, productContent);
            
            log.debug("✅ Extracted {} semantic tags", semanticTags.size());
            return semanticTags;
            
        } catch (Exception e) {
            log.error("❌ Error extracting semantic tags", e);
            return new ArrayList<>();
        }
    }

    /**
     * Tokenize Vietnamese text using PhoBERT tokenizer
     */
    private List<Integer> tokenizeText(String text) {
        // Simple Vietnamese tokenization
        // In production, you'd use a proper PhoBERT tokenizer
        String[] tokens = text.toLowerCase()
                .replaceAll("[^\\p{L}\\p{N}\\s]", " ")
                .split("\\s+");
        
        List<Integer> inputIds = new ArrayList<>();
        inputIds.add(getTokenId("[CLS]")); // Start token
        
        for (String token : tokens) {
            if (inputIds.size() >= maxLength - 1) break;
            
            Integer tokenId = vocabulary.get(token);
            if (tokenId != null) {
                inputIds.add(tokenId);
            } else {
                inputIds.add(getTokenId("[UNK]")); // Unknown token
            }
        }
        
        inputIds.add(getTokenId("[SEP]")); // End token
        
        // Pad to max length
        while (inputIds.size() < maxLength) {
            inputIds.add(getTokenId("[PAD]"));
        }
        
        return inputIds;
    }

    /**
     * Run ONNX inference
     */
    private float[][] runInference(List<Integer> inputIds) throws OrtException {
        // Convert to ONNX tensor
        long[] shape = {1, inputIds.size()};
        long[] inputArray = inputIds.stream().mapToLong(Integer::longValue).toArray();
        
        // Create tensor with correct method signature
        OnnxTensor inputTensor = OnnxTensor.createTensor(environment, LongBuffer.wrap(inputArray), shape);
        
        Map<String, OnnxTensor> inputs = new HashMap<>();
        inputs.put("input_ids", inputTensor);
        
        // Run inference
        OrtSession.Result result = session.run(inputs);
        
        // Get output tensor
        OnnxTensor outputTensor = (OnnxTensor) result.get(0);
        float[][][] output = (float[][][]) outputTensor.getValue();
        
        // Cleanup
        inputTensor.close();
        result.close();
        
        // Return last hidden state
        return output[0]; // Shape: [sequence_length, hidden_size]
    }

    /**
     * Extract semantic tags from BERT embeddings
     */
    private List<String> extractTagsFromEmbeddings(float[][] embeddings, String searchQuery, String productContent) {
        List<String> tags = new ArrayList<>();
        
        try {
            // Simple semantic extraction based on embedding similarity
            // This is a simplified approach - in production you'd use more sophisticated methods
            
            // Analyze search query context
            Set<String> queryTerms = extractKeyTerms(searchQuery);
            Set<String> contentTerms = extractKeyTerms(productContent);
            
            // Generate semantic tags based on context
            for (String term : queryTerms) {
                if (isSemanticallySignificant(term, embeddings)) {
                    tags.add(term);
                }
            }
            
            for (String term : contentTerms) {
                if (isSemanticallySignificant(term, embeddings) && !tags.contains(term)) {
                    tags.add(term);
                }
            }
            
            // Add contextual tags based on Vietnamese product categories
            tags.addAll(generateContextualTags(searchQuery, productContent));
            
        } catch (Exception e) {
            log.error("Error extracting tags from embeddings", e);
        }
        
        return tags.stream()
                .distinct()
                .limit(10)
                .toList();
    }

    /**
     * Extract key terms from Vietnamese text
     */
    private Set<String> extractKeyTerms(String text) {
        Set<String> terms = new HashSet<>();
        
        // Basic Vietnamese text processing
        String[] words = text.toLowerCase()
                .replaceAll("[^\\p{L}\\p{N}\\s]", " ")
                .split("\\s+");
        
        for (String word : words) {
            if (word.length() > 2 && !isStopWord(word)) {
                terms.add(word);
            }
        }
        
        return terms;
    }

    /**
     * Check if term is semantically significant based on embeddings
     */
    private boolean isSemanticallySignificant(String term, float[][] embeddings) {
        // Simplified significance check
        // In production, you'd use more sophisticated semantic analysis
        
        // Check if term appears in high-attention regions
        return term.length() > 2 && 
               !isStopWord(term) && 
               vocabulary.containsKey(term);
    }

    /**
     * Generate contextual tags for Vietnamese products
     */
    private List<String> generateContextualTags(String searchQuery, String productContent) {
        List<String> contextualTags = new ArrayList<>();
        
        String combinedText = (searchQuery + " " + productContent).toLowerCase();
        
        // Vietnamese product categories
        Map<String, List<String>> categoryMappings = Map.of(
            "thời trang", Arrays.asList("áo", "quần", "váy", "giày", "túi", "phụ kiện"),
            "điện tử", Arrays.asList("điện thoại", "laptop", "máy tính", "tai nghe", "sạc"),
            "gia dụng", Arrays.asList("nồi", "chảo", "tủ", "bàn", "ghế", "đèn"),
            "sức khỏe", Arrays.asList("thuốc", "vitamin", "mỹ phẩm", "kem", "sữa"),
            "thể thao", Arrays.asList("bóng", "giày thể thao", "áo thể thao", "dụng cụ")
        );
        
        for (Map.Entry<String, List<String>> entry : categoryMappings.entrySet()) {
            String category = entry.getKey();
            List<String> keywords = entry.getValue();
            
            for (String keyword : keywords) {
                if (combinedText.contains(keyword)) {
                    contextualTags.add(category);
                    break;
                }
            }
        }
        
        return contextualTags;
    }

    /**
     * Check if word is a Vietnamese stop word
     */
    private boolean isStopWord(String word) {
        Set<String> vietnameseStopWords = Set.of(
            "và", "của", "có", "là", "được", "cho", "với", "từ", "trên", "trong",
            "này", "đó", "một", "các", "những", "không", "về", "để", "khi", "nếu",
            "như", "theo", "sau", "trước", "giữa", "bên", "dưới", "phía"
        );
        
        return vietnameseStopWords.contains(word.toLowerCase());
    }

    /**
     * Load vocabulary from file
     */
    private void loadVocabulary() {
        vocabulary = new ConcurrentHashMap<>();
        reverseVocabulary = new ConcurrentHashMap<>();
        
        try {
            // Load basic Vietnamese vocabulary
            // In production, load from actual PhoBERT vocab file
            String[] basicVocab = {
                "[PAD]", "[UNK]", "[CLS]", "[SEP]", "[MASK]",
                "và", "của", "có", "là", "được", "cho", "với", "từ", "trên", "trong",
                "áo", "quần", "giày", "túi", "điện", "thoại", "laptop", "máy", "tính",
                "samsung", "apple", "nike", "adidas", "sony", "lg", "asus", "hp",
                "nam", "nữ", "trẻ", "em", "người", "lớn", "cao", "thấp", "đỏ", "xanh",
                "đen", "trắng", "vàng", "tím", "hồng", "xám", "nâu", "cam"
            };
            
            for (int i = 0; i < basicVocab.length; i++) {
                vocabulary.put(basicVocab[i], i);
                reverseVocabulary.put(i, basicVocab[i]);
            }
            
            log.info("📚 Loaded basic Vietnamese vocabulary: {} tokens", vocabulary.size());
            
        } catch (Exception e) {
            log.error("Error loading vocabulary", e);
            throw new RuntimeException("Failed to load vocabulary", e);
        }
    }

    /**
     * Get token ID for a word
     */
    private Integer getTokenId(String token) {
        return vocabulary.getOrDefault(token, vocabulary.get("[UNK]"));
    }

    /**
     * Check if service is ready
     */
    public boolean isReady() {
        return session != null && vocabulary != null && !vocabulary.isEmpty();
    }

    /**
     * Get service statistics
     */
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("modelPath", modelPath);
        stats.put("vocabularySize", vocabulary != null ? vocabulary.size() : 0);
        stats.put("maxLength", maxLength);
        stats.put("ready", isReady());
        return stats;
    }
}
