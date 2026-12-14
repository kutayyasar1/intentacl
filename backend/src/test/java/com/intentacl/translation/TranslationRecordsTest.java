package com.intentacl.translation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Deneme ve sonuç kayıtlarının denetimleri ile JSON biçimi (SRS FR-13).
 */
class TranslationRecordsTest {

    private static final Instant AT = Instant.parse("2026-12-14T10:00:00Z");

    private static TranslationAttempt attempt(int number, TranslationAttempt.Status status,
                                              long millis, int promptTokens, int completionTokens) {
        return new TranslationAttempt(number, "ollama", "qwen2.5:7b-instruct", "v1",
                "{\"durum\":\"tamam\"}", millis, promptTokens, completionTokens, 0.0, status,
                List.of(), AT);
    }

    @Test
    @DisplayName("Deneme numarası 1'den küçük olamaz, zorunlu alanlar null olamaz")
    void attemptValidatesInput() {
        assertThatThrownBy(() -> attempt(0, TranslationAttempt.Status.OK, 1, 1, 1))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("deneme numarası");
        assertThatThrownBy(() -> new TranslationAttempt(1, null, "m", "v1", "", 1, 0, 0, 0.0,
                TranslationAttempt.Status.OK, List.of(), AT))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new TranslationAttempt(1, "p", "m", "v1", "", 1, 0, 0, 0.0,
                null, List.of(), AT))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("Yalnızca ayrıştırma ve doğrulama hataları yeniden denenebilir")
    void onlyParseAndValidationErrorsAreRetryable() {
        assertThat(attempt(1, TranslationAttempt.Status.PARSE_ERROR, 1, 1, 1).isRetryable()).isTrue();
        assertThat(attempt(1, TranslationAttempt.Status.VALIDATION_ERROR, 1, 1, 1).isRetryable()).isTrue();
        assertThat(attempt(1, TranslationAttempt.Status.OK, 1, 1, 1).isRetryable()).isFalse();
        assertThat(attempt(1, TranslationAttempt.Status.AMBIGUOUS, 1, 1, 1).isRetryable()).isFalse();
        assertThat(attempt(1, TranslationAttempt.Status.PROVIDER_ERROR, 1, 1, 1).isRetryable()).isFalse();
    }

    @Test
    @DisplayName("Deneme JSON'u FR-13'ün istediği bütün alanları taşır")
    void attemptJsonCarriesEveryRequiredField() {
        TranslationAttempt withErrors = new TranslationAttempt(2, "openai", "gpt-4o-mini", "v1",
                "ham cikti", 450, 300, 120, 0.42, TranslationAttempt.Status.VALIDATION_ERROR,
                List.of("hata bir", "hata iki"), AT);

        Map<String, Object> json = withErrors.toJson();
        assertThat(json).containsEntry("deneme", 2)
                .containsEntry("saglayici", "openai")
                .containsEntry("model", "gpt-4o-mini")
                .containsEntry("istem_surumu", "v1")
                .containsEntry("durum", "VALIDATION_ERROR")
                .containsEntry("sure_ms", 450L)
                .containsEntry("istem_token", 300)
                .containsEntry("yanit_token", 120)
                .containsEntry("tahmini_maliyet", 0.42)
                .containsEntry("ham_cikti", "ham cikti")
                .containsEntry("zaman", "2026-12-14T10:00:00Z");
        assertThat(withErrors.totalTokens()).isEqualTo(420);
        assertThat(withErrors.describe()).contains("deneme 2").contains("openai/gpt-4o-mini")
                .contains("hata bir; hata iki");
        assertThat(attempt(1, TranslationAttempt.Status.OK, 5, 1, 1).describe())
                .as("hata yoksa iletinin sonunda hata listesi bulunmaz")
                .contains("deneme 1").endsWith("(5 ms, 2 token)");
    }

    @Test
    @DisplayName("Sonuçta en az bir deneme bulunmalıdır (FR-13)")
    void resultRequiresAtLeastOneAttempt() {
        assertThatThrownBy(() -> new TranslationResult(TranslationResult.Outcome.FAILED,
                List.of(), null, List.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("en az bir deneme");
        assertThatThrownBy(() -> new TranslationResult(null, List.of(), null,
                List.of(attempt(1, TranslationAttempt.Status.OK, 1, 1, 1))))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("Toplamlar bütün denemeler üzerinden hesaplanır")
    void totalsAggregateAcrossAttempts() {
        TranslationResult result = new TranslationResult(TranslationResult.Outcome.FAILED,
                List.of(), null, List.of(
                new TranslationAttempt(1, "ollama", "m", "v1", "a", 100, 10, 5, 0.1,
                        TranslationAttempt.Status.VALIDATION_ERROR, List.of("ilk hata"), AT),
                new TranslationAttempt(2, "ollama", "m", "v1", "b", 250, 20, 7, 0.2,
                        TranslationAttempt.Status.VALIDATION_ERROR, List.of("ikinci hata"), AT)));

        assertThat(result.totalDurationMillis()).isEqualTo(350);
        assertThat(result.totalTokens()).isEqualTo(42);
        assertThat(result.totalCost()).isEqualTo(0.30000000000000004);
        assertThat(result.lastAttempt().number()).isEqualTo(2);
        assertThat(result.isTranslated()).isFalse();
        assertThat(result.failureSummary()).contains("2 denemede").contains("ikinci hata");

        Map<String, Object> json = result.toJson();
        assertThat(json).containsEntry("sonuc", "FAILED")
                .containsEntry("kural_sayisi", 0)
                .containsEntry("deneme_sayisi", 2)
                .containsEntry("toplam_sure_ms", 350L);
        assertThat(json.get("denemeler")).asInstanceOf(
                org.assertj.core.api.InstanceOfAssertFactories.LIST).hasSize(2);
    }

    @Test
    @DisplayName("Hatasız son denemede özet 'ayrıntı yok' der")
    void failureSummaryWithoutErrors() {
        TranslationResult result = new TranslationResult(TranslationResult.Outcome.FAILED,
                List.of(), null, List.of(attempt(1, TranslationAttempt.Status.PARSE_ERROR, 1, 1, 1)));
        assertThat(result.failureSummary()).contains("ayrıntı yok");
    }
}
