package com.intentacl.llm;

import com.intentacl.llm.LlmStubServer.StubResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * Yerel Ollama sağlayıcısının sözleşmesi: istek gövdesi, yanıt ayrıştırma ve hata yolları.
 * Gerçek Ollama olmadan, sahte bir HTTP sunucusuna karşı çalışır.
 */
class OllamaProviderTest {

    private static final LlmRequest REQUEST = new LlmRequest("sistem iletisi", "istek metni");

    @Test
    @DisplayName("Başarılı çağrı: metin, model ve token sayıları okunur (FR-13)")
    void successfulCallIsParsed() {
        try (LlmStubServer stub = LlmStubServer.start()) {
            stub.enqueue(StubResponse.ollama("{\"durum\":\"tamam\"}", "qwen2.5:7b-instruct", 120, 35));
            LlmProvider provider = new OllamaProvider(stub.ollamaProperties());

            LlmResponse response = provider.complete(REQUEST);

            assertThat(response.text()).isEqualTo("{\"durum\":\"tamam\"}");
            assertThat(response.model()).isEqualTo("qwen2.5:7b-instruct");
            assertThat(response.promptTokens()).isEqualTo(120);
            assertThat(response.completionTokens()).isEqualTo(35);
            assertThat(response.totalTokens()).isEqualTo(155);
            assertThat(response.hasTokenCounts()).isTrue();
            assertThat(response.durationMillis()).isGreaterThanOrEqualTo(0);
            assertThat(provider.name()).isEqualTo("ollama");
            assertThat(provider.model()).isEqualTo("qwen2.5:7b-instruct");
        }
    }

    @Test
    @DisplayName("İstek gövdesi: /api/chat, stream kapalı, format json, sıcaklık 0 (FR-09)")
    void requestBodyCarriesRequiredFields() {
        try (LlmStubServer stub = LlmStubServer.start()) {
            stub.enqueue(StubResponse.ollama("{}", "m", 1, 1));
            new OllamaProvider(stub.ollamaProperties()).complete(REQUEST);

            LlmStubServer.ReceivedRequest request = stub.lastRequest();
            assertThat(request.method()).isEqualTo("POST");
            assertThat(request.path()).isEqualTo("/api/chat");
            assertThat(request.body())
                    .contains("\"stream\":false")
                    .contains("\"format\":\"json\"")
                    .contains("\"temperature\":0.0")
                    .contains("sistem iletisi")
                    .contains("istek metni");
            assertThat(request.authorization()).as("yerel sağlayıcıda kimlik doğrulama yok").isNull();
        }
    }

    @Test
    @DisplayName("Token sayısı bildirilmezse 0 olur ve hasTokenCounts false döner")
    void missingTokenCountsBecomeZero() {
        try (LlmStubServer stub = LlmStubServer.start()) {
            stub.enqueue(StubResponse.raw(200,
                    "{\"message\":{\"role\":\"assistant\",\"content\":\"merhaba\"}}"));
            LlmResponse response = new OllamaProvider(stub.ollamaProperties()).complete(REQUEST);

            assertThat(response.totalTokens()).isZero();
            assertThat(response.hasTokenCounts()).isFalse();
            assertThat(response.model()).as("model alanı yoksa ayarlardaki ad kullanılır")
                    .isEqualTo(LlmProperties.DEFAULTS.model());
        }
    }

    @Test
    @DisplayName("HTTP hatası: durum kodu ve gövde hata iletisinde geçer")
    void httpErrorIsReported() {
        try (LlmStubServer stub = LlmStubServer.start()) {
            stub.enqueue(StubResponse.raw(404, "model \"yok\" not found"));
            LlmProvider provider = new OllamaProvider(stub.ollamaProperties());

            LlmException e = catchThrowableOfType(LlmException.class, () -> provider.complete(REQUEST));
            assertThat(e).isNotNull();
            assertThat(e.reachable()).isTrue();
            assertThat(e.httpStatus()).isEqualTo(404);
            assertThat(e.getMessage()).contains("404").contains("not found");
        }
    }

