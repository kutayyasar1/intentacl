package com.intentacl.conflict.dataset;

import com.intentacl.conflict.Conflict;
import com.intentacl.conflict.ConflictContext;
import com.intentacl.conflict.ConflictDetector;
import com.intentacl.conflict.ConflictType;
import com.intentacl.conflict.ProtectedFlow;
import com.intentacl.rule.AclRule;
import com.intentacl.rule.Action;
import com.intentacl.rule.IpPrefix;
import com.intentacl.rule.PortRange;
import com.intentacl.rule.Protocol;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Silme niyetleri için fark testi: denetleyicinin silme etkisi denetimi, bağımsız doğrulayıcının
 * ({@link SemanticOracle#flowsBlockedByDeletion}) bulduğu hiçbir korunan akış ihlalini
 * kaçırmamalı.
 *
 * <p>Denetim bilinçli olarak tutucu olduğu için (bkz. {@code DeletionImpactCheck}) ters yön
 * beklenmez: doğrulayıcının ihlal görmediği bir vakada denetleyici ihlal raporlayabilir. Bu
 * "fazladan uyarıların" oranı ölçülür ve yazdırılır; test yalnızca kaçırılan ihlal olmamasını ve
 * fazladan uyarı oranının makul kalmasını şart koşar.
 *
 * <p>Vakalarda yalnızca silme vardır (aday kural eklenmez); aday ret kurallarının ihlalleri ayrı
 * bir denetimle ({@code ProtectedFlowCheck}) ve {@link OracleDifferentialTest} ile sınanır.
 */
class DeletionOracleDifferentialTest {

    private static final long SEED = 20261217L;
    private static final int ROUNDS = 3000;
    /** Testin anlamlı olması için doğrulayıcının ihlal bulduğu en az vaka sayısı. */
    private static final int MIN_VIOLATIONS = 300;
    /** Fazladan uyarıların ihlalli vakalara oranı için üst sınır. Ölçülen: 0 / 382. */
    private static final double MAX_EXTRA_RATIO = 0.05;

    private static final String[] PREFIXES = {
            "any", "10.0.0.0/8", "10.0.0.0/24", "10.0.0.0/25", "10.0.0.128/25", "10.0.0.10/32", "10.0.1.0/24"};
    private static final String[] PORTS = {"any", "22", "80", "443", "1-1024", "20-30"};
    private static final int[] PRIORITIES = {100, 200, 300, 400};

    private final ConflictDetector detector = ConflictDetector.withDefaults();

    @Test
    void detectorNeverMissesAFlowBlockedByDeletion() {
        Random random = new Random(SEED);
        List<String> misses = new ArrayList<>();
        int violations = 0;
        int extra = 0;
        for (int i = 0; i < ROUNDS; i++) {
            ConflictContext context = randomDeletion(random);
            List<String> expected = SemanticOracle.flowsBlockedByDeletion(context);
            List<String> reported = detector.detect(context).conflicts().stream()
                    .filter(c -> c.type() == ConflictType.PROTECTED_FLOW_VIOLATION)
                    .map(Conflict::otherId).distinct().sorted().toList();
            if (!expected.isEmpty()) {
                violations++;
            }
            if (!reported.containsAll(expected)) {
                if (misses.size() < 20) {
                    misses.add("#" + i + " doğrulayıcı " + expected + ", denetleyici " + reported
                            + "\n    aktif : " + context.activeRules().stream().map(AclRule::describe).toList()
                            + "\n    silinen: " + context.deletedRules().stream().map(AclRule::id).toList()
                            + "\n    korunan: " + context.protectedFlows());
                }
            } else if (!expected.containsAll(reported)) {
                extra++;
            }
        }
        System.out.println("Silme fark testi: " + ROUNDS + " rastgele vaka, ihlalli: " + violations
                + ", kaçırılan: " + misses.size() + ", fazladan uyarı: " + extra);
        assertEquals(List.of(), misses, "Kaçırılan ihlaller:\n" + String.join("\n", misses));
        assertTrue(violations >= MIN_VIOLATIONS, "Rastgele vakalarda yeterince ihlal oluşmadı: " + violations);
        assertTrue(extra <= MAX_EXTRA_RATIO * violations,
                "Fazladan uyarı oranı beklenenden yüksek: " + extra + " / " + violations);
    }

    /** 2–4 aktif kural, bunlardan 1–2 izin kuralı silinir, bir korunan akış. */
    private static ConflictContext randomDeletion(Random random) {
        int n = 2 + random.nextInt(3);
        List<AclRule> active = new ArrayList<>();
        active.add(AclRule.of("default", 1, "izin", "any", "any", "any", "any"));
        for (int k = 0; k < n; k++) {
            active.add(randomRule("a" + (k + 1), random));
        }
        List<AclRule> allows = active.stream()
                .filter(r -> !r.isDefaultPolicy() && r.action() == Action.ALLOW).toList();
        List<AclRule> deleted = new ArrayList<>();
        if (allows.isEmpty()) {
            AclRule forced = new AclRule("a" + (n + 1), PRIORITIES[PRIORITIES.length - 1], Action.ALLOW,
                    prefix(random), prefix(random), Protocol.ANY, PortRange.ANY);
            active.add(forced);
            deleted.add(forced);
        } else {
            deleted.add(allows.get(random.nextInt(allows.size())));
            if (allows.size() > 1 && random.nextBoolean()) {
                AclRule second = allows.get(random.nextInt(allows.size()));
                if (!deleted.contains(second)) {
                    deleted.add(second);
                }
            }
        }
        Protocol p = randomProtocol(random);
        ProtectedFlow flow = new ProtectedFlow("pf", "korunan", prefix(random), prefix(random), p,
                p.hasPorts() ? port(random) : PortRange.ANY);
        return new ConflictContext(active, List.of(), List.of(flow), deleted);
    }

    private static AclRule randomRule(String id, Random random) {
        Protocol p = randomProtocol(random);
        return new AclRule(id, PRIORITIES[random.nextInt(PRIORITIES.length)],
                random.nextInt(5) < 3 ? Action.DENY : Action.ALLOW,
                prefix(random), prefix(random), p, p.hasPorts() ? port(random) : PortRange.ANY);
    }

    private static Protocol randomProtocol(Random random) {
        return Protocol.values()[random.nextInt(Protocol.values().length)];
    }

    private static IpPrefix prefix(Random random) {
        return IpPrefix.parse(PREFIXES[random.nextInt(PREFIXES.length)]);
    }

    private static PortRange port(Random random) {
        return PortRange.parse(PORTS[random.nextInt(PORTS.length)]);
    }
}
