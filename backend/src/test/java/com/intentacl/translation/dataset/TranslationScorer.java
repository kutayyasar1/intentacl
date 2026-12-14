package com.intentacl.translation.dataset;

import com.intentacl.context.Inventory;
import com.intentacl.rule.AclRule;
import com.intentacl.translation.TranslationResult;
import com.intentacl.validation.CandidateRule;
import com.intentacl.validation.IrValidator;
import com.intentacl.validation.ValidationResult;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Çeviri çıktısını beklenen çıktıyla karşılaştırır.
 *
 * <p>Karşılaştırma {@code beklenen-v1.json} dosyasının kendi koyduğu iki kurala uyar:
 * <ul>
 *   <li><b>Öncelik değerleri yalnızca göreli sıra olarak karşılaştırılır.</b> Kurallar önceliğe
 *       göre azalan biçimde kuşaklara ayrılır; sayıların kendisi değil, hangi kuralın hangi
 *       kuşakta olduğu karşılaştırılır. Böylece 1100/1000 ile 3000/2000 aynı sayılır, ama iki
 *       kuralı aynı önceliğe koymak farklı sayılır (o durumda değerlendirme sırası belirsizdir).</li>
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

        List<List<String>> expected = bandsOf(resolveExpected(testCase, inventory));
        List<List<String>> actual = bandsOf(result.rules());
        if (expected.equals(actual)) {
            return correct(intentId, testCase, intent, result);
        }
        return new CaseScore(intentId, testCase.id(), testCase.pattern(), intent, Outcome.YANLIS_KURAL,
                "beklenen " + expected + ", gelen " + actual, result);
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
        ValidationResult validation = VALIDATOR.validate(ir, inventory);
        if (!validation.isValid()) {
            // Beklenen çıktının kendisi şemadan geçmiyorsa bu bir veri kümesi hatasıdır;
            // sessizce yanlış ölçüme dönüşmemeli.
            throw new IllegalStateException("'" + testCase.id()
                    + "' vakasının beklenen çıktısı doğrulamadan geçmedi: " + validation.errors());
        }
        return validation.rules();
    }

    /**
     * Kuralları önceliğe göre azalan kuşaklara ayırır. Her kuşak, o öncelikteki kuralların
     * imzalarının sıralı listesidir; böylece karşılaştırma yalnızca göreli sıraya bakar.
     */
    static List<List<String>> bandsOf(List<CandidateRule> rules) {
        TreeMap<Integer, List<String>> byPriority = new TreeMap<>(java.util.Comparator.reverseOrder());
        for (CandidateRule candidate : rules) {
            byPriority.computeIfAbsent(candidate.rule().priority(), k -> new ArrayList<>())
                    .add(signature(candidate.rule()));
        }
        List<List<String>> bands = new ArrayList<>();
        for (List<String> band : byPriority.values()) {
            band.sort(null);
            bands.add(List.copyOf(band));
        }
        return List.copyOf(bands);
    }

    /** Bir kuralın anlamsal imzası: kimlik, öncelik ve gerekçe dışındaki her şey. */
    static String signature(AclRule rule) {
        return rule.action() + " " + rule.source() + "->" + rule.destination()
                + " " + rule.protocol() + "/" + rule.destinationPort();
    }
}
