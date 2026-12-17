package com.intentacl.translation.dataset;

import com.intentacl.conflict.MatchSpace;
import com.intentacl.context.Inventory;
import com.intentacl.rule.AclRule;
import com.intentacl.translation.TranslationResult;
import com.intentacl.validation.CandidateRule;
import com.intentacl.validation.IrValidator;
import com.intentacl.validation.ValidationResult;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Çeviri çıktısını beklenen çıktıyla karşılaştırır.
 *
 * <p>Karşılaştırma {@code beklenen-v1.json} dosyasının kendi koyduğu iki kurala uyar:
 * <ul>
 *   <li><b>Öncelik değerleri yalnızca göreli sıra olarak karşılaştırılır</b> ve yalnızca
 *       <b>eşleşme alanları kesişen</b> kural çiftleri için. Sayıların kendisi karşılaştırılmaz:
 *       1100/1000 ile 3000/2000 aynıdır. Kesişmeyen kurallarda sıra hiç karşılaştırılmaz, çünkü
 *       anlamı yoktur: A→B ile B→A hiçbir paketle birlikte eşleşmez, hangisinin önce
 *       değerlendirildiği ağdaki davranışı değiştirmez. Kesişen çiftlerde ise sıra anlamlıdır ve
 *       ikisini aynı önceliğe koymak yanlıştır — o durumda değerlendirme sırası belirsiz kalır.
 *       Kesişim ölçütü, çakışma denetleyicisinin kendi ölçütüdür
 *       ({@link MatchSpace#intersects}, SDD 5.5); ölçüm aracı kendi tanımını uydurmaz.</li>
 *   <li><b>Gerekçe ve soru metinleri karşılaştırılmaz.</b></li>
 * </ul>
 *
 * <p>Kurallar <em>çözülmüş</em> hâlleriyle karşılaştırılır: adlar envanterden adreslere, hizmet
 * adları protokol/porta çevrilir. Bu sayede {@code https} ile {@code 443}, {@code guest_net} ile
 * {@code 10.0.3.0/24} aynı kabul edilir — modelin hangi yazımı seçtiği değil, ağda ne anlama
 * geldiği ölçülür.
 */
public final class TranslationScorer {

    /** Bir niyet cümlesinin sonucu. */
    public enum Outcome {
        /** Beklenen çıktı elde edildi. */
        DOGRU,
        /** Durum yanlış: belirsiz beklenirken kural üretildi ya da tersi. */
        YANLIS_DURUM,
        /** Durum doğru ama kurallar ya da göreli öncelik sırası tutmuyor. */
        YANLIS_KURAL,
        /** Çeviri hiç tamamlanamadı (denemeler tükendi veya sağlayıcı hatası). */
        CEVIRILEMEDI
    }

    /**
     * Tek bir niyet cümlesinin puanı.
     *
     * @param intentId cümle kimliği (ör. T1-001#2)
     * @param caseId   vaka kimliği
     * @param pattern  vaka kalıbı
     * @param intent   niyet cümlesi
     * @param outcome  sonuç
     * @param detail   sonucun açıklaması; doğruysa boş
     * @param result   çeviri hizmetinin döndürdüğü sonuç (denemeler dahil)
     */
    public record CaseScore(String intentId, String caseId, String pattern, String intent,
                            Outcome outcome, String detail, TranslationResult result) {

        public boolean isCorrect() {
            return outcome == Outcome.DOGRU;
        }

        public int attempts() {
            return result.attempts().size();
        }
    }

    private static final IrValidator VALIDATOR = new IrValidator();

    private TranslationScorer() {
    }

    /** Bir niyet cümlesinin çeviri sonucunu puanlar. */
    public static CaseScore score(TranslationCase testCase, int intentIndex,
                                  TranslationResult result, Inventory inventory) {
        String intent = testCase.intents().get(intentIndex);
        String intentId = testCase.intentId(intentIndex);

        if (result.outcome() == TranslationResult.Outcome.FAILED) {
            return new CaseScore(intentId, testCase.id(), testCase.pattern(), intent,
                    Outcome.CEVIRILEMEDI, result.failureSummary(), result);
        }

        boolean actualAmbiguous = result.outcome() == TranslationResult.Outcome.AMBIGUOUS;
        if (testCase.expectsAmbiguous()) {
            return actualAmbiguous
                    ? correct(intentId, testCase, intent, result)
                    : new CaseScore(intentId, testCase.id(), testCase.pattern(), intent,
                            Outcome.YANLIS_DURUM,
                            "belirsiz beklenirken " + result.rules().size() + " kural üretildi", result);
        }
        if (actualAmbiguous) {
            return new CaseScore(intentId, testCase.id(), testCase.pattern(), intent,
                    Outcome.YANLIS_DURUM,
                    "kural beklenirken belirsiz döndü: " + result.question(), result);
        }

        String mismatch = compare(resolveExpected(testCase, inventory), result.rules());
        if (mismatch == null) {
            return correct(intentId, testCase, intent, result);
        }
        return new CaseScore(intentId, testCase.id(), testCase.pattern(), intent,
                Outcome.YANLIS_KURAL, mismatch, result);
    }

    private static CaseScore correct(String intentId, TranslationCase testCase, String intent,
                                     TranslationResult result) {
        return new CaseScore(intentId, testCase.id(), testCase.pattern(), intent, Outcome.DOGRU, "", result);
    }

    // ------------------------------------------------------------------ karşılaştırma

    /** Beklenen kuralları doğrulayıcıdan geçirip adresleri çözer. */
    static List<CandidateRule> resolveExpected(TranslationCase testCase, Inventory inventory) {
        Map<String, Object> ir = new LinkedHashMap<>();
        ir.put(IrValidator.STATUS, IrValidator.STATUS_OK);
        ir.put(IrValidator.RULES, testCase.expectedRules());
        // Aktif kurallar verilir: beklenen bir silme isteğinin hedefi ağda yoksa bu da veri
        // kümesi hatasıdır.
        ValidationResult validation = VALIDATOR.validate(ir, inventory, testCase.activeRules());
        if (!validation.isValid()) {
            // Beklenen çıktının kendisi şemadan geçmiyorsa bu bir veri kümesi hatasıdır;
            // sessizce yanlış ölçüme dönüşmemeli.
            throw new IllegalStateException("'" + testCase.id()
                    + "' vakasının beklenen çıktısı doğrulamadan geçmedi: " + validation.errors());
        }
        return validation.rules();
    }

    /**
     * İki kural kümesini karşılaştırır. Uyuşuyorlarsa {@code null}, uyuşmuyorlarsa farkın
     * açıklaması döner.
     *
     * <p>Önce kuralların kendileri (anlamsal imzaları) çoklu küme olarak karşılaştırılır; sonra
     * yalnızca <em>kesişen</em> çiftlerin göreli öncelik sırası denetlenir.
     */
    static String compare(List<CandidateRule> expected, List<CandidateRule> actual) {
        List<String> expectedSignatures = signaturesOf(expected);
        List<String> actualSignatures = signaturesOf(actual);
        if (!expectedSignatures.equals(actualSignatures)) {
            return "kurallar farklı: beklenen " + expectedSignatures + ", gelen " + actualSignatures;
        }

        List<AclRule> expectedRules = pairBySignature(expected);
        List<AclRule> actualRules = pairBySignature(actual);
        for (int i = 0; i < expectedRules.size(); i++) {
            for (int j = i + 1; j < expectedRules.size(); j++) {
                AclRule a = expectedRules.get(i);
                AclRule b = expectedRules.get(j);
                if (!MatchSpace.of(a).intersects(MatchSpace.of(b))) {
                    continue; // kesişmiyorlar: sıra anlamsız
                }
                int expectedOrder = Integer.signum(a.priority() - b.priority());
                int actualOrder = Integer.signum(
                        actualRules.get(i).priority() - actualRules.get(j).priority());
                if (expectedOrder != actualOrder) {
                    return "kesişen kuralların sırası yanlış: " + signature(a) + " ile "
                            + signature(b) + " arasında beklenen " + describeOrder(expectedOrder)
                            + ", gelen " + describeOrder(actualOrder);
                }
            }
        }
        return null;
    }

    private static String describeOrder(int order) {
        return switch (order) {
            case 1 -> "ilki önce";
            case -1 -> "ikincisi önce";
            default -> "aynı öncelik (sıra belirsiz)";
        };
    }

    /** Kuralların anlamsal imzaları, karşılaştırılabilmesi için sıralanmış olarak. */
    static List<String> signaturesOf(List<CandidateRule> rules) {
        return rules.stream().map(TranslationScorer::signature).sorted().toList();
    }

    /**
     * Kuralları imzalarına göre sıralar; iki kümenin aynı sıradaki öğeleri böylece birbirine
     * karşılık gelir ve önceliklerini çift çift karşılaştırmak anlamlı olur.
     */
    private static List<AclRule> pairBySignature(List<CandidateRule> rules) {
        return rules.stream()
                .sorted(java.util.Comparator.comparing((CandidateRule c) -> signature(c)))
                .map(CandidateRule::rule).toList();
    }

    /**
     * Aday kuralın imzası: silme isteklerinde başına "SIL" ve silinecek aktif kuralın sırası
     * eklenir. Ekleme ile aynı içerikli silme farklı bir sonuçtur (SRS FR-14) ve doğru sayılmamalıdır.
     */
    static String signature(CandidateRule candidate) {
        String rule = signature(candidate.rule());
        if (!candidate.isDelete()) {
            return rule;
        }
        // Aynı içerikli iki aktif kural varsa yanlış olanı silmek doğru sayılmasın: hedefin aktif
        // kurallar listesindeki sırası da imzaya girer.
        Integer target = candidate.deleteTargetIndex();
        return "SIL" + (target == null ? "" : "[aktif " + (target + 1) + "]") + " " + rule;
    }

    /** Bir kuralın anlamsal imzası: kimlik, öncelik ve gerekçe dışındaki her şey. */
    static String signature(AclRule rule) {
        return rule.action() + " " + rule.source() + "->" + rule.destination()
                + " " + rule.protocol() + "/" + rule.destinationPort();
    }
}
