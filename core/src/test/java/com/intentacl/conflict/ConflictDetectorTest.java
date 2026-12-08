package com.intentacl.conflict;

import com.intentacl.rule.AclRule;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConflictDetectorTest {

    private final ConflictDetector detector = ConflictDetector.withDefaults();

    private static AclRule r(String id, int priority, String action, String src, String dst, String proto, String port) {
        return AclRule.of(id, priority, action, src, dst, proto, port);
    }

    private static final AclRule DEFAULT_ALLOW = r("default", 1, "izin", "any", "any", "any", "any");

    @Test
    void srsSection31ExampleReportsOnlyInfoLevelGeneralization() {
        // SRS 3.1: "Misafir ağı web sunucusuna yalnızca HTTPS ile erişebilsin"
        AclRule allow443 = r("c1", 1100, "izin", "10.0.3.0/24", "10.0.1.10/32", "tcp", "443");
        AclRule denyRest = r("c2", 1000, "ret", "10.0.3.0/24", "10.0.1.10/32", "any", "any");

        ConflictReport report = detector.detect(ConflictContext.of(List.of(DEFAULT_ALLOW), List.of(allow443, denyRest)));

        assertEquals(1, report.conflicts().size(), report.conflicts().toString());
        Conflict c = report.conflicts().get(0);
        assertEquals(ConflictType.GENERALIZATION, c.type());
        assertEquals(Severity.INFO, c.severity());
        assertFalse(report.hasBlocking());
        assertFalse(report.hasWarning());
        assertEquals(Severity.INFO, report.highestSeverity().orElseThrow());
        assertEquals("kaynak 10.0.3.0/24, hedef 10.0.1.10/32, protokol tcp, port 443", c.intersection());
    }

    @Test
    void defaultPolicyRuleIsIgnored() {
        AclRule deny = r("c1", 1000, "ret", "10.0.3.0/24", "10.0.2.10/32", "any", "any");
        ConflictReport report = detector.detect(ConflictContext.of(List.of(DEFAULT_ALLOW), List.of(deny)));
        assertTrue(report.isEmpty(), report.conflicts().toString());
    }

    @Test
    void disjointRulesDoNotConflict() {
        AclRule active = r("a1", 1000, "ret", "10.0.3.0/24", "10.0.1.10/32", "any", "any");
        AclRule otherDst = r("c1", 1500, "izin", "10.0.3.0/24", "10.0.2.10/32", "any", "any");
        AclRule otherProto = r("c2", 1500, "izin", "10.0.3.0/24", "10.0.1.10/32", "tcp", "443");
        AclRule udpVsTcp = r("c3", 900, "izin", "10.0.9.0/24", "10.0.1.10/32", "udp", "53");
        AclRule tcp53 = r("a2", 800, "ret", "10.0.9.0/24", "10.0.1.10/32", "tcp", "53");

        assertTrue(detector.detect(ConflictContext.of(List.of(active), List.of(otherDst))).isEmpty());
        assertTrue(detector.detect(ConflictContext.of(List.of(tcp53), List.of(udpVsTcp))).isEmpty());
        // c2, a1'in istisnası olduğu için genelleme beklenir; ayrık değil
        assertEquals(ConflictType.GENERALIZATION,
                detector.detect(ConflictContext.of(List.of(active), List.of(otherProto))).conflicts().get(0).type());
    }

    @Test
    void sameActionPartialOverlapIsNotAConflict() {
        AclRule a = r("a1", 1000, "ret", "10.0.0.0/16", "10.0.1.10/32", "any", "any");
        AclRule c = r("c1", 1500, "ret", "10.0.3.0/24", "10.0.1.0/24", "any", "any");
        assertTrue(detector.detect(ConflictContext.of(List.of(a), List.of(c))).isEmpty());
    }

    @Test
    void redundancyIsNotReportedWhenAnInterveningRuleChangesTheOutcome() {
        AclRule lowDeny = r("a1", 100, "ret", "10.0.0.0/16", "any", "any", "any");
        AclRule midAllow = r("a2", 200, "izin", "10.0.3.0/24", "any", "any", "any");
        AclRule highDeny = r("c1", 300, "ret", "10.0.3.15/32", "any", "any", "any");

        // Aradaki izin kuralı yokken c1 gereksizdir
        ConflictReport withoutMid = detector.detect(ConflictContext.of(List.of(lowDeny), List.of(highDeny)));
        assertEquals(1, withoutMid.conflicts().size());
        assertEquals(ConflictType.REDUNDANCY, withoutMid.conflicts().get(0).type());

        // Aradaki izin kuralı varken c1 gerekli bir istisnadır: gereksizlik yok, a2 ile genelleme var
        ConflictReport withMid = detector.detect(ConflictContext.of(List.of(lowDeny, midAllow), List.of(highDeny)));
        assertTrue(withMid.ofType(ConflictType.REDUNDANCY).isEmpty(), withMid.conflicts().toString());
        assertEquals(1, withMid.ofType(ConflictType.GENERALIZATION).size());
        assertEquals("a2", withMid.ofType(ConflictType.GENERALIZATION).get(0).otherId());
    }

    @Test
    void sameActionRuleIsNotRedundantWhenAnOppositeRuleSharesItsPriority() {
        // c1 eklenmeden önce 10.0.0.0/24 → tcp/443 trafiği a2 ile reddediliyor; c1 eklenince aynı
        // öncelikte izin ve ret olduğundan karar belirsizleşiyor. c1 ağı değiştirdiği için gereksiz değil.
        AclRule broadAllow = r("a1", 100, "izin", "10.0.0.0/16", "any", "tcp", "any");
        AclRule deny = r("a2", 400, "ret", "10.0.0.0/24", "any", "tcp", "443");
        AclRule allow = r("c1", 400, "izin", "10.0.0.0/24", "any", "tcp", "443");

        ConflictReport report = detector.detect(ConflictContext.of(List.of(broadAllow, deny), List.of(allow)));
        assertTrue(report.ofType(ConflictType.REDUNDANCY).isEmpty(), report.conflicts().toString());
        assertEquals(1, report.ofType(ConflictType.DIRECT_CONTRADICTION).size());

        // Aynı öncelikteki ret kuralı yokken c1 gerçekten gereksizdir
        ConflictReport alone = detector.detect(ConflictContext.of(List.of(broadAllow), List.of(allow)));
        assertEquals(1, alone.ofType(ConflictType.REDUNDANCY).size());
    }

    @Test
    void candidatesAreComparedWithEachOther() {
        // FR-20: aynı kümedeki adaylar da karşılaştırılır
        AclRule c1 = r("c1", 1500, "izin", "10.0.3.0/24", "10.0.1.10/32", "tcp", "80");
        AclRule c2 = r("c2", 1500, "ret", "10.0.3.0/24", "10.0.1.10/32", "any", "any");
        ConflictReport report = detector.detect(ConflictContext.of(List.of(), List.of(c1, c2)));
        assertEquals(1, report.conflicts().size());
        assertEquals(ConflictType.DIRECT_CONTRADICTION, report.conflicts().get(0).type());
        assertTrue(report.hasBlocking());
        assertTrue(report.conflicts().get(0).description().contains("aday kural #c2"));
    }

    @Test
    void protectedFlowViolationIsBlocking() {
        // SRS 3.3, adım 6: yönetim ağını engelleyen niyet
        ProtectedFlow mgmtToController = ProtectedFlow.of("pf1", "Yönetim ağından denetleyiciye erişim",
                "10.0.9.0/24", "10.0.0.254/32", "tcp", "8080");
        AclRule blockMgmt = r("c1", 3000, "ret", "10.0.9.0/24", "any", "any", "any");
        AclRule allowMgmt = r("c2", 3000, "izin", "10.0.9.0/24", "10.0.1.10/32", "tcp", "443");

        ConflictReport report = detector.detect(
                new ConflictContext(List.of(), List.of(blockMgmt), List.of(mgmtToController)));
        assertEquals(1, report.conflicts().size());
        Conflict c = report.conflicts().get(0);
        assertEquals(ConflictType.PROTECTED_FLOW_VIOLATION, c.type());
        assertEquals(Severity.BLOCKING, c.severity());
        assertEquals("pf1", c.otherId());
        assertEquals("kaynak 10.0.9.0/24, hedef 10.0.0.254/32, protokol tcp, port 8080", c.intersection());

        ConflictReport allowReport = detector.detect(
                new ConflictContext(List.of(), List.of(allowMgmt), List.of(mgmtToController)));
        assertTrue(allowReport.isEmpty());
    }

    @Test
    void severitiesCanBeOverriddenByConfiguration() {
        ConflictDetector custom = new ConflictDetector(List.of(new PairwiseConflictCheck()),
                Map.of(ConflictType.CORRELATION, Severity.BLOCKING));
        AclRule active = r("a1", 2000, "ret", "10.0.3.0/24", "any", "any", "any");
        AclRule cand = r("c1", 2500, "izin", "10.0.0.0/16", "10.0.1.10/32", "tcp", "80");
        ConflictReport report = custom.detect(ConflictContext.of(List.of(active), List.of(cand)));
        assertEquals(Severity.BLOCKING, report.conflicts().get(0).severity());
    }

    @Test
    void resultIsDeterministicRegardlessOfInputOrder() {
        // NFR-REL-01
        List<AclRule> active = new ArrayList<>(List.of(
                r("a1", 2000, "ret", "10.0.3.0/24", "any", "any", "any"),
                r("a2", 1500, "izin", "10.0.0.0/16", "10.0.1.10/32", "tcp", "443"),
                r("a3", 1200, "ret", "10.0.3.0/25", "10.0.1.0/24", "any", "any"),
                r("a4", 900, "izin", "any", "10.0.2.10/32", "udp", "53"),
                r("a5", 2500, "izin", "10.0.3.15/32", "any", "icmp", "any")));
        List<AclRule> candidates = new ArrayList<>(List.of(
                r("c1", 1500, "ret", "10.0.3.0/24", "10.0.1.10/32", "tcp", "400-500"),
                r("c2", 2000, "izin", "10.0.3.0/24", "10.0.2.0/24", "any", "any"),
                r("c3", 1500, "izin", "10.0.3.0/24", "10.0.1.10/32", "tcp", "443")));

        ConflictReport expected = detector.detect(ConflictContext.of(active, candidates));
        assertFalse(expected.isEmpty());
        // c1 ile c3 arasında aday-aday çakışması var; roller sıraya bağlı olmamalı
        assertTrue(expected.conflicts().stream()
                .anyMatch(c -> c.candidateRuleId().equals("c1") && c.otherId().equals("c3")));
        Random random = new Random(42);
        for (int i = 0; i < 20; i++) {
            Collections.shuffle(active, random);
            Collections.shuffle(candidates, random);
            assertEquals(expected, detector.detect(ConflictContext.of(active, candidates)));
        }
    }
}
