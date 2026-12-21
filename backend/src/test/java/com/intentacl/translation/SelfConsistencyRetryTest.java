package com.intentacl.translation;

import static org.assertj.core.api.Assertions.assertThat;

import com.intentacl.llm.LlmProperties;
import com.intentacl.llm.LlmProvider;
import com.intentacl.validation.SelfConsistency;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Kuralları birbirini gölgeleyen çeviri nedeniyle yeniden istenir (SelfConsistency, istem v5). */
class SelfConsistencyRetryTest {

    private static final String INTENT = "guests may only reach the website over ssh";

    static String pair(int allowPriority, int denyPriority) {
        return "{\"durum\":\"tamam\",\"kurallar\":[{\"oncelik\":" + allowPriority + ",\"eylem\":\"izin\","
                + "\"kaynak\":\"guest_net\",\"hedef\":\"web_server\",\"protokol\":\"tcp\",\"hedef_port\":\"ssh\","
                + "\"gerekce\":\"ssh\"},{\"oncelik\":" + denyPriority + ",\"eylem\":\"ret\",\"kaynak\":\"guest_net\","
                + "\"hedef\":\"web_server\",\"protokol\":\"any\",\"hedef_port\":\"any\",\"gerekce\":\"geri kalan\"}]}";
    }

    @Test
    @DisplayName("Ters öncelik: ilk yanıt nedeniyle geri gönderilir, düzeltilmiş yanıt kabul edilir")
    void invertedPrioritiesAreSentBackWithTheReason() {
        LlmProvider.Scripted provider = LlmProvider.scripted(pair(1000, 1100), pair(1100, 1000));
        TranslationResult result = new TranslationService(provider, LlmProperties.DEFAULTS)
                .translate(INTENT, TestFixtures.inventory());

        assertThat(result.isTranslated()).isTrue();
        assertThat(result.attempts()).hasSize(2);
        assertThat(result.attempts().get(0).status()).isEqualTo(TranslationAttempt.Status.VALIDATION_ERROR);
        assertThat(result.attempts().get(0).errors()).singleElement().asString()
                .contains("2. kural (ret, öncelik 1100) 1. kuralı (izin, öncelik 1000)").contains("hiçbir zaman");
        assertThat(result.attempts().get(0).promptVersion()).isEqualTo("v10");
        assertThat(provider.received().get(1).user()).contains("birbiriyle çelişiyor").contains("1. kuralın \"oncelik\" değerini 1200 yap.")
                .contains("hiçbir kuralı çıkarma");
        assertThat(result.rules().get(0).rule().priority()).isEqualTo(1100);
        assertThat(result.lastAttempt().errors()).isEmpty();
    }

