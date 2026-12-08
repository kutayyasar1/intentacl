package com.intentacl.conflict;

import com.intentacl.rule.AclRule;
import com.intentacl.rule.Action;
import com.intentacl.rule.IpPrefix;
import com.intentacl.rule.PortRange;
import com.intentacl.rule.Protocol;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SRS NFR-PER-01: 500 aktif kurala karşı 10 aday kural için çakışma denetimi 1 saniyeden kısa sürmeli.
 */
class ConflictPerformanceTest {

    @Test
    void fiveHundredActiveAndTenCandidatesUnderOneSecond() {
        Random random = new Random(7);
        List<AclRule> active = new ArrayList<>();
        for (int i = 0; i < 500; i++) {
            active.add(randomRule("a" + i, random));
        }
        List<AclRule> candidates = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            candidates.add(randomRule("c" + i, random));
        }
        ConflictDetector detector = ConflictDetector.withDefaults();
        ConflictContext context = ConflictContext.of(active, candidates);

        detector.detect(context); // ısınma (JIT)
        long start = System.nanoTime();
        detector.detect(context);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        assertTrue(elapsedMs < 1000, "Çakışma denetimi " + elapsedMs + " ms sürdü (hedef < 1000 ms)");
    }

    private static AclRule randomRule(String id, Random random) {
        Protocol proto = Protocol.values()[random.nextInt(Protocol.values().length)];
        PortRange port = proto.hasPorts() && random.nextBoolean()
                ? PortRange.parse(Integer.toString(1 + random.nextInt(65535)))
                : PortRange.ANY;
        return new AclRule(id, 2 + random.nextInt(65000), random.nextBoolean() ? Action.ALLOW : Action.DENY,
                prefix(random, 16 + random.nextInt(9)), prefix(random, 20 + random.nextInt(13)), proto, port);
    }

    private static IpPrefix prefix(Random random, int len) {
        long address = (10L << 24) | (random.nextLong() & 0x00FF_FFFFL);
        long mask = (0xFFFF_FFFFL << (32 - len)) & 0xFFFF_FFFFL;
        long first = address & mask;
        return new IpPrefix(first, first | (~mask & 0xFFFF_FFFFL), len);
    }
}
