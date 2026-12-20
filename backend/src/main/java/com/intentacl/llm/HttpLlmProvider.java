package com.intentacl.llm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * HTTP üzerinden konuşan sağlayıcıların ortak gövdesi: istek kurma, zaman ölçme, hata eşleme.
 * Sağlayıcıya özgü olan yalnızca yol, istek gövdesi, kimlik doğrulama başlığı ve yanıt ayrıştırma
 * olduğundan bunlar alt sınıflara bırakılmıştır.
 *
 * <p>Ryu bağdaştırıcısıyla (YB-12) aynı deseni izler: JDK'nin {@code java.net.http.HttpClient}
 * sınıfı kullanılır, ek bağımlılık gerekmez.
 */
abstract class HttpLlmProvider implements LlmProvider {

    private static final Logger LOG = LoggerFactory.getLogger("com.intentacl.llm.cagri");

    protected final LlmProperties properties;
    protected final ObjectMapper json = JsonMapper.builder().build();

    private final HttpClient http;

    protected HttpLlmProvider(LlmProperties properties) {
        this.properties = Objects.requireNonNull(properties, "properties");
        this.http = HttpClient.newBuilder().connectTimeout(properties.timeout()).build();
    }

    /** Sağlayıcının sohbet uç noktası, ör. {@code /api/chat}. */
    protected abstract String path();

    /** İstek gövdesi; sıcaklık {@link LlmProperties#temperature()} değerinden gelmelidir. */
    protected abstract Map<String, Object> requestBody(LlmRequest request);

    /** Kimlik doğrulama başlığı ekler; gerekmiyorsa hiçbir şey yapmaz. */
    protected void authorize(HttpRequest.Builder builder) {
        // Varsayılan: kimlik doğrulama yok (yerel Ollama).
    }

    /** Model listesinin yolu, ör. {@code /api/tags}. */
    protected abstract String modelsPath();

    /** Model listesi yanıtından model adlarını çıkarır. */
    protected abstract List<String> parseModels(Map<?, ?> body);

    /** Sağlayıcıya özgü yanıt gövdesinden metni ve token sayılarını çıkarır. */
    protected abstract Parsed parse(Map<?, ?> body);

    /** Ayrıştırılmış yanıt. */
    protected record Parsed(String text, String model, int promptTokens, int completionTokens) {
    }

    @Override
    public String model() {
        return properties.model();
    }

    @Override
    public LlmResponse complete(LlmRequest request) {
        Objects.requireNonNull(request, "request");
        String body = json.writeValueAsString(requestBody(request));
        URI uri = URI.create(properties.baseUrl() + path());
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
                .timeout(properties.timeout())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        authorize(builder);

        long start = System.nanoTime();
        HttpResponse<String> response;
        try {
            response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw unreachable(uri, millisSince(start), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unreachable(uri, millisSince(start), e);
        }
        long millis = millisSince(start);

        if (response.statusCode() != 200) {
            String detail = response.body() == null || response.body().isBlank()
                    ? "HTTP " + response.statusCode()
                    : response.body().strip();
            throw LlmException.badResponse(
                    name() + " hata döndürdü (HTTP " + response.statusCode() + "): "
                            + LlmResponse.truncate(detail), response.statusCode());
        }

        Object parsed;
        try {
            parsed = json.readValue(response.body(), Object.class);
        } catch (JacksonException e) {
            throw LlmException.badResponse(
                    name() + " yanıtı JSON olarak okunamadı: " + e.getMessage(), 200);
        }
        if (!(parsed instanceof Map<?, ?> map)) {
            throw LlmException.badResponse(
                    name() + " yanıtı bir JSON nesnesi değil: " + LlmResponse.truncate(response.body()), 200);
        }

        Parsed result = parse(map);
        if (result.text() == null || result.text().isBlank()) {
            throw LlmException.badResponse(
                    name() + " boş yanıt döndürdü: " + LlmResponse.truncate(response.body()), 200);
        }
        LlmResponse llmResponse = new LlmResponse(result.text(), result.model(), result.promptTokens(),
                result.completionTokens(), millis, Instant.now());
        if (LOG.isDebugEnabled()) {
            LOG.debug("{} {} → {}", name(), uri, llmResponse.describe());
        }
        return llmResponse;
    }

    @Override
    public List<String> availableModels() {
        URI uri = URI.create(properties.baseUrl() + modelsPath());
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri).timeout(properties.timeout()).GET();
        authorize(builder);
        long start = System.nanoTime();
        HttpResponse<String> response;
        try {
            response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw unreachable(uri, millisSince(start), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unreachable(uri, millisSince(start), e);
        }
        if (response.statusCode() != 200) {
            throw LlmException.badResponse(name() + " model listesini vermedi (HTTP " + response.statusCode() + ")",
                    response.statusCode());
        }
        Object parsed;
        try {
            parsed = json.readValue(response.body(), Object.class);
        } catch (JacksonException e) {
            throw LlmException.badResponse(name() + " model listesi JSON olarak okunamadı", 200);
        }
        if (!(parsed instanceof Map<?, ?> map)) {
            throw LlmException.badResponse(name() + " model listesi bir JSON nesnesi değil", 200);
        }
        return parseModels(map).stream().sorted().toList();
    }

    /** {@code body[listKey][*][nameKey]} değerlerini toplar; biçim uymazsa boş liste. */
    protected static List<String> names(Map<?, ?> body, String listKey, String nameKey) {
        List<String> out = new ArrayList<>();
        if (body.get(listKey) instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> m && m.get(nameKey) instanceof String s && !s.isBlank()) {
                    out.add(s);
                }
            }
        }
        return out;
    }

    private LlmException unreachable(URI uri, long millis, Throwable cause) {
        return LlmException.unreachable(
                name() + " sağlayıcısına ulaşılamıyor (" + uri + ", " + millis + " ms): "
                        + cause.getMessage(), cause);
    }

    private static long millisSince(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }

    /** JSON'dan gelen sayıyı int'e çevirir; sayı değilse 0 döner. */
    protected static int intOf(Object value) {
        return value instanceof Number n ? n.intValue() : 0;
    }

    /** İç içe bir alanı güvenle okur; yoksa null döner. */
    protected static Object field(Map<?, ?> map, String key) {
        return map.get(key);
    }
}
