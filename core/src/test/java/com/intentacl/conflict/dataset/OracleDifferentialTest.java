package com.intentacl.conflict.dataset;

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
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Fark testi: rastgele kural çiftlerinde çakışma denetleyicisi ile bağımsız doğrulayıcı
 * ({@link SemanticOracle}) aynı sonucu vermeli.
 *
 * <p>Kurallar küçük bir önek, port ve öncelik havuzundan seçilir; böylece kesişim, kapsama, aynı
 * öncelik, bitişik port aralıkları ve "any" protokolü gibi sınır durumları sık sık oluşur.
 * Yalnızca iki kurallı vakalar (bir aktif + bir aday veya iki aday) üretilir: iki kural için
 * SRS tanımları ile çift bazlı algoritma birebir örtüşmelidir. Üç ve daha fazla kuralda bilinen
 * farklar için README'deki "Çakışma denetleyicisi: SDD 5.5'e göre farklar" bölümüne bakın.
 */
class OracleDifferentialTest {

    private static final long SEED = 20261208L;
    private static final int ROUNDS = 3000;
    private static final int MIN_PER_TYPE = 30;

    private static final String[] PREFIXES = {
            "any", "10.0.0.0/8", "10.0.0.0/16", "10.0.0.0/24", "10.0.0.0/25", "10.0.0.128/25",
            "10.0.0.0/26", "10.0.0.64/26", "10.0.0.10/32", "10.0.1.0/24"};
    private static final String[] PORTS = {"any", "80", "443", "80-443", "1-1024", "90-100", "80-89", "65535", "1"};
    private static final int[] PRIORITIES = {100, 200, 300};

    private final ConflictDetector detector = ConflictDetector.withDefaults();

    @Test
    void detectorAgreesWithOracleOnRandomRulePairs() {
        Random random = new Random(SEED);
        List<String> mismatches = new ArrayList<>();
        int mismatchCount = 0;
        Map<ConflictType, Integer> perType = new EnumMap<>(ConflictType.class);
        int noConflict = 0;
        for (int i = 0; i < ROUNDS; i++) {
            ConflictContext context = randomPair(random);
            List<ExpectedConflict> actual = detector.detect(context).conflicts().stream()
                    .map(ExpectedConflict::of).sorted().toList();
            List<ExpectedConflict> expected = SemanticOracle.expectedFor(context);
            expected.forEach(e -> perType.merge(e.type(), 1, Integer::sum));
            if (expected.isEmpty()) {
                noConflict++;
            }
            if (actual.equals(expected)) {
                continue;
            }
            mismatchCount++;
            if (mismatches.size() < 20) {
                mismatches.add("#" + i + " denetleyici " + actual + ", doğrulayıcı " + expected
                        + "\n    aktif: " + context.activeRules().stream().map(AclRule::describe).toList()
                        + "\n    aday : " + context.candidateRules().stream().map(AclRule::describe).toList()
                        + "\n    korunan: " + context.protectedFlows());
            }
        }
        System.out.println("Fark testi: " + ROUNDS + " rastgele vaka, uyuşmazlık: " + mismatchCount
                + ", çakışmasız: " + noConflict + ", tür bazında: " + perType);
        assertEquals(List.of(), mismatches, mismatchCount + " vakada uyuşmazlık:\n" + String.join("\n", mismatches));
        // Testin anlamlı olması için her türden yeterince vaka oluşmalı
        for (ConflictType t : ConflictType.values()) {
            assertTrue(perType.getOrDefault(t, 0) >= MIN_PER_TYPE,
                    t + " rastgele vakalarda yeterince oluşmadı: " + perType);
        }
    }

    private static ConflictContext randomPair(Random random) {
        AclRule first = randomRule("r1", random);
        AclRule second = randomRule("r2", random);
        List<ProtectedFlow> flows = new ArrayList<>();
        if (random.nextInt(3) == 0) {
            Protocol p = randomProtocol(random);
            flows.add(new ProtectedFlow("pf", "korunan", prefix(random), prefix(random), p,
                    p.hasPorts() ? port(random) : PortRange.ANY));
        }
        return random.nextBoolean()
                ? new ConflictContext(List.of(first), List.of(second), flows)
                : new ConflictContext(List.of(), List.of(first, second), flows);
    }

    private static AclRule randomRule(String id, Random random) {
        Protocol p = randomProtocol(random);
        return new AclRule(id, PRIORITIES[random.nextInt(PRIORITIES.length)],
                random.nextBoolean() ? Action.ALLOW : Action.DENY,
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
