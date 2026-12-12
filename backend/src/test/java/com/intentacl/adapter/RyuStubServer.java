package com.intentacl.adapter;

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
import java.util.Objects;

/**
 * Ryu yerine duran küçük bir HTTP sunucusu. Bağdaştırıcı gerçek HTTP üzerinden konuşur; sunucu
 * sırayla verilen hazır yanıtları döner ve aldığı istekleri kaydeder.
 *
 * <p>Yanıtlar docs/ryu-deneme-notlari.md 6. bölümünde kaydedilmiş gerçek Ryu çıktılarıdır; böylece
 * sanal makine açık olmadan da bağdaştırıcının sözleşmesi sınanabilir. Gerçek Ryu'ya karşı çalışan
 * sınama {@link RyuIntegrationTest} içindedir.
 *
 * <p>JDK'nin {@code com.sun.net.httpserver} sunucusunu kullanır; ek bağımlılık gerekmez.
 */
public final class RyuStubServer implements AutoCloseable {

    /** Sunucuya gelen bir istek. */
    public record ReceivedRequest(String method, String path, String body) {
    }

    /** Sunucunun döneceği hazır yanıt. */
    public record StubResponse(int status, String body, String contentType) {

        public static StubResponse json(Object value) {
            return new StubResponse(200, JsonWriter.write(value), "application/json");
        }

        /** Geçersiz istekte Ryu düz metin döner (docs/ryu-deneme-notlari.md 6.4). */
        public static StubResponse text(int status, String body) {
            return new StubResponse(status, body, "text/plain");
        }
    }

    private final HttpServer server;
    private final Deque<StubResponse> responses = new ArrayDeque<>();
    private final List<ReceivedRequest> received = Collections.synchronizedList(new ArrayList<>());

    private RyuStubServer(HttpServer server) {
        this.server = server;
    }

    /** Boş bir bağlantı noktasında sunucuyu başlatır. */
    public static RyuStubServer start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            RyuStubServer stub = new RyuStubServer(server);
            server.createContext("/", stub::handle);
            server.setExecutor(null);
            server.start();
            return stub;
        } catch (IOException e) {
            throw new UncheckedIOException("Sahte Ryu sunucusu başlatılamadı", e);
        }
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** Bağdaştırıcıyı bu sunucuya bağlar. */
    public RyuProperties properties() {
        return RyuProperties.DEFAULTS.withBaseUrl(baseUrl());
    }

    /** Sıradaki yanıtları ekler; istekler bu sırayla yanıtlanır. */
    public RyuStubServer enqueue(StubResponse... items) {
        responses.addAll(List.of(items));
        return this;
    }

    public RyuStubServer enqueue(List<StubResponse> items) {
        responses.addAll(items);
        return this;
    }

    /** Alınan istekler, alındıkları sırayla. */
    public List<ReceivedRequest> received() {
        synchronized (received) {
            return List.copyOf(received);
        }
    }

    /** Yanıtlanmadan kalan hazır yanıt sayısı. */
    public int pendingResponses() {
        return responses.size();
    }

    public void reset() {
        responses.clear();
        received.clear();
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            received.add(new ReceivedRequest(exchange.getRequestMethod(),
                    exchange.getRequestURI().getPath(), body));
            StubResponse response = responses.poll();
            if (response == null) {
                // Beklenmeyen fazladan istek: testte açıkça görünsün.
                send(exchange, new StubResponse(599, "Sahte sunucuda bu istek icin hazir yanit yok",
                        "text/plain"));
                return;
            }
            send(exchange, response);
        }
    }

    private static void send(HttpExchange exchange, StubResponse response) throws IOException {
        byte[] bytes = Objects.requireNonNullElse(response.body(), "").getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", response.contentType());
        exchange.sendResponseHeaders(response.status(), bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
