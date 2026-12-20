package com.intentacl.llm;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Yerel Ollama sağlayıcısı (SDD Çizelge 3.1: yerel model ayağı).
 *
 * <p>{@code POST /api/chat} uç noktasını kullanır. {@code stream=false} tek parçalık yanıt,
 * {@code format=json} ise modelin yalnızca JSON üretmesini ister; bu, ara temsil şemasına uyan
 * çıktı alma olasılığını belirgin biçimde artırır. Sıcaklık SRS FR-09 gereği ayarlardan gelir ve
 * varsayılanı 0'dır.
 *
 * <p>Ollama kurulu değilse ya da çalışmıyorsa bağlantı kurulamaz ve
 * {@link LlmException#reachable()} {@code false} olur.
 */
public class OllamaProvider extends HttpLlmProvider {

    public static final String NAME = "ollama";
    static final String PATH = "/api/chat";

    public OllamaProvider(LlmProperties properties) {
        super(properties);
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
        return "/api/tags";
    }

    @Override
    protected List<String> parseModels(Map<?, ?> body) {
        return names(body, "models", "name");
    }

    @Override
    protected Map<String, Object> requestBody(LlmRequest request) {
        Map<String, Object> options = new LinkedHashMap<>();
        options.put("temperature", properties.temperature());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.model());
        body.put("stream", false);
        body.put("format", "json");
        body.put("options", options);
        body.put("messages", List.of(
                Map.of("role", "system", "content", request.system()),
                Map.of("role", "user", "content", request.user())));
        return body;
    }

    @Override
    protected Parsed parse(Map<?, ?> body) {
        String text = "";
        if (field(body, "message") instanceof Map<?, ?> message
                && field(message, "content") instanceof String content) {
            text = content;
        }
        String model = field(body, "model") instanceof String m ? m : properties.model();
        return new Parsed(text, model,
                intOf(field(body, "prompt_eval_count")),
                intOf(field(body, "eval_count")));
    }
}
