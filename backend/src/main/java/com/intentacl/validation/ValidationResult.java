package com.intentacl.validation;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Bir LLM çıktısının doğrulama sonucu.
 *
 * @param outcome  sonuç
 * @param issues   bütün hata ve uyarılar (deterministik sırada)
 * @param rules    {@link Outcome#VALID} ise adları çözülmüş aday kurallar; aksi halde boş
 * @param question {@link Outcome#AMBIGUOUS} ise LLM'in netleştirme sorusu; aksi halde {@code null}
 */
public record ValidationResult(Outcome outcome, List<ValidationIssue> issues, List<CandidateRule> rules,
                               String question) {

    public enum Outcome {
        /** Hata yok; kurallar çakışma denetimine gönderilebilir. */
        VALID,
        /** LLM niyeti belirsiz buldu ve bir soru döndürdü (SRS FR-11). */
        AMBIGUOUS,
        /** En az bir hata var. */
        INVALID
    }

    public ValidationResult {
        issues = List.copyOf(issues);
        rules = List.copyOf(rules);
    }

    public List<ValidationIssue> errors() {
        return issues.stream().filter(ValidationIssue::isError).toList();
    }

    public List<ValidationIssue> warnings() {
        return issues.stream().filter(i -> !i.isError()).toList();
    }

    public boolean isValid() {
        return outcome == Outcome.VALID;
    }

    /**
     * Hataların tamamı envanterde bulunmayan adlardan kaynaklanıyorsa, kullanıcıya sorulacak
     * netleştirme sorusu (SDD Çizelge 4.2: "Envanterde olmayan ad → BELİRSİZ").
     */
    public Optional<String> unknownNameQuestion() {
        List<ValidationIssue> errors = errors();
        if (errors.isEmpty() || !errors.stream().allMatch(i -> i.code() == IssueCode.UNKNOWN_NAME)) {
            return Optional.empty();
        }
        Set<String> names = new LinkedHashSet<>();
        for (ValidationIssue i : errors) {
            names.add(IrValidator.unknownNameOf(i));
        }
        String list = names.stream().map(n -> "'" + n + "'").collect(Collectors.joining(", "));
        return Optional.of("Ağ envanterinde " + list + " adında bir nesne bulunamadı. Hangi host, alt ağ veya hizmeti kastettiniz?");
    }

    /**
     * LLM'e yeniden deneme isteminde gönderilecek hata özeti (SRS FR-10, SDD 5.3).
     * Hata yoksa boş metin döner.
     */
    public String feedbackForLlm() {
        List<ValidationIssue> errors = errors();
        if (errors.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder("Önceki yanıtın şema doğrulamasından geçmedi. Hatalar:\n");
        for (ValidationIssue i : errors) {
            sb.append("- ").append(i.path()).append(": ").append(i.message()).append('\n');
        }
        sb.append("Yanıtı bu hataları düzelterek, yalnızca şemaya uygun JSON olarak yeniden üret.");
        return sb.toString();
    }
}
