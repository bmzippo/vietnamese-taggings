package com.omc.llm.tagging.service;



import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.omc.llm.tagging.model.TaggingRequest;
import com.omc.llm.tagging.model.TaggingResult;
import com.theokanning.openai.completion.chat.ChatCompletionRequest;
import com.theokanning.openai.completion.chat.ChatCompletionResult;
import com.theokanning.openai.completion.chat.ChatMessage;
import com.theokanning.openai.completion.chat.ChatMessageRole;
import com.theokanning.openai.service.OpenAiService;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
public class LLMTaggingService {

    @Value("${ai.openai.api-key}")
    private String openaiApiKey;

    @Value("${ai.openai.model}")
    private String openaiModel;

    @Value("${ai.claude.api-key}")
    private String claudeApiKey;

    @Value("${ai.claude.model}")
    private String claudeModel;

    private OpenAiService openAiService;
    private OkHttpClient httpClient;
    private ObjectMapper objectMapper;

    @PostConstruct
    public void initialize() {
        if (openaiApiKey != null && !openaiApiKey.startsWith("your-")) {
            openAiService = new OpenAiService(openaiApiKey, Duration.ofSeconds(60));
            log.info("OpenAI service initialized");
        }

        httpClient = new OkHttpClient.Builder()
                .connectTimeout(Duration.ofSeconds(30))
                .readTimeout(Duration.ofSeconds(60))
                .build();

        objectMapper = new ObjectMapper();

        log.info("LLM services initialized");
    }

    public CompletableFuture<TaggingResult> generateContextualTagsAsync(TaggingRequest request) {
        return CompletableFuture.supplyAsync(() -> generateContextualTags(request));
    }

    public TaggingResult generateContextualTags(TaggingRequest request) {
        TaggingResult result = new TaggingResult();

        try {
            // Try GPT-4o first, fallback to Claude
            TaggingResult gptResult = generateTagsWithGPT4(request);
            if (gptResult != null && !gptResult.getContextualTags().isEmpty()) {
                return gptResult;
            }

            // Fallback to Claude
            TaggingResult claudeResult = generateTagsWithClaude(request);
            if (claudeResult != null) {
                return claudeResult;
            }

        } catch (Exception e) {
            log.error("Error generating contextual tags", e);
        }

        // Return empty result if both fail
        result.setContextualTags(Collections.emptySet());
        result.setConfidenceScore(0.0);

        return result;
    }

    private TaggingResult generateTagsWithGPT4(TaggingRequest request) {
        if (openAiService == null) {
            log.warn("OpenAI service not available");
            return null;
        }

        try {
            String prompt = buildVietnameseTaggingPrompt(request);

            ChatCompletionRequest chatRequest = ChatCompletionRequest.builder()
                    .model(openaiModel)
                    .messages(Arrays.asList(
                            new ChatMessage(ChatMessageRole.SYSTEM.value(), getSystemPrompt()),
                            new ChatMessage(ChatMessageRole.USER.value(), prompt)
                    ))
                    .maxTokens(1000)
                    .temperature(0.3)
                    .build();

            ChatCompletionResult chatResult = openAiService.createChatCompletion(chatRequest);

            if (!chatResult.getChoices().isEmpty()) {
                String response = chatResult.getChoices().get(0).getMessage().getContent();
                return parseTaggingResponse(response, "gpt4");
            }

        } catch (Exception e) {
            log.error("Error calling GPT-4", e);
        }

        return null;
    }

    private TaggingResult generateTagsWithClaude(TaggingRequest request) {
        if (claudeApiKey == null || claudeApiKey.startsWith("your-")) {
            log.warn("Claude API key not available");
            return null;
        }

        try {
            String prompt = buildVietnameseTaggingPrompt(request);

            Map<String, Object> requestBody = Map.of(
                    "model", claudeModel,
                    "max_tokens", 1000,
                    "messages", Arrays.asList(
                            Map.of("role", "user", "content", prompt)
                    )
            );

            RequestBody body = RequestBody.create(
                    objectMapper.writeValueAsString(requestBody),
                    MediaType.get("application/json")
            );

            Request httpRequest = new Request.Builder()
                    .url("https://api.anthropic.com/v1/messages")
                    .header("Authorization", "Bearer " + claudeApiKey)
                    .header("Content-Type", "application/json")
                    .header("anthropic-version", "2023-06-01")
                    .post(body)
                    .build();

            try (Response response = httpClient.newCall(httpRequest).execute()) {
                if (response.isSuccessful() && response.body() != null) {
                    String responseBody = response.body().string();
                    JsonNode jsonResponse = objectMapper.readTree(responseBody);

                    if (jsonResponse.has("content") && jsonResponse.get("content").isArray()) {
                        String content = jsonResponse.get("content").get(0).get("text").asText();
                        return parseTaggingResponse(content, "claude");
                    }
                }
            }

        } catch (Exception e) {
            log.error("Error calling Claude", e);
        }

        return null;
    }

