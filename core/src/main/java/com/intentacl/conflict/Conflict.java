package com.intentacl.conflict;

import java.util.Objects;

/**
 * Tek bir çakışma kaydı (SRS FR-21): tür, ciddiyet, ilgili iki kural, kesişen eşleşme alanı ve açıklama.
 *
 * @param type            çakışma türü
 * @param severity        ciddiyet
 * @param candidateRuleId denetlenen aday kuralın kimliği
 * @param otherId         karşılaştırılan kuralın veya korunan akışın kimliği
 * @param intersection    kesişen eşleşme alanının okunabilir gösterimi
 * @param description     insan tarafından okunabilir açıklama
 */
public record Conflict(
        ConflictType type,
        Severity severity,
        String candidateRuleId,
        String otherId,
        String intersection,
        String description) {

    public Conflict {
        Objects.requireNonNull(type);
        Objects.requireNonNull(severity);
        Objects.requireNonNull(candidateRuleId);
        Objects.requireNonNull(otherId);
        Objects.requireNonNull(intersection);
        Objects.requireNonNull(description);
    }

    public Conflict withSeverity(Severity newSeverity) {
        return new Conflict(type, newSeverity, candidateRuleId, otherId, intersection, description);
    }
}
