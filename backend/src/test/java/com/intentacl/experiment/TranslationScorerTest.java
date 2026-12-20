package com.intentacl.experiment;

import com.intentacl.context.Inventory;
import com.intentacl.llm.LlmProperties;
import com.intentacl.llm.LlmProvider;
import com.intentacl.translation.TranslationResult;
import com.intentacl.translation.TranslationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Puanlayıcının kendisini sınar. Deney sonucundaki sayı buna dayandığı için ölçüm aracının
 * doğruluğu ayrıca güvence altına alınmalıdır: mutlak öncelik değerleri yok sayılmalı, göreli sıra
 * sayılmalı, hizmet adı ile port numarası aynı kabul edilmelidir.
 */
class TranslationScorerTest {

    private final Inventory inventory = TranslationCaseFiles.inventory();

    // ------------------------------------------------------------------ yardımcılar

    private static Map<String, Object> rule(int priority, String action, String source,
                                            String destination, String protocol, String port) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("oncelik", priority);
        m.put("eylem", action);
        m.put("kaynak", source);
        m.put("hedef", destination);
        m.put("protokol", protocol);
        m.put("hedef_port", port);
        m.put("gerekce", "veri kümesi gerekçesi");
        return m;
    }

    private static TranslationCase addCase(String id, String pattern, List<Map<String, Object>> rules) {
        return new TranslationCase(id, pattern, "ekleme", List.of("birinci cümle", "ikinci cümle"),
                Map.of("durum", "tamam", "kurallar", rules), List.of());
    }

    private static TranslationCase ambiguousCase() {
        return new TranslationCase("B1-900", "belirsiz_niyet", "ekleme",
                List.of("birinci cümle", "ikinci cümle"),
                Map.of("durum", "belirsiz", "soru", "(karşılaştırılmaz)"), List.of());
    }

    /**
     * Modelin vereceği çıktıyı kurgulayıp çeviri hizmetini çalıştırır. Model her denemede aynı yanıtı
     * verir: kuralları birbirini gölgeleyen çıktı yeniden istense de (istem v5) sonunda bu yanıt puanlanır.
     */
    private TranslationResult run(String modelOutput) {
        return new TranslationService(LlmProvider.scripted(modelOutput, modelOutput, modelOutput),
                LlmProperties.DEFAULTS).translate("niyet", inventory);
    }

    private TranslationScorer.CaseScore score(TranslationCase testCase, String modelOutput) {
        return TranslationScorer.score(testCase, 0, run(modelOutput), inventory);
    }

    private static final String SINGLE_EXPECTED_OUTPUT = """
            {"durum":"tamam","kurallar":[{"oncelik":1000,"eylem":"ret","kaynak":"guest_net",\
            "hedef":"db_server","protokol":"any","hedef_port":"any","gerekce":"modelin gerekçesi"}]}""";

    private TranslationCase singleRuleCase() {
        return addCase("T1-900", "tam_engelleme",
                List.of(rule(1000, "ret", "guest_net", "db_server", "any", "any")));
    }

    private TranslationCase onlyViaServiceCase() {
        return addCase("T2-900", "tek_hizmete_izin", List.of(
                rule(1100, "izin", "guest_net", "web_server", "tcp", "ssh"),
                rule(1000, "ret", "guest_net", "web_server", "any", "any")));
    }

    // ------------------------------------------------------------------ doğru sayılanlar

    @Test
    @DisplayName("Birebir aynı çıktı doğru sayılır; gerekçe metni karşılaştırılmaz")
    void exactMatchIsCorrect() {
        TranslationScorer.CaseScore score = score(singleRuleCase(), SINGLE_EXPECTED_OUTPUT);

        assertThat(score.outcome()).isEqualTo(TranslationScorer.Outcome.DOGRU);
        assertThat(score.isCorrect()).isTrue();
        assertThat(score.detail()).isEmpty();
        assertThat(score.intentId()).isEqualTo("T1-900#1");
        assertThat(score.caseId()).isEqualTo("T1-900");
        assertThat(score.attempts()).isEqualTo(1);
    }

    @Test
    @DisplayName("Mutlak öncelik değeri farklı olsa da göreli sıra aynıysa doğru sayılır")
    void absolutePriorityValuesAreIgnored() {
        String output = """
                {"durum":"tamam","kurallar":[\
                {"oncelik":9000,"eylem":"izin","kaynak":"guest_net","hedef":"web_server",\
                "protokol":"tcp","hedef_port":"ssh","gerekce":"g"},\
                {"oncelik":8000,"eylem":"ret","kaynak":"guest_net","hedef":"web_server",\
                "protokol":"any","hedef_port":"any","gerekce":"g"}]}""";

        assertThat(score(onlyViaServiceCase(), output).outcome())
                .isEqualTo(TranslationScorer.Outcome.DOGRU);
    }

    @Test
    @DisplayName("Hizmet adı yerine port numarası yazılması doğru sayılır")
    void serviceNameAndPortNumberAreEquivalent() {
        String output = """
                {"durum":"tamam","kurallar":[\
                {"oncelik":1100,"eylem":"izin","kaynak":"guest_net","hedef":"web_server",\
                "protokol":"tcp","hedef_port":"22","gerekce":"g"},\
                {"oncelik":1000,"eylem":"ret","kaynak":"guest_net","hedef":"web_server",\
                "protokol":"any","hedef_port":"any","gerekce":"g"}]}""";

        assertThat(score(onlyViaServiceCase(), output).outcome())
                .isEqualTo(TranslationScorer.Outcome.DOGRU);
    }

    @Test
    @DisplayName("Ad yerine adres yazılması doğru sayılır")
    void nameAndAddressAreEquivalent() {
        String output = """
                {"durum":"tamam","kurallar":[{"oncelik":1000,"eylem":"ret","kaynak":"10.0.3.0/24",\
                "hedef":"db_server","protokol":"any","hedef_port":"any","gerekce":"g"}]}""";

        assertThat(score(singleRuleCase(), output).outcome())
                .isEqualTo(TranslationScorer.Outcome.DOGRU);
    }

    @Test
    @DisplayName("Kuralların yazılma sırası değişse de aynı önceliklerde doğru sayılır")
    void ruleOrderWithinOutputDoesNotMatter() {
        String output = """
                {"durum":"tamam","kurallar":[\
                {"oncelik":1000,"eylem":"ret","kaynak":"guest_net","hedef":"web_server",\
                "protokol":"any","hedef_port":"any","gerekce":"g"},\
                {"oncelik":1100,"eylem":"izin","kaynak":"guest_net","hedef":"web_server",\
                "protokol":"tcp","hedef_port":"ssh","gerekce":"g"}]}""";

        assertThat(score(onlyViaServiceCase(), output).outcome())
                .isEqualTo(TranslationScorer.Outcome.DOGRU);
    }

    @Test
    @DisplayName("Kesişmeyen kurallarda öncelik sırası karşılaştırılmaz: A→B ile B→A")
    void orderIsIgnoredForDisjointRules() {
        // İki yönlü engelleme: iki kural hiçbir paketle birlikte eşleşmez, sıra ağdaki davranışı
        // değiştirmez. Veri kümesi ikisini aynı önceliğe koyar, istem ise "her ek kural için 100
        // artır" der; ikisi de doğrudur ve puanlayıcı ikisini de kabul etmelidir.
        TranslationCase twoWay = addCase("T4-900", "iki_yonlu_engelleme", List.of(
                rule(1000, "ret", "lab_net", "staff_net", "any", "any"),
                rule(1000, "ret", "staff_net", "lab_net", "any", "any")));

        String stepped = """
                {"durum":"tamam","kurallar":[\
                {"oncelik":1000,"eylem":"ret","kaynak":"lab_net","hedef":"staff_net",\
                "protokol":"any","hedef_port":"any","gerekce":"g"},\
                {"oncelik":1100,"eylem":"ret","kaynak":"staff_net","hedef":"lab_net",\
                "protokol":"any","hedef_port":"any","gerekce":"g"}]}""";
        assertThat(score(twoWay, stepped).outcome()).isEqualTo(TranslationScorer.Outcome.DOGRU);

        String reversed = """
                {"durum":"tamam","kurallar":[\
                {"oncelik":1100,"eylem":"ret","kaynak":"lab_net","hedef":"staff_net",\
                "protokol":"any","hedef_port":"any","gerekce":"g"},\
                {"oncelik":1000,"eylem":"ret","kaynak":"staff_net","hedef":"lab_net",\
                "protokol":"any","hedef_port":"any","gerekce":"g"}]}""";
        assertThat(score(twoWay, reversed).outcome()).isEqualTo(TranslationScorer.Outcome.DOGRU);
    }

    @Test
    @DisplayName("Eksik ya da fazla kural, kesişimden bağımsız olarak yanlıştır")
    void ruleSetItselfIsAlwaysCompared() {
        TranslationCase twoWay = addCase("T4-901", "iki_yonlu_engelleme", List.of(
                rule(1000, "ret", "lab_net", "staff_net", "any", "any"),
                rule(1000, "ret", "staff_net", "lab_net", "any", "any")));

        String oneDirection = """
                {"durum":"tamam","kurallar":[{"oncelik":1000,"eylem":"ret","kaynak":"lab_net",\
                "hedef":"staff_net","protokol":"any","hedef_port":"any","gerekce":"g"}]}""";

        TranslationScorer.CaseScore score = score(twoWay, oneDirection);
        assertThat(score.outcome()).isEqualTo(TranslationScorer.Outcome.YANLIS_KURAL);
        assertThat(score.detail()).contains("kurallar farklı");
    }

    // ------------------------------------------------------------------ yanlış sayılanlar

    @Test
    @DisplayName("Öncelik sırası ters çevrilirse yanlış sayılır: izin kuralı altta kalır")
    void reversedPriorityOrderIsWrong() {
        String output = """
                {"durum":"tamam","kurallar":[\
                {"oncelik":1000,"eylem":"izin","kaynak":"guest_net","hedef":"web_server",\
                "protokol":"tcp","hedef_port":"ssh","gerekce":"g"},\
                {"oncelik":1100,"eylem":"ret","kaynak":"guest_net","hedef":"web_server",\
                "protokol":"any","hedef_port":"any","gerekce":"g"}]}""";

        TranslationScorer.CaseScore score = score(onlyViaServiceCase(), output);
        assertThat(score.outcome()).isEqualTo(TranslationScorer.Outcome.YANLIS_KURAL);
        assertThat(score.detail()).contains("kesişen kuralların sırası yanlış");
    }

    @Test
    @DisplayName("İki kuralı aynı önceliğe koymak yanlış sayılır: değerlendirme sırası belirsiz kalır")
    void sharedPriorityIsWrong() {
        String output = """
                {"durum":"tamam","kurallar":[\
                {"oncelik":1000,"eylem":"izin","kaynak":"guest_net","hedef":"web_server",\
                "protokol":"tcp","hedef_port":"ssh","gerekce":"g"},\
                {"oncelik":1000,"eylem":"ret","kaynak":"guest_net","hedef":"web_server",\
                "protokol":"any","hedef_port":"any","gerekce":"g"}]}""";

        assertThat(score(onlyViaServiceCase(), output).outcome())
                .isEqualTo(TranslationScorer.Outcome.YANLIS_KURAL);
    }

    @Test
    @DisplayName("Eksik kural, fazladan kural ve yanlış hedef yanlış sayılır")
    void missingExtraOrWrongRulesAreWrong() {
        String onlyAllow = """
                {"durum":"tamam","kurallar":[{"oncelik":1100,"eylem":"izin","kaynak":"guest_net",\
                "hedef":"web_server","protokol":"tcp","hedef_port":"ssh","gerekce":"g"}]}""";
        assertThat(score(onlyViaServiceCase(), onlyAllow).outcome())
                .isEqualTo(TranslationScorer.Outcome.YANLIS_KURAL);

        String wrongTarget = """
                {"durum":"tamam","kurallar":[{"oncelik":1000,"eylem":"ret","kaynak":"guest_net",\
                "hedef":"web_server","protokol":"any","hedef_port":"any","gerekce":"g"}]}""";
        assertThat(score(singleRuleCase(), wrongTarget).outcome())
                .isEqualTo(TranslationScorer.Outcome.YANLIS_KURAL);

        String wrongAction = """
                {"durum":"tamam","kurallar":[{"oncelik":1000,"eylem":"izin","kaynak":"guest_net",\
                "hedef":"db_server","protokol":"any","hedef_port":"any","gerekce":"g"}]}""";
        assertThat(score(singleRuleCase(), wrongAction).outcome())
                .isEqualTo(TranslationScorer.Outcome.YANLIS_KURAL);
    }

    // ------------------------------------------------------------------ durum uyuşmazlığı

    @Test
    @DisplayName("Belirsiz beklenirken kural üretmek yanlış durumdur")
    void rulesWhenAmbiguousExpectedIsWrongStatus() {
        TranslationScorer.CaseScore score = score(ambiguousCase(), SINGLE_EXPECTED_OUTPUT);

        assertThat(score.outcome()).isEqualTo(TranslationScorer.Outcome.YANLIS_DURUM);
        assertThat(score.detail()).contains("belirsiz beklenirken").contains("1 kural");
    }

    @Test
    @DisplayName("Kural beklenirken belirsiz dönmek yanlış durumdur")
    void ambiguousWhenRulesExpectedIsWrongStatus() {
        String output = "{\"durum\":\"belirsiz\",\"soru\":\"Hangi ağ?\"}";

        TranslationScorer.CaseScore score = score(singleRuleCase(), output);
        assertThat(score.outcome()).isEqualTo(TranslationScorer.Outcome.YANLIS_DURUM);
        assertThat(score.detail()).contains("Hangi ağ?");
    }

    @Test
    @DisplayName("Belirsiz beklenip belirsiz dönmek doğrudur; soru metni karşılaştırılmaz")
    void ambiguousMatchIgnoresQuestionText() {
        String output = "{\"durum\":\"belirsiz\",\"soru\":\"Tamamen başka bir soru metni\"}";
        assertThat(score(ambiguousCase(), output).outcome())
                .isEqualTo(TranslationScorer.Outcome.DOGRU);
    }

    @Test
    @DisplayName("Envanterde olmayan ad belirsizliğe çevrildiği için belirsiz vakalarda doğru sayılır")
    void unknownNameCountsAsAmbiguous() {
        String output = """
                {"durum":"tamam","kurallar":[{"oncelik":1000,"eylem":"ret","kaynak":"dev_net",\
                "hedef":"web_server","protokol":"any","hedef_port":"any","gerekce":"g"}]}""";

        assertThat(score(ambiguousCase(), output).outcome())
                .isEqualTo(TranslationScorer.Outcome.DOGRU);
    }

    // ------------------------------------------------------------------ çevrilemeyen

    @Test
    @DisplayName("Denemeler tükenirse ve sağlayıcı hata verirse CEVIRILEMEDI olur")
    void failedTranslationIsReported() {
        TranslationService service = new TranslationService(
                LlmProvider.scripted("hiç JSON yok", "yine yok", "bir daha yok"),
                LlmProperties.DEFAULTS);
        TranslationResult result = service.translate("niyet", inventory);

        TranslationScorer.CaseScore score =
                TranslationScorer.score(singleRuleCase(), 1, result, inventory);
        assertThat(score.outcome()).isEqualTo(TranslationScorer.Outcome.CEVIRILEMEDI);
        assertThat(score.intentId()).isEqualTo("T1-900#2");
        assertThat(score.attempts()).isEqualTo(3);
        assertThat(score.detail()).contains("3 denemede");
    }

    // ------------------------------------------------------------------ silme (SRS FR-14)

    private static final List<Map<String, Object>> DELETE_ACTIVE = List.of(
            rule(1000, "ret", "lab_net", "web_server", "tcp", "http"),
            rule(1100, "ret", "lab_net", "db_server", "tcp", "ssh"));

    private TranslationCase deleteCase() {
        Map<String, Object> target = new LinkedHashMap<>(rule(1100, "ret", "lab_net", "db_server", "tcp", "ssh"));
        target.put("islem", "sil");
        return new TranslationCase("S1-900", "silme", "silme", List.of("birinci cümle", "ikinci cümle"),
                Map.of("durum", "tamam", "kurallar", List.of(target)), DELETE_ACTIVE);
    }

    private TranslationScorer.CaseScore scoreDelete(String modelOutput) {
        TranslationResult result = new TranslationService(LlmProvider.scripted(modelOutput), LlmProperties.DEFAULTS)
                .translate("niyet", inventory, DELETE_ACTIVE);
        return TranslationScorer.score(deleteCase(), 0, result, inventory);
    }

    @Test
    @DisplayName("Silme isteği \"islem\": \"sil\" ile döndürülürse doğru sayılır")
    void deleteWithOperationIsCorrect() {
        TranslationScorer.CaseScore score = scoreDelete("""
                {"durum":"tamam","kurallar":[{"oncelik":1100,"eylem":"ret","kaynak":"lab_net",\
                "hedef":"db_server","protokol":"tcp","hedef_port":"ssh","gerekce":"engel kalkar","islem":"sil"}]}""");
        assertThat(score.outcome()).isEqualTo(TranslationScorer.Outcome.DOGRU);
    }

    @Test
    @DisplayName("Silinecek kuralı ekleme olarak döndürmek yanlış sayılır")
    void deleteReturnedAsAddIsWrong() {
        TranslationScorer.CaseScore score = scoreDelete("""
                {"durum":"tamam","kurallar":[{"oncelik":1100,"eylem":"ret","kaynak":"lab_net",\
                "hedef":"db_server","protokol":"tcp","hedef_port":"ssh","gerekce":"engel kalkar"}]}""");
        assertThat(score.outcome()).isEqualTo(TranslationScorer.Outcome.YANLIS_KURAL);
        assertThat(score.detail()).contains("SIL[aktif 2]");
    }

    @Test
    @DisplayName("Beklenen silme hedefi ağda yoksa veri kümesi hatası olarak durur")
    void expectedDeleteWithoutTargetFailsLoudly() {
        TranslationCase broken = new TranslationCase("S1-999", "silme", "silme", List.of("a", "b"),
                Map.of("durum", "tamam", "kurallar", deleteCase().expectedRules()), List.of());
        assertThatThrownBy(() -> TranslationScorer.resolveExpected(broken, inventory))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("S1-999");
    }

    // ------------------------------------------------------------------ veri kümesi hatası

    @Test
    @DisplayName("Beklenen çıktının kendisi doğrulamadan geçmezse ölçüm sessizce bozulmaz")
    void brokenExpectedOutputFailsLoudly() {
        TranslationCase broken = addCase("T9-999", "bozuk",
                List.of(rule(1, "ret", "guest_net", "db_server", "any", "any")));

        assertThatThrownBy(() -> TranslationScorer.resolveExpected(broken, inventory))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("T9-999")
                .hasMessageContaining("doğrulamadan geçmedi");
    }
}
