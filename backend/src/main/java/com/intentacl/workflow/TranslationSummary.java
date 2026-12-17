package com.intentacl.workflow;

import com.intentacl.translation.TranslationAttempt;
import com.intentacl.translation.TranslationResult;
import java.util.List;
import java.util.Objects;

/**
 * Çevirinin değişiklik kümesinde saklanan özeti ve bütün denemeleri (SRS FR-13: her deneme kayıt
 * altına alınır; uzman modelin ham çıktısını görebilmelidir).
 *
 * @param question model netleştirme sorusu sorduysa o soru; değilse {@code null}
 * @param failure  çeviri başarısızsa nedeni; değilse {@code null}
 */
public record TranslationSummary(TranslationResult.Outcome outcome, String question, String failure,
                                 List<TranslationAttempt> attempts) {

    public TranslationSummary {
        Objects.requireNonNull(outcome, "outcome");
        attempts = List.copyOf(attempts);
    }

    public static TranslationSummary of(TranslationResult result) {
        return new TranslationSummary(result.outcome(), result.clarificationQuestion().orElse(null),
                result.outcome() == TranslationResult.Outcome.FAILED ? result.failureSummary() : null,
                result.attempts());
    }

    public long totalDurationMillis() {
        return attempts.stream().mapToLong(TranslationAttempt::durationMillis).sum();
    }

    public int totalTokens() {
        return attempts.stream().mapToInt(TranslationAttempt::totalTokens).sum();
    }

    public double totalCost() {
        return attempts.stream().mapToDouble(TranslationAttempt::estimatedCost).sum();
    }
}
