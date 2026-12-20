package com.intentacl.verification;

import com.intentacl.rule.Protocol;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/** Doğrulama ajanının HTTP/JSON arayüzü (SDD AR-05): {@code GET /hosts}, {@code POST /probe}. */
public final class HttpAgentClient implements AgentClient {

    private static final ObjectMapper JSON = JsonMapper.builder().build();

    /** Ajan yanıtının en büyük boyutu; bozuk bir ajan belleği doldurmasın. */
    static final int MAX_RESPONSE_BYTES = 64 * 1024;
    /** Host listesinin en çok kaç host içerebileceği. */
    static final int MAX_HOSTS = 256;
    /** Ajandan gelip kaydedilen ve gösterilen metinlerin (host adı, açıklama, hata) en büyük uzunluğu. */
    static final int MAX_TEXT = 300;

    private final String baseUrl;
    private final Duration timeout;
    private final HttpClient http;

    /**
     * @param baseUrl ajanın adresi, ör. {@code http://127.0.0.1:8000}
     * @param timeout bir isteğin en uzun süresi; bir deneme ajanda birkaç saniye sürebilir
     */
    public HttpAgentClient(String baseUrl, Duration timeout) {
        Objects.requireNonNull(baseUrl, "baseUrl");
        URI uri;
        try {
            uri = new URI(baseUrl.strip());
        } catch (java.net.URISyntaxException e) {
            // İleti adresi içerir (içinde parola olabilir); yalnızca genel bir hata ver
            throw new IllegalArgumentException("Doğrulama ajanı adresi geçersiz");
        }
        if (!"http".equals(uri.getScheme()) && !"https".equals(uri.getScheme())) {
            throw new IllegalArgumentException("Doğrulama ajanı adresi http ya da https olmalı");
        }
        // Adres günlüğe ve hata iletilerine yazılır: içinde parola, sorgu ya da parça olmamalı
        if (uri.getHost() == null || uri.getRawUserInfo() != null || uri.getRawQuery() != null
                || uri.getRawFragment() != null) {
            throw new IllegalArgumentException("Doğrulama ajanı adresi yalnızca şema, makine, port ve yoldan oluşmalı "
                    + "(kullanıcı bilgisi, sorgu ve parça olamaz)");
        }
        this.baseUrl = baseUrl.strip().replaceAll("/+$", "");
        this.timeout = Objects.requireNonNull(timeout, "timeout");
        // Ajan Python http.server ile yazıldı: HTTP/2 (h2c) yükseltmesi istenmez.
        this.http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(timeout).build();
    }

    public String baseUrl() {
        return baseUrl;
    }

    @Override
    public List<AgentHost> hosts() {
        JsonNode root = send(HttpRequest.newBuilder(URI.create(baseUrl + "/hosts")).timeout(timeout).GET().build());
        JsonNode hosts = root.path("hosts");
        if (!hosts.isArray()) {
            throw new VerificationException.AgentUnavailable("Doğrulama ajanının host listesi anlaşılamadı", null);
        }
        if (hosts.size() > MAX_HOSTS) {
            throw new VerificationException.AgentUnavailable("Doğrulama ajanının host listesi çok uzun ("
                    + hosts.size() + " > " + MAX_HOSTS + ")", null);
        }
        List<AgentHost> result = new ArrayList<>();
        for (JsonNode h : hosts) {
            String name = h.path("name").asString("");
            String ip = h.path("ip").asString("");
            // Yalnızca kısa adlı ve maskesiz IPv4 adresli hostlar; ötekiler deneme için seçilemez
            if (!name.isBlank() && name.length() <= MAX_TEXT && isBareIpv4(ip)) {
                result.add(new AgentHost(name, ip));
            }
        }
        return List.copyOf(result);
    }

    @Override
    public ProbeResult probe(String sourceHost, String destinationIp, Protocol protocol, Integer port) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("source", sourceHost);
        body.put("destination", destinationIp);
        body.put("protocol", protocol.name().toLowerCase(Locale.ROOT));
        if (port != null) {
            body.put("port", port);
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/probe")).timeout(timeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body))).build();
        JsonNode root = send(request);
        JsonNode reachable = root.path("reachable");
        if (!reachable.isBoolean()) {
            throw new VerificationException.AgentUnavailable("Doğrulama ajanının deneme yanıtı anlaşılamadı", null);
        }
        return new ProbeResult(reachable.asBoolean(), cap(root.path("detail").asString("")),
                root.path("durationMs").asLong(0));
    }

    /**
     * Gövdeyi süre sınırıyla okur. İstek zaman aşımı JDK 26'dan önce yalnızca başlıkları kapsar; başlığı
     * gönderip gövdede takılan bir ajan, doğrulamayı (ve onay kilidini) süresiz bekletmesin.
     */
    private byte[] readWithin(java.io.InputStream in) throws IOException {
        java.util.concurrent.CompletableFuture<byte[]> read = java.util.concurrent.CompletableFuture.supplyAsync(() -> {
            try {
                return in.readNBytes(MAX_RESPONSE_BYTES + 1);
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
        try {
            return read.get(timeout.toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (java.util.concurrent.TimeoutException e) {
            read.cancel(true);
            in.close();
            throw new VerificationException.AgentUnavailable("Doğrulama ajanının yanıtı " + timeout.toSeconds()
                    + " sn içinde tamamlanmadı", null);
        } catch (java.util.concurrent.ExecutionException e) {
            throw e.getCause() instanceof java.io.UncheckedIOException u ? u.getCause()
                    : new IOException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            in.close();
            throw new VerificationException.AgentUnavailable("Doğrulama ajanı beklenirken kesildi", e);
        }
    }

    private static boolean isBareIpv4(String ip) {
        try {
            return com.intentacl.rule.IpPrefix.parse(ip).toString().equals(ip + "/32");
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static String cap(String text) {
        String oneLine = text.replaceAll("\\s+", " ").strip();
        return oneLine.length() <= MAX_TEXT ? oneLine : oneLine.substring(0, MAX_TEXT) + "…";
    }

    private JsonNode send(HttpRequest request) {
        HttpResponse<java.io.InputStream> response;
        String body;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (java.io.InputStream in = response.body()) {
                byte[] bytes = readWithin(in);
                if (bytes.length > MAX_RESPONSE_BYTES) {
                    throw new VerificationException.AgentUnavailable("Doğrulama ajanının yanıtı çok büyük (> "
                            + MAX_RESPONSE_BYTES + " bayt)", null);
                }
                body = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            throw new VerificationException.AgentUnavailable("Doğrulama ajanına ulaşılamıyor (" + baseUrl + "): "
                    + cap(String.valueOf(e.getMessage())), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new VerificationException.AgentUnavailable("Doğrulama ajanı beklenirken kesildi", e);
        }
        JsonNode root;
        try {
            root = JSON.readTree(body);
        } catch (JacksonException e) {
            throw new VerificationException.AgentUnavailable("Doğrulama ajanının yanıtı JSON değil (HTTP "
                    + response.statusCode() + ")", e);
        }
        if (response.statusCode() != 200) {
            throw new VerificationException.AgentUnavailable("Doğrulama ajanı isteği reddetti (HTTP "
                    + response.statusCode() + "): " + cap(root.path("error").asString("")), null);
        }
        return root;
    }
}