    @Test
    @DisplayName("Hak kalmadıysa kurallar döner; çatışma denetleyicisi engeller, uyarı denemede kalır")
    void withoutRetriesLeftTheRulesAreReturnedAndTheProblemIsRecorded() {
        LlmProvider.Scripted provider = LlmProvider.scripted(pair(1000, 1000));
        TranslationResult result = new TranslationService(provider, LlmProperties.DEFAULTS.withTuning(LlmProperties.DEFAULTS.model(), 0.0, 0, LlmProperties.DEFAULTS.timeout()))
                .translate(INTENT, TestFixtures.inventory());

        assertThat(result.isTranslated()).isTrue();
        assertThat(result.lastAttempt().status()).isEqualTo(TranslationAttempt.Status.OK);
        assertThat(result.lastAttempt().errors()).singleElement().asString()
                .contains("aynı öncelikte ve eylemleri farklı");
        assertThat(provider.callCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Bilinçli istisna (dar izin üstte) ve silme kuralları sorun sayılmaz")
    void anIntendedExceptionIsFine() {
        LlmProvider.Scripted provider = LlmProvider.scripted(pair(1100, 1000));
        TranslationResult result = new TranslationService(provider, LlmProperties.DEFAULTS)
                .translate(INTENT, TestFixtures.inventory());
        assertThat(result.attempts()).hasSize(1);
        assertThat(SelfConsistency.problems(result.rules())).isEmpty();
        assertThat(SelfConsistency.problems(java.util.List.of())).isEmpty();
    }

    static com.intentacl.validation.CandidateRule add(int priority, String action, String dst, String proto, String port) {
        return new com.intentacl.validation.CandidateRule(com.intentacl.rule.AclRule.of("r", priority, action,
                "10.0.3.0/24", dst, proto, port), "guest_net", "x", port, "g");
    }

    @Test
    @DisplayName("Aynı öncelikte çelişki: dar kural öne alınır; kısmi kesişimde somut düzeltme verilmez")
    void sameAgainstPartialOverlap() {
        var covered = SelfConsistency.find(java.util.List.of(add(1000, "ret", "10.0.1.10/32", "any", "any"),
                add(1000, "izin", "10.0.1.10/32", "tcp", "22")), java.util.List.of());
        assertThat(covered).singleElement().extracting(SelfConsistency.Problem::fix)
                .isEqualTo("2. kuralın \"oncelik\" değerini 1100 yap.");
        var partial = SelfConsistency.find(java.util.List.of(add(1000, "izin", "10.0.1.10/32", "tcp", "any"),
                add(1000, "ret", "10.0.1.0/24", "tcp", "22")), java.util.List.of());
        assertThat(partial).singleElement().extracting(SelfConsistency.Problem::fix).isEqualTo("");
        assertThat(SelfConsistency.feedbackForLlm(partial)).contains("farklı öncelikler")
                .doesNotContain("Yapman gereken");
        var delete = new com.intentacl.validation.CandidateRule(com.intentacl.rule.AclRule.of("r", 1000, "izin",
                "10.0.3.0/24", "10.0.1.10/32", "tcp", "22"), "guest_net", "x", "22", "g",
                com.intentacl.validation.RuleOperation.DELETE, 0);
        assertThat(SelfConsistency.find(java.util.List.of(add(1000, "ret", "10.0.1.10/32", "any", "any"), delete),
                java.util.List.of())).isEmpty();
    }

    static final String ALLOW_ONLY = "{\"durum\":\"tamam\",\"kurallar\":[{\"oncelik\":1000,\"eylem\":\"izin\","
            + "\"kaynak\":\"guest_net\",\"hedef\":\"web_server\",\"protokol\":\"tcp\",\"hedef_port\":\"ssh\","
            + "\"gerekce\":\"ssh\"}]}";

    @Test
    @DisplayName("Tek başına izin kuralı etkisizse nedeni ve yapılacak şeyle geri gönderilir (v7, somut düzeltme v8)")
    void anAllowThatChangesNothingIsSentBack() {
        LlmProvider.Scripted provider = LlmProvider.scripted(ALLOW_ONLY, pair(1100, 1000));
        TranslationResult result = new TranslationService(provider, LlmProperties.DEFAULTS)
                .translate(INTENT, TestFixtures.inventory());

        assertThat(result.attempts()).hasSize(2);
        assertThat(result.attempts().get(0).errors()).singleElement().asString()
                .contains("1. kural (izin, öncelik 1000) hiçbir trafiği değiştirmiyor");
        String retry = provider.received().get(1).user();
        assertThat(retry).contains("etkisiz kural").contains("SINIRLIYORSA").contains("belirsiz")
                .contains("1. kuralı aynen bırak, kurallar listesine şu ret kuralını EKLE: {\"oncelik\":990,"
                        + "\"eylem\":\"ret\",\"kaynak\":\"guest_net\",\"hedef\":\"web_server\",\"protokol\":\"any\","
                        + "\"hedef_port\":\"any\"")
                .doesNotContain("birbiriyle çelişiyor");
        assertThat(result.rules()).hasSize(2);
    }

    @Test
    @DisplayName("En küçük öncelikteki etkisiz izin için ret kuralı altına sığmaz; izin de yukarı alınır")
    void anAllowAtTheBottomIsRaisedToo() {
        com.intentacl.validation.CandidateRule bottom = new com.intentacl.validation.CandidateRule(
                com.intentacl.rule.AclRule.of("c1", 2, "izin", "10.0.3.0/24", "10.0.1.10/32", "tcp", "22"),
                "guest_net", "web_server", "ssh", "ssh", com.intentacl.validation.RuleOperation.ADD, null);
        java.util.List<SelfConsistency.Problem> problems = SelfConsistency.find(java.util.List.of(bottom),
                java.util.List.of());
        assertThat(problems).singleElement().extracting(SelfConsistency.Problem::fix).asString()
                .contains("şu ret kuralını EKLE ve 1. kuralın \"oncelik\" değerini 12 yap: {\"oncelik\":2,");
    }

    @Test
    @DisplayName("Ağdaki bir ret kuralını delen izin kuralı etkilidir; geri gönderilmez")
    void anAllowThatPiercesAnActiveDenyIsFine() {
        java.util.Map<String, Object> activeDeny = new java.util.LinkedHashMap<>();
        activeDeny.put("oncelik", 1000);
        activeDeny.put("eylem", "ret");
        activeDeny.put("kaynak", "guest_net");
        activeDeny.put("hedef", "web_server");
        activeDeny.put("protokol", "any");
        activeDeny.put("hedef_port", "any");
        String allowAbove = ALLOW_ONLY.replace("1000", "1100");
        LlmProvider.Scripted provider = LlmProvider.scripted(allowAbove);
        TranslationResult result = new TranslationService(provider, LlmProperties.DEFAULTS)
                .translate(INTENT, TestFixtures.inventory(), java.util.List.of(activeDeny));
        assertThat(result.attempts()).hasSize(1);
        assertThat(result.lastAttempt().errors()).isEmpty();
    }

    @Test
    @DisplayName("Hem sıra hem etkisizlik sorunu varsa ikisi de ayrı bölümlerle anlatılır")
    void bothKindsAreExplained() {
        var problems = SelfConsistency.find(java.util.List.of(add(1000, "izin", "10.0.1.10/32", "tcp", "22"),
                add(1100, "ret", "10.0.1.10/32", "any", "any"), add(1000, "izin", "10.0.2.10/32", "tcp", "22")),
                java.util.List.of());
        assertThat(problems).extracting(SelfConsistency.Problem::kind)
                .containsExactly(SelfConsistency.Kind.ORDER, SelfConsistency.Kind.NO_EFFECT);
        assertThat(SelfConsistency.feedbackForLlm(problems)).contains("birbiriyle çelişiyor").contains("etkisiz kural")
                .contains("\n\n");
    }
}
