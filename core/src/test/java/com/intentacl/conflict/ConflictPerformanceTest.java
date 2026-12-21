package com.intentacl.conflict;

import com.intentacl.rule.AclRule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SRS NFR-PER-01: çakışma denetimi, 500 aktif kurala karşı 10 aday kural için 1 saniyeden kısa sürmelidir.
 *
 * <p>Kurallar sabit tohumla üretilir (her koşuda aynı küme); öncelikler, alt ağlar, hostlar ve portlar
 * birbirleriyle bolca kesişecek biçimde seçilir, böylece denetleyici çiftlerin çoğunda gerçekten iş yapar.
 * Isınmadan sonra 20 ölçümün en kötüsü eşikle karşılaştırılır; ortanca ve en kötü süre çıktıya yazılır.
 */
class ConflictPerformanceTest {

    private static final int ACTIVE = 500;
    private static final int CANDIDATES = 10;
    private static final long LIMIT_MS = 1000;

    private static final String[] NETS = {"10.0.3.0/24", "10.0.4.0/24", "10.0.5.0/24", "10.0.9.0/24", "10.0.1.0/24",
            "10.0.2.0/24", "10.0.0.0/16", "any"};
    private static final String[] HOSTS = {"10.0.1.10/32", "10.0.1.20/32", "10.0.1.30/32", "10.0.2.10/32",
            "10.0.2.20/32", "10.0.0.254/32", "10.0.1.0/24", "any"};
    private static final String[] PORTS = {"22", "25", "53", "80", "443", "3306", "3389", "8000-8100", "any"};

    private static AclRule random(Random rnd, String id, int priority) {
        String proto = switch (rnd.nextInt(5)) {
            case 0 -> "any";
            case 1 -> "icmp";
            case 2 -> "udp";
            default -> "tcp";
        };
        String port = proto.equals("any") || proto.equals("icmp") ? "any" : PORTS[rnd.nextInt(PORTS.length)];
        return AclRule.of(id, priority, rnd.nextBoolean() ? "ret" : "izin", NETS[rnd.nextInt(NETS.length)],
                HOSTS[rnd.nextInt(HOSTS.length)], proto, port);
    }

    @Test
    @DisplayName("NFR-PER-01: 500 aktif kurala karşı 10 aday kural 1 saniyenin altında denetlenir")
    void fiveHundredActiveRulesAndTenCandidatesWithinOneSecond() {
        Random rnd = new Random(20261221);
        List<AclRule> active = new ArrayList<>();
        active.add(AclRule.of("default", 1, "izin", "any", "any", "any", "any"));
        for (int i = 1; i < ACTIVE; i++) {
            active.add(random(rnd, "a" + i, 2 + rnd.nextInt(3000)));
        }
        List<AclRule> candidates = new ArrayList<>();
        for (int i = 0; i < CANDIDATES; i++) {
            candidates.add(random(rnd, "c" + i, 2 + rnd.nextInt(3000)));
        }
        List<ProtectedFlow> flows = List.of(
                ProtectedFlow.of("p1", "Yönetimden sunuculara SSH", "10.0.9.0/24", "10.0.1.0/24", "tcp", "22"),
                ProtectedFlow.of("p2", "Yönetimden veritabanına SSH", "10.0.9.0/24", "10.0.2.20/32", "tcp", "22"),
                ProtectedFlow.of("p3", "Çalışanlardan e-postaya", "10.0.4.0/24", "10.0.1.30/32", "tcp", "25"));
        ConflictContext context = new ConflictContext(active, candidates, flows);
        ConflictDetector detector = ConflictDetector.withDefaults();

        for (int i = 0; i < 5; i++) {
            detector.detect(context);
        }
        long[] ms = new long[20];
        int conflicts = 0;
        for (int i = 0; i < ms.length; i++) {
            long start = System.nanoTime();
            conflicts = detector.detect(context).conflicts().size();
            ms[i] = (System.nanoTime() - start) / 1_000_000;
        }
        Arrays.sort(ms);
        System.out.printf("NFR-PER-01: %d aktif, %d aday kural, %d çakışma; ortanca %d ms, en kötü %d ms (eşik %d ms)%n",
                ACTIVE, CANDIDATES, conflicts, ms[ms.length / 2], ms[ms.length - 1], LIMIT_MS);
        assertTrue(conflicts > 0, "üretilen kümede çakışma bulunmalı; yoksa ölçüm boş iş ölçer");
        assertTrue(ms[ms.length - 1] < LIMIT_MS, "en kötü süre " + ms[ms.length - 1] + " ms");
    }
}
