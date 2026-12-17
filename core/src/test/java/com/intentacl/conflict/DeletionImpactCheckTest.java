package com.intentacl.conflict;

import com.intentacl.rule.AclRule;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Silme niyetlerinin korunan akışlara etkisi (SRS FR-14, FR-24). */
class DeletionImpactCheckTest {

    private final ConflictDetector detector = ConflictDetector.withDefaults();

    private static AclRule r(String id, int priority, String action, String src, String dst, String proto, String port) {
        return AclRule.of(id, priority, action, src, dst, proto, port);
    }

    private static final AclRule DEFAULT_ALLOW = r("default", 1, "izin", "any", "any", "any", "any");

    /** Yönetim ağından web sunucusuna SSH korunuyor. */
    private static final ProtectedFlow MGMT_SSH =
            ProtectedFlow.of("k1", "Yönetimden web'e SSH", "10.0.9.0/24", "10.0.1.10/32", "tcp", "22");

    /** Web sunucusuna gelen her şeyi kesen geniş ret kuralı; yönetim ağı için bir izin istisnası var. */
    private static final AclRule DENY_ALL_TO_WEB = r("a1", 1000, "ret", "any", "10.0.1.10/32", "any", "any");
    private static final AclRule ALLOW_MGMT_TO_WEB = r("a2", 2000, "izin", "10.0.9.0/24", "10.0.1.10/32", "any", "any");

    private ConflictReport detectDeleting(List<AclRule> active, List<AclRule> deleted, ProtectedFlow... flows) {
        return detector.detect(new ConflictContext(active, List.of(), List.of(flows), deleted));
    }

    @Test
    void deletingAnAllowExceptionExposesTheDenyBelowIt() {
        ConflictReport report = detectDeleting(List.of(DEFAULT_ALLOW, DENY_ALL_TO_WEB, ALLOW_MGMT_TO_WEB),
                List.of(ALLOW_MGMT_TO_WEB), MGMT_SSH);

        assertEquals(1, report.conflicts().size(), report.conflicts().toString());
        Conflict c = report.conflicts().get(0);
        assertEquals(ConflictType.PROTECTED_FLOW_VIOLATION, c.type());
        assertEquals(Severity.BLOCKING, c.severity());
        assertEquals("a2", c.candidateRuleId());
        assertEquals("k1", c.otherId());
        assertEquals("kaynak 10.0.9.0/24, hedef 10.0.1.10/32, protokol tcp, port 22", c.intersection());
        assertTrue(c.description().contains("#a1"), c.description());
        assertTrue(report.hasBlocking());
    }

    @Test
    void sameChangeWithoutDeletionReportsNothing() {
        ConflictReport report = detector.detect(new ConflictContext(
                List.of(DEFAULT_ALLOW, DENY_ALL_TO_WEB, ALLOW_MGMT_TO_WEB), List.of(), List.of(MGMT_SSH)));
        assertTrue(report.isEmpty(), report.conflicts().toString());
    }

    @Test
    void deletingAnAllowWithNoDenyBelowIsHarmless() {
        AclRule allow = r("a1", 2000, "izin", "10.0.9.0/24", "10.0.1.10/32", "tcp", "22");
        ConflictReport report = detectDeleting(List.of(DEFAULT_ALLOW, allow), List.of(allow), MGMT_SSH);
        assertTrue(report.isEmpty(), report.conflicts().toString());
    }

    @Test
    void denyAboveTheDeletedAllowWasAlreadyBlockingSoTheDeletionIsNotBlamed() {
        AclRule highDeny = r("a1", 3000, "ret", "any", "10.0.1.10/32", "any", "any");
        ConflictReport report = detectDeleting(List.of(highDeny, ALLOW_MGMT_TO_WEB),
                List.of(ALLOW_MGMT_TO_WEB), MGMT_SSH);
        assertTrue(report.isEmpty(), report.conflicts().toString());
    }

