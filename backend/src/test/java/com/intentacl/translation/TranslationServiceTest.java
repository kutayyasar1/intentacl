package com.intentacl.translation;

import com.intentacl.context.Inventory;
import com.intentacl.llm.LlmProperties;
import com.intentacl.llm.LlmProvider;
import com.intentacl.llm.LlmRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Çeviri hizmetinin akışı: başarı, yeniden deneme (SRS FR-10), belirsizlik (SRS FR-11),
 * envanterde olmayan ad (SDD Çizelge 4.2), sağlayıcı hatası ve deneme kaydı (SRS FR-13).
 *
 * <p>Sağlayıcı yerine {@link LlmProvider.Scripted} kullanılır; testler ağa çıkmaz.
 */
class TranslationServiceTest {

    private static final String INTENT = "guests should not reach the database";

    private final Inventory inventory = TestFixtures.inventory();

    /** Şema doğrulamasından geçmeyen ama geçerli JSON olan çıktı: öncelik 1 ayrılmıştır. */
    private static final String INVALID_IR = """
            {"durum":"tamam","kurallar":[{"oncelik":1,"eylem":"ret","kaynak":"guest_net",\
            "hedef":"db_server","protokol":"any","hedef_port":"any","gerekce":"deneme"}]}""";

    private static final String AMBIGUOUS_IR =
            "{\"durum\":\"belirsiz\",\"soru\":\"Hangi ağdan erişimi kastettiniz?\"}";

    private static TranslationService service(LlmProvider provider) {
        return new TranslationService(provider, LlmProperties.DEFAULTS);
    }

    // ------------------------------------------------------------------ başarı

