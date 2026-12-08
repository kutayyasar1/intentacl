package com.intentacl.conflict;

import com.intentacl.rule.AclRule;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * SRS Çizelge 3.1: ağda "10.0.3.0/24 kaynağından gelen tüm trafiği reddet (öncelik 2000)"
 * kuralı aktifken çeşitli aday kurallar için beklenen çakışma sonuçları.
 */
class SrsTable31Test {

    private static final AclRule ACTIVE = AclRule.of("a1", 2000, "ret", "10.0.3.0/24", "any", "any", "any");

    private final ConflictDetector detector = ConflictDetector.withDefaults();

    private void assertSingle(AclRule candidate, ConflictType expectedType, Severity expectedSeverity) {
        ConflictReport report = detector.detect(ConflictContext.of(List.of(ACTIVE), List.of(candidate)));
        assertEquals(1, report.conflicts().size(), "Tek çakışma bekleniyordu: " + report.conflicts());
        Conflict c = report.conflicts().get(0);
        assertEquals(expectedType, c.type());
        assertEquals(expectedSeverity, c.severity());
        assertEquals("c1", c.candidateRuleId());
        assertEquals("a1", c.otherId());
    }

    @Test
    void row1_shadowing() {
        assertSingle(AclRule.of("c1", 1500, "izin", "10.0.3.15/32", "10.0.1.10/32", "tcp", "443"),
                ConflictType.SHADOWING, Severity.BLOCKING);
    }

    @Test
    void row2_redundancy() {
        assertSingle(AclRule.of("c1", 1500, "ret", "10.0.3.0/25", "any", "any", "any"),
                ConflictType.REDUNDANCY, Severity.WARNING);
    }

    @Test
    void row3_generalization() {
        assertSingle(AclRule.of("c1", 2500, "izin", "10.0.3.15/32", "10.0.1.10/32", "tcp", "443"),
                ConflictType.GENERALIZATION, Severity.INFO);
    }

    @Test
    void row4_correlation() {
        assertSingle(AclRule.of("c1", 2500, "izin", "10.0.0.0/16", "10.0.1.10/32", "tcp", "80"),
                ConflictType.CORRELATION, Severity.WARNING);
    }

    @Test
    void row5_directContradiction() {
        assertSingle(AclRule.of("c1", 2000, "izin", "10.0.3.0/24", "any", "any", "any"),
                ConflictType.DIRECT_CONTRADICTION, Severity.BLOCKING);
    }
}
