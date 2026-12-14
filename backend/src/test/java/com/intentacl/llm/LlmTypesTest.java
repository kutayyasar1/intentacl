package com.intentacl.llm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * İstem, yanıt, hata ve sahte sağlayıcı tiplerinin davranışı.
 */
class LlmTypesTest {

    @Test
    @DisplayName("İstemde boş sistem ya da kullanıcı iletisi olamaz")
    void requestRejectsBlankMessages() {
        assertThatThrownBy(() -> new LlmRequest(" ", "istek"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("sistem");
        assertThatThrownBy(() -> new LlmRequest("sistem", "  "))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("kullanıcı");
        assertThatThrownBy(() -> new LlmRequest(null, "istek")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new LlmRequest("sistem", null)).isInstanceOf(NullPointerException.class);
        assertThat(new LlmRequest("abc", "de").length()).isEqualTo(5);
    }

    @Test
    @DisplayName("Yanıt negatif token ya da süre kabul etmez")
    void responseRejectsNegativeNumbers() {
        Instant now = Instant.now();
        assertThatThrownBy(() -> new LlmResponse("a", "m", -1, 0, 0, now))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("token");
        assertThatThrownBy(() -> new LlmResponse("a", "m", 0, -1, 0, now))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("token");
        assertThatThrownBy(() -> new LlmResponse("a", "m", 0, 0, -1, now))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("süre");
        assertThatThrownBy(() -> new LlmResponse(null, "m", 0, 0, 0, now))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("Uzun ham yanıt günlükte kısaltılır, JSON biçimi FR-13 alanlarını taşır")
    void responseJsonCarriesRequiredFields() {
        String uzun = "x".repeat(LlmResponse.MAX_TEXT_IN_LOG + 50);
        LlmResponse response = new LlmResponse(uzun, "model-a", 10, 20, 123, Instant.parse("2026-12-14T00:00:00Z"));

        assertThat(response.describe()).contains("model-a").contains("30 token").contains("123 ms");
        Map<String, Object> json = response.toJson();
        assertThat(json).containsEntry("model", "model-a")
                .containsEntry("istem_token", 10)
                .containsEntry("yanit_token", 20)
                .containsEntry("sure_ms", 123L)
                .containsEntry("zaman", "2026-12-14T00:00:00Z");
        assertThat((String) json.get("ham_yanit")).endsWith("karakter)")
                .hasSizeLessThan(uzun.length());
        assertThat(LlmResponse.truncate("kısa")).isEqualTo("kısa");
    }

    @Test
    @DisplayName("Hata türleri ulaşılabilirliği ve HTTP kodunu ayırır")
    void exceptionsCarryReachability() {
        LlmException unreachable = LlmException.unreachable("yok", new java.io.IOException("bağlanamadı"));
        assertThat(unreachable.reachable()).isFalse();
        assertThat(unreachable.httpStatus()).isZero();
        assertThat(unreachable.getCause()).isInstanceOf(java.io.IOException.class);

        LlmException bad = LlmException.badResponse("bozuk", 503);
        assertThat(bad.reachable()).isTrue();
        assertThat(bad.httpStatus()).isEqualTo(503);
        assertThat(bad.getCause()).isNull();
    }

    @Test
    @DisplayName("Sahte sağlayıcı yanıtları sırayla döndürür ve istemleri kaydeder")
    void scriptedProviderReturnsRepliesInOrder() {
        LlmProvider.Scripted provider = LlmProvider.scripted("bir", "iki").withModel("sahte-7b");
        assertThat(provider.name()).isEqualTo("sahte");
        assertThat(provider.model()).isEqualTo("sahte-7b");
        assertThat(provider.pendingReplies()).isEqualTo(2);

        assertThat(provider.complete(new LlmRequest("s", "a")).text()).isEqualTo("bir");
        assertThat(provider.complete(new LlmRequest("s", "b")).text()).isEqualTo("iki");

        assertThat(provider.callCount()).isEqualTo(2);
        assertThat(provider.received()).extracting(LlmRequest::user).containsExactly("a", "b");
        assertThat(provider.pendingReplies()).isZero();
    }

    @Test
    @DisplayName("Sahte sağlayıcı sıra bittiğinde ve kurgulanan hatalarda hata atar")
    void scriptedProviderCanFail() {
        LlmProvider.Scripted empty = LlmProvider.scripted(List.of());
        assertThatThrownBy(() -> empty.complete(new LlmRequest("s", "u")))
                .isInstanceOf(LlmException.class).hasMessageContaining("hazır yanıt yok");

        LlmProvider.Scripted failing = LlmProvider.scripted(LlmProvider.Scripted.FAIL_UNREACHABLE);
        LlmException e = catchThrowableOfType(LlmException.class,
                () -> failing.complete(new LlmRequest("s", "u")));
        assertThat(e).isNotNull();
        assertThat(e.reachable()).isFalse();

        LlmProvider.Scripted badResponse = LlmProvider.scripted()
                .enqueue(LlmProvider.Scripted.FAIL_BAD_RESPONSE);
        LlmException bad = catchThrowableOfType(LlmException.class,
                () -> badResponse.complete(new LlmRequest("s", "u")));
        assertThat(bad).isNotNull();
        assertThat(bad.reachable()).isTrue();
    }

    @Test
    @DisplayName("LlmProvider.of ayara göre doğru sağlayıcıyı kurar")
    void factoryPicksProviderByConfiguration() {
        assertThat(LlmProvider.of(LlmProperties.DEFAULTS)).isInstanceOf(OllamaProvider.class);

        LlmProperties openaiWithoutKey = new LlmProperties("openai", "https://api.openai.com", "m",
                0.0, Duration.ofSeconds(5), 2, "INTENTACL_OLMAYAN_ANAHTAR_DEGISKENI", 0.0);
        assertThatThrownBy(() -> LlmProvider.of(openaiWithoutKey))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("INTENTACL_OLMAYAN_ANAHTAR_DEGISKENI")
                .hasMessageContaining("ollama");

        assertThatThrownBy(() -> LlmProvider.of(null)).isInstanceOf(NullPointerException.class);
    }
}
