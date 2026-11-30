package com.intentacl.conflict;

import java.util.List;
import java.util.Optional;

/**
 * Bir değişiklik kümesi için çakışma denetiminin sonucu.
 */
public record ConflictReport(List<Conflict> conflicts) {

    public ConflictReport {
        conflicts = List.copyOf(conflicts);
    }

    /** Engelleyici çakışma varsa küme onay kuyruğuna gönderilmez (SRS FR-22). */
    public boolean hasBlocking() {
        return conflicts.stream().anyMatch(c -> c.severity() == Severity.BLOCKING);
    }

    /** Uyarı varsa uzman onaylarken açıklama yazmak zorundadır (SRS FR-23). */
    public boolean hasWarning() {
        return conflicts.stream().anyMatch(c -> c.severity() == Severity.WARNING);
    }

    /** Onay kuyruğunda gösterilen en yüksek ciddiyet (SRS UI-06). */
    public Optional<Severity> highestSeverity() {
        return conflicts.stream().map(Conflict::severity).max(Enum::compareTo);
    }

    public List<Conflict> ofType(ConflictType type) {
        return conflicts.stream().filter(c -> c.type() == type).toList();
    }

    public boolean isEmpty() {
        return conflicts.isEmpty();
    }
}