    @Test
    void denyAtTheSamePriorityIsExposed() {
        // Silmeden önce aynı öncelikte izin ve ret: karar belirsiz. Silmeden sonra kesin ret.
        AclRule tieDeny = r("a1", 2000, "ret", "any", "10.0.1.10/32", "any", "any");
        ConflictReport report = detectDeleting(List.of(tieDeny, ALLOW_MGMT_TO_WEB),
                List.of(ALLOW_MGMT_TO_WEB), MGMT_SSH);
        assertEquals(1, report.conflicts().size(), report.conflicts().toString());
    }

    @Test
    void anotherHigherAllowCoveringTheFlowKeepsItOpen() {
        AclRule sshOnly = r("a3", 1500, "izin", "10.0.9.0/24", "10.0.1.10/32", "tcp", "22");
        ConflictReport report = detectDeleting(List.of(DENY_ALL_TO_WEB, ALLOW_MGMT_TO_WEB, sshOnly),
                List.of(ALLOW_MGMT_TO_WEB), MGMT_SSH);
        assertTrue(report.isEmpty(), report.conflicts().toString());
    }

    @Test
    void anAllowBelowTheDenyDoesNotHelp() {
        AclRule lowAllow = r("a3", 500, "izin", "10.0.9.0/24", "10.0.1.10/32", "tcp", "22");
        ConflictReport report = detectDeleting(List.of(DENY_ALL_TO_WEB, ALLOW_MGMT_TO_WEB, lowAllow),
                List.of(ALLOW_MGMT_TO_WEB), MGMT_SSH);
        assertEquals(1, report.conflicts().size(), report.conflicts().toString());
    }

    @Test
    void allowThatIsAlsoDeletedDoesNotCountAsCover() {
        AclRule sshOnly = r("a3", 1500, "izin", "10.0.9.0/24", "10.0.1.10/32", "tcp", "22");
        ConflictReport report = detectDeleting(List.of(DENY_ALL_TO_WEB, ALLOW_MGMT_TO_WEB, sshOnly),
                List.of(ALLOW_MGMT_TO_WEB, sshOnly), MGMT_SSH);
        assertEquals(2, report.conflicts().size(), report.conflicts().toString());
        assertEquals(List.of("a2", "a3"), report.conflicts().stream().map(Conflict::candidateRuleId).toList());
    }

    @Test
    void deletingADenyNeverBlocksTraffic() {
        ConflictReport report = detectDeleting(List.of(DENY_ALL_TO_WEB, ALLOW_MGMT_TO_WEB),
                List.of(DENY_ALL_TO_WEB), MGMT_SSH);
        assertTrue(report.isEmpty(), report.conflicts().toString());
    }

    @Test
    void flowOutsideTheDeletedRuleIsNotAffected() {
        ProtectedFlow guestDns = ProtectedFlow.of("k2", "Misafir DNS", "10.0.3.0/24", "10.0.1.53/32", "udp", "53");
        ConflictReport report = detectDeleting(List.of(DENY_ALL_TO_WEB, ALLOW_MGMT_TO_WEB),
                List.of(ALLOW_MGMT_TO_WEB), guestDns);
        assertTrue(report.isEmpty(), report.conflicts().toString());
    }

    @Test
    void allExposingDenyRulesAreListedInOneConflict() {
        AclRule denySsh = r("a3", 800, "ret", "10.0.9.0/24", "any", "tcp", "22");
        ConflictReport report = detectDeleting(List.of(DENY_ALL_TO_WEB, ALLOW_MGMT_TO_WEB, denySsh),
                List.of(ALLOW_MGMT_TO_WEB), MGMT_SSH);
        assertEquals(1, report.conflicts().size(), report.conflicts().toString());
        String description = report.conflicts().get(0).description();
        assertTrue(description.contains("#a1, #a3"), description);
    }