    @Test
    @DisplayName("Gövdesiz hata yanıtında da HTTP kodu bildirilir")
    void emptyErrorBodyStillReportsStatus() {
        try (LlmStubServer stub = LlmStubServer.start()) {
            stub.enqueue(StubResponse.raw(500, ""));
            LlmProvider provider = new OllamaProvider(stub.ollamaProperties());

            assertThatThrownBy(() -> provider.complete(REQUEST))
                    .isInstanceOf(LlmException.class)
                    .hasMessageContaining("HTTP 500");
        }
    }

    @Test
    @DisplayName("JSON olmayan yanıt ve JSON dizisi reddedilir")
    void nonObjectResponsesAreRejected() {
        try (LlmStubServer stub = LlmStubServer.start()) {
            stub.enqueue(StubResponse.raw(200, "bu JSON değil"));
            LlmProvider provider = new OllamaProvider(stub.ollamaProperties());
            assertThatThrownBy(() -> provider.complete(REQUEST))
                    .isInstanceOf(LlmException.class)
                    .hasMessageContaining("JSON olarak okunamadı");
        }
        try (LlmStubServer stub = LlmStubServer.start()) {
            stub.enqueue(StubResponse.raw(200, "[1,2,3]"));
            LlmProvider provider = new OllamaProvider(stub.ollamaProperties());
            assertThatThrownBy(() -> provider.complete(REQUEST))
                    .isInstanceOf(LlmException.class)
                    .hasMessageContaining("JSON nesnesi değil");
        }
    }

    @Test
    @DisplayName("Boş içerik reddedilir: yeniden deneme yerine sağlayıcı hatası olur")
    void blankContentIsRejected() {
        try (LlmStubServer stub = LlmStubServer.start()) {
            stub.enqueue(StubResponse.ollama("   ", "m", 1, 1));
            LlmProvider provider = new OllamaProvider(stub.ollamaProperties());
            assertThatThrownBy(() -> provider.complete(REQUEST))
                    .isInstanceOf(LlmException.class)
                    .hasMessageContaining("boş yanıt");
        }
        try (LlmStubServer stub = LlmStubServer.start()) {
            stub.enqueue(StubResponse.raw(200, "{\"done\":true}"));
            LlmProvider provider = new OllamaProvider(stub.ollamaProperties());
            assertThatThrownBy(() -> provider.complete(REQUEST))
                    .isInstanceOf(LlmException.class)
                    .hasMessageContaining("boş yanıt");
        }
    }

    @Test
    @DisplayName("Ollama çalışmıyorsa reachable=false olur")
    void unreachableProviderIsReported() throws IOException {
        int freePort;
        try (ServerSocket socket = new ServerSocket(0)) {
            freePort = socket.getLocalPort();
        }
        LlmProvider provider = new OllamaProvider(
                LlmProperties.DEFAULTS.withBaseUrl("http://127.0.0.1:" + freePort));

        LlmException e = catchThrowableOfType(LlmException.class, () -> provider.complete(REQUEST));
        assertThat(e).isNotNull();
        assertThat(e.reachable()).isFalse();
        assertThat(e.httpStatus()).isZero();
        assertThat(e.getMessage()).contains("ulaşılamıyor");
    }

    @Test
    @DisplayName("Zaman aşımı da ulaşılamama sayılır")
    void timeoutCountsAsUnreachable() throws IOException {
        try (ServerSocket silent = new ServerSocket(0)) {
            LlmProperties properties = new LlmProperties("ollama",
                    "http://127.0.0.1:" + silent.getLocalPort(), "m", 0.0,
                    Duration.ofMillis(250), 2, "ANAHTAR", 0.0);
            LlmProvider provider = new OllamaProvider(properties);

            LlmException e = catchThrowableOfType(LlmException.class, () -> provider.complete(REQUEST));
            assertThat(e).isNotNull();
            assertThat(e.reachable()).isFalse();
        }
    }
}
