package com.student.performance.service.impl;

import com.student.performance.config.AppProperties;
import com.student.performance.service.AiServiceClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class AiServiceClientImpl implements AiServiceClient {

    private static final Logger log = LoggerFactory.getLogger(AiServiceClientImpl.class);

    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    public AiServiceClientImpl(AppProperties properties) {
        this.webClient = WebClient.builder()
                .baseUrl(properties.getAiService().getBaseUrl())
                .build();
        this.objectMapper = new ObjectMapper();
    }

    @Override
    public Map<String, Object> predict(Map<String, Object> features) {
        return post("/api/predict", features);
    }

    @Override
    public Map<String, Object> explainShap(Map<String, Object> features) {
        return post("/api/explain/shap", features);
    }

    @Override
    public Map<String, Object> explainLime(Map<String, Object> features) {
        return post("/api/explain/lime", features);
    }

    @Override
    public Map<String, Object> generatePlan(Map<String, Object> context) {
        return post("/api/planner", context);
    }

    @Override
    public Map<String, Object> chat(String message, String provider,
                                    List<Map<String, String>> history,
                                    Map<String, Object> context) {
        Map<String, Object> body = new HashMap<>();
        body.put("message", message);
        if (provider != null && !provider.isBlank()) {
            body.put("provider", provider);
        }
        if (history != null && !history.isEmpty()) {
            body.put("history", history);
        }
        if (context != null && !context.isEmpty()) {
            body.put("context", context);
        }
        return post("/api/chat", body);
    }

    @Override
    public Map<String, Object> generateQuestions(String topic, String subject, String resourceTitle,
                                                 String difficulty, int count, List<String> avoid,
                                                 String concept, String sourceContent) {
        Map<String, Object> body = new HashMap<>();
        body.put("topic", topic);
        body.put("subject", subject);
        body.put("resource_title", resourceTitle);
        body.put("difficulty", difficulty);
        body.put("count", count);
        body.put("avoid", avoid == null ? List.of() : avoid);
        body.put("concept", concept == null ? "" : concept);
        body.put("source_content", sourceContent == null ? "" : sourceContent);
        // The Adaptive Test screen always shows four options, so the learned
        // check is built from MCQs only. Asking for written shapes here produced
        // questions the test screen could not render.
        body.put("types", List.of("MCQ"));
        return post("/api/generate-questions", body);
    }

    @Override
    public Map<String, Object> generateVideoQuestions(String topic, String subject, String difficulty,
                                                      int count, List<String> avoid,
                                                      List<Map<String, Object>> videos) {
        Map<String, Object> body = new HashMap<>();
        body.put("topic", topic == null ? "" : topic);
        body.put("subject", subject == null ? "" : subject);
        body.put("difficulty", difficulty == null || difficulty.isBlank() ? "BEGINNER" : difficulty);
        body.put("count", count);
        body.put("avoid", avoid == null ? List.of() : avoid);
        body.put("videos", videos == null ? List.of() : videos);
        // Captions are fetched for each source before the model is called for
        // every clip, so this needs more room than an ordinary generation.
        return post("/api/generate-video-questions", body, Duration.ofSeconds(60));
    }

    @Override
    public Map<String, Object> extractContent(String url, String kind, Integer maxSeconds) {
        Map<String, Object> body = new HashMap<>();
        body.put("url", url == null ? "" : url);
        body.put("kind", kind == null || kind.isBlank() ? "AUTO" : kind);
        body.put("max_seconds", maxSeconds);
        // Reading a page can be slow, and the caller waits on it before it can
        // generate anything, so it gets longer than a model call would.
        return post("/api/extract-content", body, Duration.ofSeconds(45));
    }

    @Override
    public Map<String, Object> generateLesson(String topic, String subject, String difficulty,
                                              String description) {
        Map<String, Object> body = new HashMap<>();
        body.put("topic", topic == null ? "" : topic);
        body.put("subject", subject == null ? "" : subject);
        body.put("difficulty", difficulty == null || difficulty.isBlank() ? "BEGINNER" : difficulty);
        body.put("description", description == null ? "" : description);
        // Writing a lesson is a larger completion than a chat reply, so it gets
        // more room than the default thirty seconds.
        return post("/api/lesson", body, Duration.ofSeconds(45));
    }

    @Override
    public Map<String, Object> weaknessSummary(Map<String, Object> quizResult) {
        // An LLM completion is slower than a rule lookup, so allow a little
        // more time than the default thirty seconds.
        return post("/api/weakness-summary",
                quizResult == null ? Collections.emptyMap() : quizResult,
                Duration.ofSeconds(45));
    }

    private Map<String, Object> post(String path, Map<String, Object> body) {
        return post(path, body, Duration.ofSeconds(30));
    }

    private Map<String, Object> post(String path, Map<String, Object> body, Duration timeout) {
        try {
            return webClient.post()
                    .uri(path)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body == null ? Collections.emptyMap() : body)
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {})
                    .timeout(timeout)
                    .block();
        } catch (Exception ex) {
            log.warn("AI service call failed for {}: {}", path, ex.getMessage());
            return fallback(path, body);
        }
    }

    private Map<String, Object> fallback(String path, Map<String, Object> body) {
        return Map.of(
                "available", false,
                "message", "AI service is currently unavailable. Please try again later.",
                "path", path);
    }
}