    @Test
    @DisplayName("İlk denemede geçerli çıktı: TRANSLATED, tek deneme, durum OK")
    void translatesOnFirstAttempt() {
        LlmProvider.Scripted provider = LlmProvider.scripted(TestFixtures.validIr());

        TranslationResult result = service(provider).translate(INTENT, inventory);

        assertThat(result.outcome()).isEqualTo(TranslationResult.Outcome.TRANSLATED);
        assertThat(result.isTranslated()).isTrue();
        assertThat(result.rules()).hasSize(1);
        assertThat(result.rules().get(0).sourceName()).isEqualTo("guest_net");
        assertThat(result.rules().get(0).destinationName()).isEqualTo("db_server");
        assertThat(result.attempts()).hasSize(1);
        assertThat(result.lastAttempt().status()).isEqualTo(TranslationAttempt.Status.OK);
        assertThat(result.clarificationQuestion()).isEmpty();
        assertThat(provider.callCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Markdown çitiyle sarılı çıktı yeniden deneme harcamadan kabul edilir")
    void fencedOutputIsAcceptedWithoutRetry() {
        LlmProvider.Scripted provider =
                LlmProvider.scripted("```json\n" + TestFixtures.validIr() + "\n```");

        TranslationResult result = service(provider).translate(INTENT, inventory);

        assertThat(result.isTranslated()).isTrue();
        assertThat(result.attempts()).hasSize(1);
    }

    // ------------------------------------------------------------------ yeniden deneme (FR-10)

    @Test
    @DisplayName("JSON bulunamazsa yeniden denenir ve modele biçim uyarısı gönderilir")
    void parseErrorTriggersRetryWithFormatFeedback() {
        LlmProvider.Scripted provider =
                LlmProvider.scripted("Tabii, size yardımcı olayım.", TestFixtures.validIr());

        TranslationResult result = service(provider).translate(INTENT, inventory);

        assertThat(result.isTranslated()).isTrue();
        assertThat(result.attempts()).hasSize(2);
        assertThat(result.attempts().get(0).status()).isEqualTo(TranslationAttempt.Status.PARSE_ERROR);
        assertThat(result.attempts().get(0).isRetryable()).isTrue();
        assertThat(provider.received().get(1).user())
                .as("ikinci istemde biçim uyarısı bulunmalı")
                .contains(TranslationService.PARSE_FEEDBACK);
    }

    @Test
    @DisplayName("Bozuk JSON da yeniden denemeye yol açar")
    void malformedJsonTriggersRetry() {
        LlmProvider.Scripted provider =
                LlmProvider.scripted("{\"durum\": tamam,}", TestFixtures.validIr());

        TranslationResult result = service(provider).translate(INTENT, inventory);

        assertThat(result.isTranslated()).isTrue();
        assertThat(result.attempts().get(0).status()).isEqualTo(TranslationAttempt.Status.PARSE_ERROR);
        assertThat(result.attempts().get(0).errors()).isNotEmpty();
    }

    @Test
    @DisplayName("Şema hatasında doğrulayıcının hata özeti isteme eklenir (FR-10)")
    void validationErrorFeedbackReachesTheModel() {
        LlmProvider.Scripted provider = LlmProvider.scripted(INVALID_IR, TestFixtures.validIr());

        TranslationResult result = service(provider).translate(INTENT, inventory);

        assertThat(result.isTranslated()).isTrue();
        assertThat(result.attempts()).hasSize(2);
        TranslationAttempt first = result.attempts().get(0);
        assertThat(first.status()).isEqualTo(TranslationAttempt.Status.VALIDATION_ERROR);
        assertThat(first.errors()).isNotEmpty();

        String secondPrompt = provider.received().get(1).user();
        assertThat(secondPrompt).contains("şema doğrulamasından geçmedi").contains("Öncelik");
    }

    @Test
    @DisplayName("Üç deneme de başarısızsa FAILED olur; dördüncü çağrı yapılmaz (FR-10)")
    void retriesAreCappedAtTwo() {
        LlmProvider.Scripted provider =
                LlmProvider.scripted(INVALID_IR, INVALID_IR, INVALID_IR, TestFixtures.validIr());

        TranslationResult result = service(provider).translate(INTENT, inventory);

        assertThat(result.outcome()).isEqualTo(TranslationResult.Outcome.FAILED);
        assertThat(result.attempts()).hasSize(3);
        assertThat(provider.callCount()).as("ilk deneme ve en fazla iki yeniden deneme").isEqualTo(3);
        assertThat(provider.pendingReplies()).isEqualTo(1);
        assertThat(result.rules()).isEmpty();
        assertThat(result.failureSummary()).contains("3 denemede").contains("VALIDATION_ERROR");
    }

    @Test
    @DisplayName("max-retries 0 ise tek deneme yapılır")
    void zeroRetriesMeansSingleAttempt() {
        LlmProperties noRetry = new LlmProperties("ollama", "http://localhost:11434", "m", 0.0,
                java.time.Duration.ofSeconds(5), 0, "ANAHTAR", 0.0);
        LlmProvider.Scripted provider = LlmProvider.scripted(INVALID_IR, TestFixtures.validIr());

        TranslationResult result =
                new TranslationService(provider, noRetry).translate(INTENT, inventory);

        assertThat(result.outcome()).isEqualTo(TranslationResult.Outcome.FAILED);
        assertThat(result.attempts()).hasSize(1);
        assertThat(provider.callCount()).isEqualTo(1);
    }

    // ------------------------------------------------------------------ belirsizlik (FR-11)

    @Test
    @DisplayName("Model belirsiz derse soru döner, yeniden denenmez (FR-11)")
    void ambiguousOutputIsNotRetried() {
        LlmProvider.Scripted provider = LlmProvider.scripted(AMBIGUOUS_IR, TestFixtures.validIr());

        TranslationResult result = service(provider).translate(INTENT, inventory);

        assertThat(result.outcome()).isEqualTo(TranslationResult.Outcome.AMBIGUOUS);
        assertThat(result.clarificationQuestion()).contains("Hangi ağdan erişimi kastettiniz?");
        assertThat(result.question()).isEqualTo("Hangi ağdan erişimi kastettiniz?");
        assertThat(result.rules()).isEmpty();
        assertThat(result.attempts()).hasSize(1);
        assertThat(result.lastAttempt().status()).isEqualTo(TranslationAttempt.Status.AMBIGUOUS);
        assertThat(result.lastAttempt().isRetryable()).isFalse();
        assertThat(provider.callCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Envanterde olmayan ad belirsizliğe çevrilir, yeniden denenmez (SDD Çizelge 4.2)")
    void unknownNameBecomesAmbiguous() {
        LlmProvider.Scripted provider =
                LlmProvider.scripted(TestFixtures.unknownNameIr(), TestFixtures.validIr());

        TranslationResult result = service(provider).translate(INTENT, inventory);

        assertThat(result.outcome()).isEqualTo(TranslationResult.Outcome.AMBIGUOUS);
        assertThat(result.question()).contains("olmayan_ag").contains("Hangi host");
        assertThat(result.attempts()).hasSize(1);
        assertThat(result.lastAttempt().status()).isEqualTo(TranslationAttempt.Status.AMBIGUOUS);
        assertThat(result.lastAttempt().errors()).isNotEmpty();
        assertThat(provider.callCount()).isEqualTo(1);
    }

    // ------------------------------------------------------------------ sağlayıcı hatası

    @Test
    @DisplayName("Sağlayıcıya ulaşılamazsa tek denemede durulur, yeniden denenmez")
    void providerErrorStopsImmediately() {
        LlmProvider.Scripted provider = LlmProvider.scripted(
                LlmProvider.Scripted.FAIL_UNREACHABLE, TestFixtures.validIr());

        TranslationResult result = service(provider).translate(INTENT, inventory);

        assertThat(result.outcome()).isEqualTo(TranslationResult.Outcome.FAILED);
        assertThat(result.attempts()).hasSize(1);
        TranslationAttempt attempt = result.lastAttempt();
        assertThat(attempt.status()).isEqualTo(TranslationAttempt.Status.PROVIDER_ERROR);
        assertThat(attempt.isRetryable()).isFalse();
        assertThat(attempt.rawOutput()).isEmpty();
        assertThat(attempt.errors()).isNotEmpty();
        assertThat(provider.callCount()).isEqualTo(1);
        assertThat(result.failureSummary()).contains("PROVIDER_ERROR");
    }

    // ------------------------------------------------------------------ kayıt (FR-13)

    @Test
    @DisplayName("Her deneme sağlayıcı, model, istem sürümü, ham çıktı ve ölçümleri kaydeder (FR-13)")
    void attemptsRecordRequiredFields() {
        LlmProperties paid = new LlmProperties("ollama", "http://localhost:11434", "model-x", 0.0,
                java.time.Duration.ofSeconds(5), 2, "ANAHTAR", 1.0);
        LlmProvider.Scripted provider =
                LlmProvider.scripted(TestFixtures.validIr()).withModel("model-x");

        TranslationResult result = new TranslationService(provider, paid).translate(INTENT, inventory);

        TranslationAttempt attempt = result.lastAttempt();
        assertThat(attempt.number()).isEqualTo(1);
        assertThat(attempt.provider()).isEqualTo("sahte");
        assertThat(attempt.model()).isEqualTo("model-x");
        assertThat(attempt.promptVersion()).isEqualTo(PromptTemplate.VERSION);
        assertThat(attempt.rawOutput()).contains("guest_net");
        assertThat(attempt.totalTokens()).isPositive();
        assertThat(attempt.estimatedCost()).as("1 USD / 1000 token").isPositive();
        assertThat(attempt.at()).isNotNull();

        assertThat(result.totalTokens()).isEqualTo(attempt.totalTokens());
        assertThat(result.totalCost()).isEqualTo(attempt.estimatedCost());
        assertThat(result.totalDurationMillis()).isGreaterThanOrEqualTo(0);
    }

    // ------------------------------------------------------------------ silme niyeti (FR-14)

    @Test
    @DisplayName("Aktif kurallar isteme konur: silme niyetinde kaldırılacak kural bulunabilsin (FR-14)")
    void activeRulesReachThePrompt() {
        LlmProvider.Scripted provider = LlmProvider.scripted(TestFixtures.validIr());

        service(provider).translate("please lift the block on the web server",
                inventory, TestFixtures.activeRules());

        LlmRequest sent = provider.received().get(0);
        assertThat(sent.user()).contains("staff_net").contains("http").contains("1100");
    }

    // ------------------------------------------------------------------ girdi denetimi

    @Test
    @DisplayName("Boş niyet ve eksik bağımlılıklar reddedilir")
    void invalidInputsAreRejected() {
        TranslationService service = service(LlmProvider.scripted(TestFixtures.validIr()));

        assertThatThrownBy(() -> service.translate("   ", inventory))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("boş");
        assertThatThrownBy(() -> service.translate(null, inventory))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> service.translate(INTENT, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new TranslationService(null, LlmProperties.DEFAULTS))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new TranslationService(LlmProvider.scripted(), null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("provider() kurulan sağlayıcıyı döndürür")
    void providerIsExposed() {
        LlmProvider.Scripted provider = LlmProvider.scripted(TestFixtures.validIr());
        assertThat(service(provider).provider()).isSameAs(provider);
    }
}
