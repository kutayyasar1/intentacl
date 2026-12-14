package com.intentacl.translation;

import com.intentacl.validation.CandidateRule;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Bir niyetin çevrilmesinin sonucu: bütün denemeler ve varılan nokta.
 *
 * @param outcome  sonuç
 * @param rules    {@link Outcome#TRANSLATED} ise adları çözülmüş aday kurallar; aksi halde boş
 * @param question {@link Outcome#AMBIGUOUS} ise kullanıcıya sorulacak soru; aksi halde {@code null}
 * @param attempts yapılan bütün denemeler, sırayla; en az bir tane (SRS FR-13)
 */
public record TranslationResult(Outcome outcome, List<CandidateRule> rules, String question,
                                List<TranslationAttempt> attempts) {

    public enum Outcome {
        /** Kurallar üretildi ve doğrulamadan geçti; çakışma denetimine gönderilebilir. */
        TRANSLATED,
        /** Niyet belirsiz; kullanıcıya soru soruluyor. Değişiklik kümesi BELİRSİZ olur (SRS FR-11). */
        AMBIGUOUS,
        /** Yeniden denemeler tükendi ya da sağlayıcıya ulaşılamadı; kural üretilemedi. */
        FAILED
    }

    public TranslationResult {
        Objects.requireNonNull(outcome, "outcome");
        rules = List.copyOf(rules);
        attempts = List.copyOf(attempts);
        if (attempts.isEmpty()) {
            throw new IllegalArgumentException("en az bir deneme kaydedilmelidir (SRS FR-13)");
        }
    }

    public boolean isTranslated() {
        return outcome == Outcome.TRANSLATED;
    }

    /** Kullanıcıya sorulacak netleştirme sorusu, varsa (SRS FR-11). */
    public Optional<String> clarificationQuestion() {
        return Optional.ofNullable(question);
    }

    /** Son deneme. */
    public TranslationAttempt lastAttempt() {
        return attempts.get(attempts.size() - 1);
    }

    /** Bütün denemelerin toplam süresi. */
    public long totalDurationMillis() {
        return attempts.stream().mapToLong(TranslationAttempt::durationMillis).sum();
    }

    public int totalTokens() {
        return attempts.stream().mapToInt(TranslationAttempt::totalTokens).sum();
    }

    public double totalCost() {
        return attempts.stream().mapToDouble(TranslationAttempt::estimatedCost).sum();
    }

    /** Başarısızsa kullanıcıya ve uzmana gösterilecek açıklama. */
    public String failureSummary() {
        TranslationAttempt last = lastAttempt();
        return "Niyet " + attempts.size() + " denemede kurala çevrilemedi. Son hata ("
                + last.status() + "): "
                + (last.errors().isEmpty() ? "ayrıntı yok" : String.join("; ", last.errors()));
    }

    public Map<String, Object> toJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sonuc", outcome.name());
        m.put("kural_sayisi", rules.size());
        m.put("soru", question);
        m.put("deneme_sayisi", attempts.size());
        m.put("toplam_sure_ms", totalDurationMillis());
        m.put("toplam_token", totalTokens());
        m.put("toplam_maliyet", totalCost());
        m.put("denemeler", attempts.stream().map(TranslationAttempt::toJson).toList());
        return m;
    }
}
