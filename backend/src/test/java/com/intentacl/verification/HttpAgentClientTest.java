package com.intentacl.verification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.intentacl.rule.Protocol;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Ajanın HTTP arayüzüyle konuşma (SDD AR-05); ajan yerine yerel bir HTTP sunucusu. */
class HttpAgentClientTest {

    HttpServer server;
    final List<String> bodies = new ArrayList<>();
    volatile int status = 200;
    volatile String hostsReply = "{\"hosts\":[{\"name\":\"guest1\",\"ip\":\"10.0.3.15\"},{\"name\":\"\",\"ip\":\"1.1.1.1\"}]}";
    volatile String probeReply = "{\"reachable\":true,\"detail\":\"TCP bağlantısı kuruldu\",\"durationMs\":42}";
    HttpAgentClient client;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/hosts", ex -> reply(ex, hostsReply));
        server.createContext("/probe", ex -> {
            bodies.add(ex.getRequestMethod() + " " + ex.getRequestHeaders().getFirst("Content-Type") + " "
                    + new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            reply(ex, probeReply);
        });
        server.start();
        client = new HttpAgentClient(" http://127.0.0.1:" + server.getAddress().getPort() + "/ ", Duration.ofSeconds(5));
    }

    private void reply(com.sun.net.httpserver.HttpExchange ex, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(status, bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void readsHostsAndSendsProbes() {
        assertThat(client.baseUrl()).doesNotEndWith("/").startsWith("http://127.0.0.1:");
        assertThat(client.hosts()).containsExactly(new AgentClient.AgentHost("guest1", "10.0.3.15"));

        assertThat(client.probe("guest1", "10.0.1.10", Protocol.TCP, 22))
                .isEqualTo(new AgentClient.ProbeResult(true, "TCP bağlantısı kuruldu", 42));
        probeReply = "{\"reachable\":false}";
        assertThat(client.probe("guest1", "10.0.1.10", Protocol.ICMP, null))
                .isEqualTo(new AgentClient.ProbeResult(false, "", 0));
        assertThat(bodies).containsExactly(
                "POST application/json {\"source\":\"guest1\",\"destination\":\"10.0.1.10\",\"protocol\":\"tcp\",\"port\":22}",
                "POST application/json {\"source\":\"guest1\",\"destination\":\"10.0.1.10\",\"protocol\":\"icmp\"}");
    }

    @Test
    void unusableRepliesAreAgentErrors() {
        hostsReply = "{\"hosts\":{}}";
        assertThatThrownBy(client::hosts).isInstanceOf(VerificationException.AgentUnavailable.class)
                .hasMessageContaining("host listesi");
        hostsReply = "<html>";
        assertThatThrownBy(client::hosts).hasMessageContaining("JSON değil (HTTP 200)");
        probeReply = "{\"reachable\":\"evet\"}";
        assertThatThrownBy(() -> client.probe("guest1", "10.0.1.10", Protocol.ICMP, null))
                .hasMessageContaining("deneme yanıtı");
        status = 400;
        probeReply = "{\"error\":\"Kaynak host topolojide yok\"}";
        assertThatThrownBy(() -> client.probe("x", "10.0.1.10", Protocol.ICMP, null))
                .isInstanceOf(VerificationException.AgentUnavailable.class)
                .hasMessage("Doğrulama ajanı isteği reddetti (HTTP 400): Kaynak host topolojide yok");

        server.stop(0);
        assertThatThrownBy(client::hosts).isInstanceOf(VerificationException.AgentUnavailable.class)
                .hasMessageContaining("ulaşılamıyor");
    }

    @Test
    void onlyHttpAddresses() {
        assertThatThrownBy(() -> new HttpAgentClient("ftp://ajan", Duration.ofSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HttpAgentClient("ajan:8000", Duration.ofSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);
        // Adres günlüğe ve hata iletilerine yazılır: parola, sorgu ve parça kabul edilmez
        for (String bad : List.of("http://kullanici:parola@127.0.0.1:8000", "http://127.0.0.1:8000/?anahtar=x",
                "http://127.0.0.1:8000/#x", "http:///yol", "http://kullanici:parola@[bozuk")) {
            assertThatThrownBy(() -> new HttpAgentClient(bad, Duration.ofSeconds(1)))
                    .as(bad).isInstanceOf(IllegalArgumentException.class).hasMessageNotContaining("parola");
        }
    }

    @Test
    void agentDataIsBounded() {
        hostsReply = "{\"hosts\":[{\"name\":\"a\",\"ip\":\"10.0.3.15/32\"},{\"name\":\"b\",\"ip\":\"x\"},"
                + "{\"name\":\"" + "c".repeat(301) + "\",\"ip\":\"10.0.3.16\"},{\"name\":\"d\",\"ip\":\"10.0.3.17\"}]}";
        assertThat(client.hosts()).containsExactly(new AgentClient.AgentHost("d", "10.0.3.17"));
        hostsReply = "{\"hosts\":[" + String.join(",", java.util.Collections.nCopies(257,
                "{\"name\":\"h\",\"ip\":\"10.0.0.1\"}")) + "]}";
        assertThatThrownBy(client::hosts).hasMessageContaining("çok uzun");
        hostsReply = "{\"hosts\":[],\"x\":\"" + "y".repeat(HttpAgentClient.MAX_RESPONSE_BYTES) + "\"}";
        assertThatThrownBy(client::hosts).isInstanceOf(VerificationException.AgentUnavailable.class)
                .hasMessageContaining("çok büyük");
        probeReply = "{\"reachable\":true,\"detail\":\"satır\\nbir " + "z".repeat(400) + "\"}";
        String detail = client.probe("guest1", "10.0.1.10", Protocol.ICMP, null).detail();
        assertThat(detail).startsWith("satır bir zz").endsWith("…").hasSize(HttpAgentClient.MAX_TEXT + 1);
    }

    @Test
    void aBodyThatNeverEndsTimesOut() throws IOException {
        server.createContext("/yavas", ex -> {
            ex.sendResponseHeaders(200, 100);
            ex.getResponseBody().write("{".getBytes(StandardCharsets.UTF_8));
            ex.getResponseBody().flush();
            try {
                Thread.sleep(5000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            ex.close();
        });
        HttpAgentClient slow = new HttpAgentClient("http://127.0.0.1:" + server.getAddress().getPort() + "/yavas",
                Duration.ofMillis(500));
        long start = System.nanoTime();
        assertThatThrownBy(slow::hosts).isInstanceOf(VerificationException.AgentUnavailable.class);
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(4));
    }

    @Test
    void anEmptyRunChangesNothingInMemory() {
        InMemoryVerificationStore store = new InMemoryVerificationStore();
        VerificationResult r = new VerificationResult(0, java.time.Instant.EPOCH, "#r", "ekle", "", "", "", null,
                VerificationResult.Expected.BELIRSIZ, null, VerificationResult.Verdict.ATLANDI, "");
        store.append(1, List.of(r));
        assertThat(store.append(1, List.of())).isEmpty();
        assertThat(store.latest(1)).containsExactly(r.withRun(1));
        assertThat(store.append(1, List.of(r))).containsExactly(r.withRun(2));
    }

    @Test
    void anInterruptedWaitIsReported() {
        Thread.currentThread().interrupt();
        try {
            assertThatThrownBy(client::hosts).isInstanceOf(VerificationException.AgentUnavailable.class);
        } finally {
            Thread.interrupted();
        }
    }
}
