package com.intentacl.llm;

import java.net.http.HttpRequest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * OpenAI uyumlu sohbet API'si için sağlayıcı (SDD Çizelge 3.1: bulut model ayağı).
 *
 * <p>{@code POST /v1/chat/completions} uç noktasını kullanır. Aynı sözleşmeyi sunan bütün
 * hizmetler (OpenAI, OpenRouter, Groq, LM Studio, vLLM) yalnızca {@code intentacl.llm.base-url}
 * değiştirilerek kullanılabilir; kod değişikliği gerekmez (SRS FR-08).
 *
 * <p>API anahtarı yapılandırma dosyasında değil, ortam değişkeninde tutulur
 * ({@link LlmProperties#apiKeyEnv()}) ve yalnızca {@code Authorization} başlığında kullanılır;
 * günlüklere yazılmaz.
 */
public class OpenAiCompatibleProvider extends HttpLlmProvider {

    public static final String NAME = "openai";
    static final String PATH = "/v1/chat/completions";

    private final String apiKey;

    public OpenAiCompatibleProvider(LlmProperties properties, String apiKey) {
        super(properties);
        this.apiKey = Objects.requireNonNull(apiKey, "apiKey");
        if (apiKey.isBlank()) {
            throw new IllegalArgumentException("API anahtarı boş olamaz");
        }
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    protected String path() {
        return PATH;
    }

    @Override
    protected String modelsPath() {
        return "/v1/models";
    }

    @Override
    protected List<String> parseModels(Map<?, ?> body) {
        return names(body, "data", "id");
    }

    @Override
    protected void authorize(HttpRequest.Builder builder) {
        builder.header("Authorization", "Bearer " + apiKey);
    }

    @Override
    protected Map<String, Object> requestBody(LlmRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.model());
        body.put("temperature", properties.temperature());
        body.put("response_format", Map.of("type", "json_object"));
        body.put("messages", List.of(
                Map.of("role", "system", "content", request.system()),
                Map.of("role", "user", "content", request.user())));
        return body;
    }

    @Override
    protected Parsed parse(Map<?, ?> body) {
        String text = "";
        if (field(body, "choices") instanceof List<?> choices && !choices.isEmpty()
                && choices.get(0) instanceof Map<?, ?> first
                && field(first, "message") instanceof Map<?, ?> message
                && field(message, "content") instanceof String content) {
            text = content;
        }
        String model = field(body, "model") instanceof String m ? m : properties.model();
        int promptTokens = 0;
        int completionTokens = 0;
        if (field(body, "usage") instanceof Map<?, ?> usage) {
            promptTokens = intOf(field(usage, "prompt_tokens"));
            completionTokens = intOf(field(usage, "completion_tokens"));
        }
        return new Parsed(text, model, promptTokens, completionTokens);
    }
}
