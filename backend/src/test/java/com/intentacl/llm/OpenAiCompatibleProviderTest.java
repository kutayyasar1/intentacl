package com.intentacl.llm;

import com.intentacl.llm.LlmStubServer.StubResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * OpenAI uyumlu sağlayıcının sözleşmesi. Aynı sözleşmeyi sunan bütün hizmetler yalnızca adres
 * değiştirilerek kullanılabilmelidir (SRS FR-08).
 */
class OpenAiCompatibleProviderTest {

    private static final LlmRequest REQUEST = new LlmRequest("sistem", "istek");
    private static final String KEY = "sk-test-anahtar";

    @Test
    @DisplayName("Başarılı çağrı: choices[0].message.content ve usage okunur")
    void successfulCallIsParsed() {
        try (LlmStubServer stub = LlmStubServer.start()) {
            stub.enqueue(StubResponse.openai("{\"durum\":\"tamam\"}", "gpt-4o-mini", 200, 50));
            LlmProvider provider = new OpenAiCompatibleProvider(stub.openaiProperties(), KEY);

            LlmResponse response = provider.complete(REQUEST);

            assertThat(response.text()).isEqualTo("{\"durum\":\"tamam\"}");
            assertThat(response.model()).isEqualTo("gpt-4o-mini");
            assertThat(response.promptTokens()).isEqualTo(200);
            assertThat(response.completionTokens()).isEqualTo(50);
            assertThat(provider.name()).isEqualTo("openai");
        }
    }

    @Test
    @DisplayName("İstek: /v1/chat/completions, Bearer başlığı, sıcaklık 0, json_object")
    void requestCarriesAuthorizationAndFormat() {
        try (LlmStubServer stub = LlmStubServer.start()) {
            stub.enqueue(StubResponse.openai("{}", "m", 1, 1));
            new OpenAiCompatibleProvider(stub.openaiProperties(), KEY).complete(REQUEST);

            LlmStubServer.ReceivedRequest request = stub.lastRequest();
            assertThat(request.path()).isEqualTo("/v1/chat/completions");
            assertThat(request.authorization()).isEqualTo("Bearer " + KEY);
            assertThat(request.body())
                    .contains("\"temperature\":0.0")
                    .contains("json_object")
                    .doesNotContain(KEY);
        }
    }

    @Test
    @DisplayName("usage alanı yoksa token sayıları 0 olur")
    void missingUsageBecomesZero() {
        try (LlmStubServer stub = LlmStubServer.start()) {
            stub.enqueue(StubResponse.raw(200,
                    "{\"choices\":[{\"message\":{\"content\":\"merhaba\"}}]}"));
            LlmResponse response =
                    new OpenAiCompatibleProvider(stub.openaiProperties(), KEY).complete(REQUEST);
            assertThat(response.totalTokens()).isZero();
        }
    }

    @Test
    @DisplayName("choices boş veya biçimsizse boş yanıt hatası verilir")
    void malformedChoicesAreRejected() {
        for (String body : new String[]{
                "{\"choices\":[]}",
                "{\"choices\":[{}]}",
                "{\"choices\":\"metin\"}",
                "{}"}) {
            try (LlmStubServer stub = LlmStubServer.start()) {
                stub.enqueue(StubResponse.raw(200, body));
                LlmProvider provider = new OpenAiCompatibleProvider(stub.openaiProperties(), KEY);
                assertThatThrownBy(() -> provider.complete(REQUEST))
                        .as("gövde: %s", body)
                        .isInstanceOf(LlmException.class)
                        .hasMessageContaining("boş yanıt");
            }
        }
    }

    @Test
    @DisplayName("Kota veya yetki hatası ulaşılabilir sayılır, yeniden denenmez")
    void quotaErrorIsReachable() {
        try (LlmStubServer stub = LlmStubServer.start()) {
            stub.enqueue(StubResponse.raw(429, "{\"error\":{\"message\":\"rate limit\"}}"));
            LlmProvider provider = new OpenAiCompatibleProvider(stub.openaiProperties(), KEY);

            assertThatThrownBy(() -> provider.complete(REQUEST))
                    .isInstanceOf(LlmException.class)
                    .hasMessageContaining("429")
                    .hasMessageContaining("rate limit");
        }
    }

    @Test
    @DisplayName("Boş API anahtarı reddedilir")
    void blankApiKeyIsRejected() {
        LlmProperties properties = LlmProperties.DEFAULTS.withProvider("openai");
        assertThatThrownBy(() -> new OpenAiCompatibleProvider(properties, " "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("anahtar");
        assertThatThrownBy(() -> new OpenAiCompatibleProvider(properties, null))
                .isInstanceOf(NullPointerException.class);
    }
}