    private String getSystemPrompt() {
        return """
            Bạn là chuyên gia phân tích ngữ nghĩa cho hệ thống ecommerce Việt Nam.
            Nhiệm vụ của bạn là tạo ra các tags thông minh từ truy vấn tìm kiếm và nội dung sản phẩm.
            
            Hãy tạo tags theo 4 loại:
            1. EXPLICIT: Tags trực tiếp từ văn bản
            2. IMPLICIT: Tags suy luận từ ngữ cảnh
            3. CONTEXTUAL: Tags từ hiểu biết sâu về domain
            4. SEMANTIC: Tags tương đồng nghĩa
            
            Trả về kết quả dưới dạng JSON với format:
            {
                "explicit_tags": ["tag1", "tag2"],
                "implicit_tags": ["tag3", "tag4"], 
                "contextual_tags": ["tag5", "tag6"],
                "semantic_tags": ["tag7", "tag8"],
                "confidence_score": 0.85,
                "tag_scores": {"tag1": 0.9, "tag2": 0.8}
            }
            """;
    }

    private String buildVietnameseTaggingPrompt(TaggingRequest request) {
        return String.format("""
            Phân tích và tạo tags cho:
            
            TRUY VẤN NGƯỜI DÙNG: "%s"
            NỘI DUNG SẢN PHẨM: "%s"
            DANH MỤC: %s
            
            Ví dụ phân tích:
            - "nhà hàng sang trọng" → EXPLICIT: [nhà hàng, sang trọng] 
            - "nhà hàng sang trọng" → IMPLICIT: [cao cấp, đẳng cấp, premium]
            - "có chỗ chơi trẻ em" → CONTEXTUAL: [rộng rãi, family-friendly, an toàn]
            - "sang trọng" → SEMANTIC: [tinh tế, lịch lãm, luxury]
            
            Hãy tạo tags tương tự và trả về JSON format như hướng dẫn.
            """,
                request.getUserSearchQuery(),
                request.getProductContent(),
                request.getCategory()
        );
    }

    private TaggingResult parseTaggingResponse(String response, String source) {
        try {
            // Extract JSON from response
            String jsonStr = extractJsonFromResponse(response);
            JsonNode json = objectMapper.readTree(jsonStr);

            TaggingResult result = TaggingResult.builder()
                    .explicitTags(parseTagArray(json, "explicit_tags"))
                    .implicitTags(parseTagArray(json, "implicit_tags"))
                    .contextualTags(parseTagArray(json, "contextual_tags"))
                    .semanticTags(parseTagArray(json, "semantic_tags"))
                    .confidenceScore(json.has("confidence_score") ? json.get("confidence_score").asDouble() : 0.8)
                    .build();

            // Parse tag scores
            if (json.has("tag_scores")) {
                Map<String, Double> tagScores = new HashMap<>();
                json.get("tag_scores").fields().forEachRemaining(entry ->
                        tagScores.put(entry.getKey(), entry.getValue().asDouble())
                );
                result.setTagScores(tagScores);
            }

            log.debug("Parsed {} tags from {}",
                    result.getExplicitTags().size() + result.getImplicitTags().size() +
                            result.getContextualTags().size() + result.getSemanticTags().size(),
                    source);

            return result;

        } catch (Exception e) {
            log.error("Error parsing tagging response from {}: {}", source, response, e);
            return null;
        }
    }

    private Set<String> parseTagArray(JsonNode json, String fieldName) {
        Set<String> tags = new HashSet<>();

        if (json.has(fieldName) && json.get(fieldName).isArray()) {
            json.get(fieldName).forEach(tag -> tags.add(tag.asText().toLowerCase().trim()));
        }

        return tags;
    }

    private String extractJsonFromResponse(String response) {
        // Extract JSON from markdown code blocks if present
        if (response.contains("```json")) {
            int start = response.indexOf("```json") + 7;
            int end = response.indexOf("```", start);
            return response.substring(start, end).trim();
        }

        // Try to find JSON object
        int start = response.indexOf("{");
        int end = response.lastIndexOf("}") + 1;

        if (start >= 0 && end > start) {
            return response.substring(start, end);
        }

        return response;
    }
}
