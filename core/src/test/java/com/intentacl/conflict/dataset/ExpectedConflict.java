package com.intentacl.conflict.dataset;

import com.intentacl.conflict.Conflict;
import com.intentacl.conflict.ConflictType;
import com.intentacl.conflict.Severity;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Bir test vakasında beklenen (veya bulunan) tek çakışma. Karşılaştırmada açıklama metni ve
 * kesişim gösterimi değil; tür, ciddiyet ve ilgili iki kimlik kullanılır.
 *
 * @param type        çakışma türü
 * @param severity    ciddiyet
 * @param candidateId aday kuralın kimliği
 * @param otherId     karşılaştırılan kuralın veya korunan akışın kimliği
 */
public record ExpectedConflict(ConflictType type, Severity severity, String candidateId, String otherId)
        implements Comparable<ExpectedConflict> {

    private static final Comparator<ExpectedConflict> ORDER = Comparator
            .comparing(ExpectedConflict::candidateId)
            .thenComparing(ExpectedConflict::otherId)
            .thenComparing(ExpectedConflict::type)
            .thenComparing(ExpectedConflict::severity);

    public ExpectedConflict {
        Objects.requireNonNull(type);
        Objects.requireNonNull(severity);
        Objects.requireNonNull(candidateId);
        Objects.requireNonNull(otherId);
    }

    public static ExpectedConflict of(Conflict c) {
        return new ExpectedConflict(c.type(), c.severity(), c.candidateRuleId(), c.otherId());
    }

    /** Türün varsayılan ciddiyetiyle. */
    public static ExpectedConflict withDefaultSeverity(ConflictType type, String candidateId, String otherId) {
        return new ExpectedConflict(type, type.defaultSeverity(), candidateId, otherId);
    }

    /** Test vakası dosyasındaki biçim. */
    public Map<String, Object> toJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("tur", type.name());
        m.put("ciddiyet", severity.name());
        m.put("aday", candidateId);
        m.put("diger", otherId);
        return m;
    }

    @Override
    public int compareTo(ExpectedConflict o) {
        return ORDER.compare(this, o);
    }

    @Override
    public String toString() {
        return type + "/" + severity + " (" + candidateId + " ↔ " + otherId + ")";
    }
}
