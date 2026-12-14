package com.intentacl.llm;

import com.intentacl.testutil.JsonWriter;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * LLM sağlayıcısı yerine duran küçük bir HTTP sunucusu. Sağlayıcı gerçek HTTP üzerinden konuşur;
 * sunucu sırayla verilen hazır yanıtları döner ve aldığı istekleri başlıklarıyla kaydeder.
 *
 * <p>{@link com.intentacl.adapter.RyuStubServer} ile aynı deseni izler; JDK'nin
 * {@code com.sun.net.httpserver} sunucusunu kullanır, ek bağımlılık gerekmez.
 */
public final class LlmStubServer implements AutoCloseable {

    /** Sunucuya gelen bir istek. */
    public record ReceivedRequest(String method, String path, String body, String authorization) {
    }

    /** Sunucunun döneceği hazır yanıt. */
    public record StubResponse(int status, String body) {

        public static StubResponse json(Object value) {
            return new StubResponse(200, JsonWriter.write(value));
        }

        public static StubResponse raw(int status, String body) {
            return new StubResponse(status, body);
        }

        /** Ollama'nın {@code /api/chat} yanıtı. */
        public static StubResponse ollama(String content, String model, int promptTokens, int evalCount) {
            return json(Map.of(
                    "model", model,
                    "message", Map.of("role", "assistant", "content", content),
                    "done", true,
                    "prompt_eval_count", promptTokens,
                    "eval_count", evalCount));
        }

        /** OpenAI uyumlu {@code /v1/chat/completions} yanıtı. */
        public static StubResponse openai(String content, String model, int promptTokens, int completionTokens) {
            return json(Map.of(
                    "model", model,
                    "choices", List.of(Map.of("message", Map.of("role", "assistant", "content", content),
                            "finish_reason", "stop")),
                    "usage", Map.of("prompt_tokens", promptTokens, "completion_tokens", completionTokens)));
        }
    }

    private final HttpServer server;
    private final Deque<StubResponse> responses = new ArrayDeque<>();
    private final List<ReceivedRequest> received = Collections.synchronizedList(new ArrayList<>());

    private LlmStubServer(HttpServer server) {
        this.server = server;
    }

    public static LlmStubServer start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            LlmStubServer stub = new LlmStubServer(server);
            server.createContext("/", stub::handle);
            server.setExecutor(null);
            server.start();
            return stub;
        } catch (IOException e) {
            throw new UncheckedIOException("Sahte LLM sunucusu başlatılamadı", e);
        }
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** Yerel Ollama ayarlarını bu sunucuya yönlendirir. */
    public LlmProperties ollamaProperties() {
        return LlmProperties.DEFAULTS.withBaseUrl(baseUrl());
    }

    /** OpenAI uyumlu ayarları bu sunucuya yönlendirir. */
    public LlmProperties openaiProperties() {
        return LlmProperties.DEFAULTS.withProvider(LlmProperties.OPENAI).withBaseUrl(baseUrl());
    }

    public LlmStubServer enqueue(StubResponse... items) {
        responses.addAll(List.of(items));
        return this;
    }

    public List<ReceivedRequest> received() {
        synchronized (received) {
            return List.copyOf(received);
        }
    }

    public ReceivedRequest lastRequest() {
        List<ReceivedRequest> all = received();
        return all.get(all.size() - 1);
    }

    public int pendingResponses() {
        return responses.size();
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            received.add(new ReceivedRequest(exchange.getRequestMethod(),
                    exchange.getRequestURI().getPath(), body,
                    exchange.getRequestHeaders().getFirst("Authorization")));
            StubResponse response = responses.poll();
            if (response == null) {
                send(exchange, new StubResponse(599, "Sahte sunucuda bu istek icin hazir yanit yok"));
                return;
            }
            send(exchange, response);
        }
    }

    private static void send(HttpExchange exchange, StubResponse response) throws IOException {
        byte[] bytes = Objects.requireNonNullElse(response.body(), "").getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(response.status(), bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