    @Test
    void deletedRulesAreNotComparedWithCandidates() {
        // a2 silinirken aynı değişiklikte a2'nin gölgeleyeceği bir aday ekleniyor; a2 ağda
        // kalmayacağı için gölgeleme raporlanmamalı.
        AclRule candidate = r("c1", 1500, "ret", "10.0.9.0/24", "10.0.1.10/32", "tcp", "80");
        ConflictReport report = detector.detect(new ConflictContext(List.of(ALLOW_MGMT_TO_WEB),
                List.of(candidate), List.of(), List.of(ALLOW_MGMT_TO_WEB)));
        assertTrue(report.isEmpty(), report.conflicts().toString());
    }

    @Test
    void remainingAndResultingRulesExcludeDeletedOnes() {
        AclRule candidate = r("c1", 1500, "ret", "10.0.3.0/24", "any", "any", "any");
        ConflictContext context = new ConflictContext(List.of(DEFAULT_ALLOW, DENY_ALL_TO_WEB, ALLOW_MGMT_TO_WEB),
                List.of(candidate), List.of(), List.of(ALLOW_MGMT_TO_WEB));
        assertEquals(List.of(DEFAULT_ALLOW, DENY_ALL_TO_WEB), context.remainingActiveRules());
        assertEquals(List.of(DENY_ALL_TO_WEB, candidate), context.resultingRules());
    }

    @Test
    void deletedRuleMustBeAnActiveRule() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> new ConflictContext(
                List.of(DENY_ALL_TO_WEB), List.of(), List.of(), List.of(ALLOW_MGMT_TO_WEB)));
        assertTrue(e.getMessage().contains("a2"), e.getMessage());
    }

    @Test
    void deletedRuleMustMatchTheActiveRuleExactlyNotJustByIdentity() {
        // Codex incelemesinde bulunan açık: kimliği aynı ama önceliği eski bir kopya, açığa çıkacak
        // ret kuralını (öncelik 1000) gizleyebilirdi.
        AclRule staleCopy = r("a2", 500, "izin", "10.0.9.0/24", "10.0.1.10/32", "any", "any");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> new ConflictContext(
                List.of(DENY_ALL_TO_WEB, ALLOW_MGMT_TO_WEB), List.of(), List.of(MGMT_SSH), List.of(staleCopy)));
        assertTrue(e.getMessage().contains("aynı içerikle"), e.getMessage());
    }

    @Test
    void trafficAlreadyDeniedByAHigherRuleIsNotBlamedOnTheDeletion() {
        AclRule highDeny = r("a0", 3000, "ret", "10.0.9.0/24", "10.0.1.10/32", "any", "any");
        ConflictReport report = detectDeleting(List.of(highDeny, ALLOW_MGMT_TO_WEB, DENY_ALL_TO_WEB),
                List.of(ALLOW_MGMT_TO_WEB), MGMT_SSH);
        assertTrue(report.isEmpty(), report.conflicts().toString());
    }

    @Test
    void activeRuleIdentitiesMustBeUnique() {
        // Codex ikinci incelemesi: aynı kimlikli iki izin kuralından biri silinince kimlikle ayıklama
        // ikisini birden çıkarıyor ve açığa çıkan ret kuralı gözden kaçıyordu.
        AclRule highAllow = r("x", 300, "izin", "10.0.9.0/24", "10.0.1.10/32", "any", "any");
        AclRule lowAllow = r("x", 100, "izin", "10.0.9.0/24", "10.0.1.10/32", "any", "any");
        AclRule deny = r("y", 200, "ret", "any", "10.0.1.10/32", "any", "any");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> new ConflictContext(
                List.of(highAllow, lowAllow, deny), List.of(), List.of(MGMT_SSH), List.of(lowAllow)));
        assertTrue(e.getMessage().contains("yinelenen"), e.getMessage());
    }

    @Test
    void defaultPolicyCannotBeDeleted() {
        assertThrows(IllegalArgumentException.class, () -> new ConflictContext(
                List.of(DEFAULT_ALLOW), List.of(), List.of(), List.of(DEFAULT_ALLOW)));
    }
}
