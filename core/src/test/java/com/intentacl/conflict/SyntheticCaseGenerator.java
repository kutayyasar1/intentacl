package com.intentacl.conflict;

import com.intentacl.rule.AclRule;
import com.intentacl.rule.Action;
import com.intentacl.rule.IpPrefix;
import com.intentacl.rule.PortRange;
import com.intentacl.rule.Protocol;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Çakışma denetleyicisi için sentetik test vakası üreticisi (SRS NFR-REL-02, FR-47).
 *
 * <p>Vakalar kurgu yoluyla üretilir: her vakanın beklenen türü, kuralların nasıl kurulduğundan
 * gelir (ör. gölgeleme için aday kural, mevcut kuralın tam alt kümesi olarak türetilir ve daha
 * düşük öncelik ile ters eylem verilir). Etiketler çakışma denetleyicisinin kendisiyle
 * üretilmez; böylece test, denetleyiciden bağımsız bir doğruluk kaynağına dayanır.
 */
public final class SyntheticCaseGenerator {

    /**
     * @param name     vaka adı
     * @param expected beklenen çakışma türü; {@code null} ise hiç çakışma beklenmez
     */
    public record Case(String name, ConflictType expected, List<AclRule> active, AclRule candidate,
                List<ProtectedFlow> protectedFlows) {

        public ConflictContext context() {
            return new ConflictContext(active, List.of(candidate), protectedFlows);
        }
    }

    private final Random random;

    public SyntheticCaseGenerator(long seed) {
        this.random = new Random(seed);
    }

    /** Her çakışma türünden ve iki çakışmasız gruptan {@code perType} vaka üretir. */
    public List<Case> generate(int perType) {
        List<Case> cases = new ArrayList<>();
        for (int i = 0; i < perType; i++) {
            cases.add(shadowing(i));
            cases.add(redundancy(i));
            cases.add(generalization(i));
            cases.add(correlation(i));
            cases.add(directContradiction(i));
            cases.add(protectedFlowViolation(i));
            cases.add(disjoint(i));
            cases.add(sameActionPartialOverlap(i));
        }
        return cases;
    }

    // ---------------------------------------------------------------- vaka türleri

    private Case shadowing(int i) {
        Space outer = randomSpace();
        Space inner = subSpace(outer);
        Action a = randomAction();
        if (i % 2 == 0) {
            // Aday, mevcut kuralın içinde ve daha düşük öncelikte: aday gölgelenir
            int p = priorityBetween(1000, 60000);
            AclRule active = outer.rule("a", p, a);
            AclRule cand = inner.rule("c", p - 1 - random.nextInt(500), opposite(a));
            return new Case("shadowing-" + i, ConflictType.SHADOWING, List.of(active), cand, List.of());
        }
        // Aday, mevcut kuralı kapsıyor ve daha yüksek öncelikte: mevcut kural gölgelenir
        int p = priorityBetween(1000, 60000);
        AclRule active = inner.rule("a", p, a);
        AclRule cand = outer.rule("c", p + 1 + random.nextInt(500), opposite(a));
        return new Case("shadowing-" + i, ConflictType.SHADOWING, List.of(active), cand, List.of());
    }

    private Case redundancy(int i) {
        Space outer = randomSpace();
        Space inner = subSpace(outer);
        Action a = randomAction();
        int p = priorityBetween(1000, 60000);
        AclRule active;
        AclRule cand;
        switch (i % 3) {
            case 0 -> { // aday, kapsayan yüksek öncelikli kuralın altında
                active = outer.rule("a", p, a);
                cand = inner.rule("c", p - 1 - random.nextInt(500), a);
            }
            case 1 -> { // aday, düşük öncelikli kapsayan kuralın içinde (arada başka kural yok)
                active = outer.rule("a", p, a);
                cand = inner.rule("c", p + 1 + random.nextInt(500), a);
            }
            default -> { // aynı öncelik, biri diğerini kapsıyor
                active = outer.rule("a", p, a);
                cand = inner.rule("c", p, a);
            }
        }
        return new Case("redundancy-" + i, ConflictType.REDUNDANCY, List.of(active), cand, List.of());
    }

    private Case generalization(int i) {
        Space outer = randomSpace();
        Space inner = subSpace(outer);
        Action a = randomAction();
        int p = priorityBetween(1000, 60000);
        if (i % 2 == 0) {
            // Aday, mevcut kuralın içinde ve daha yüksek öncelikte (bilinçli istisna)
            AclRule active = outer.rule("a", p, a);
            AclRule cand = inner.rule("c", p + 1 + random.nextInt(500), opposite(a));
            return new Case("generalization-" + i, ConflictType.GENERALIZATION, List.of(active), cand, List.of());
        }
        // Mevcut kural, adayın içinde ve daha yüksek öncelikte
        AclRule active = inner.rule("a", p, a);
        AclRule cand = outer.rule("c", p - 1 - random.nextInt(500), opposite(a));
        return new Case("generalization-" + i, ConflictType.GENERALIZATION, List.of(active), cand, List.of());
    }

    private Case correlation(int i) {
        Space[] pair = crossingSpaces();
        Action a = randomAction();
        int p = priorityBetween(1000, 60000);
        int q = random.nextBoolean() ? p + 1 + random.nextInt(500) : p - 1 - random.nextInt(500);
        AclRule active = pair[0].rule("a", p, a);
        AclRule cand = pair[1].rule("c", q, opposite(a));
        return new Case("correlation-" + i, ConflictType.CORRELATION, List.of(active), cand, List.of());
    }

    private Case directContradiction(int i) {
        Action a = randomAction();
        int p = priorityBetween(1000, 60000);
        Space s1;
        Space s2;
        switch (i % 3) {
            case 0 -> { // aynı eşleşme alanı
                s1 = randomSpace();
                s2 = s1;
            }
            case 1 -> { // biri diğerini kapsıyor
                s1 = randomSpace();
                s2 = subSpace(s1);
            }
            default -> { // kısmi kesişim
                Space[] pair = crossingSpaces();
                s1 = pair[0];
                s2 = pair[1];
            }
        }
        AclRule active = s1.rule("a", p, a);
        AclRule cand = s2.rule("c", p, opposite(a));
        return new Case("direct-contradiction-" + i, ConflictType.DIRECT_CONTRADICTION, List.of(active), cand, List.of());
    }

    private Case protectedFlowViolation(int i) {
        Space flowSpace = randomSpace();
        ProtectedFlow flow = new ProtectedFlow("pf", "korunan-" + i, flowSpace.src, flowSpace.dst,
                flowSpace.protocol, flowSpace.port);
        // Ret kuralı akışı kapsıyor ya da akışın bir parçasını engelliyor
        Space denySpace = i % 2 == 0 ? superSpace(flowSpace) : subSpace(flowSpace);
        AclRule cand = denySpace.rule("c", priorityBetween(2, 65533), Action.DENY);
        return new Case("protected-flow-" + i, ConflictType.PROTECTED_FLOW_VIOLATION, List.of(), cand, List.of(flow));
    }

    private Case disjoint(int i) {
        Space s1 = randomSpace();
        Space s2 = new Space(s1.src, disjointPrefix(s1.dst), s1.protocol, s1.port);
        AclRule active = s1.rule("a", priorityBetween(2, 65533), randomAction());
        AclRule cand = s2.rule("c", priorityBetween(2, 65533), randomAction());
        // Ayrık bir ret kuralı ile ayrık bir korunan akış da çakışma üretmemeli
        ProtectedFlow flow = new ProtectedFlow("pf", "ayrik-" + i, s1.src, s1.dst, s1.protocol, s1.port);
        return new Case("disjoint-" + i, null, List.of(active), cand,
                cand.action() == Action.DENY ? List.of(flow) : List.of());
    }

    private Case sameActionPartialOverlap(int i) {
        Space[] pair = crossingSpaces();
        Action a = randomAction();
        int p = priorityBetween(1000, 60000);
        AclRule active = pair[0].rule("a", p, a);
        AclRule cand = pair[1].rule("c", p + (random.nextBoolean() ? 1 : -1) * (1 + random.nextInt(500)), a);
        return new Case("same-action-overlap-" + i, null, List.of(active), cand, List.of());
    }

    // ---------------------------------------------------------------- eşleşme alanı yardımcıları

    /** Bir kuralın eşleşme alanı (yalnızca test üretimi için). */
    record Space(IpPrefix src, IpPrefix dst, Protocol protocol, PortRange port) {
        AclRule rule(String id, int priority, Action action) {
            return new AclRule(id, priority, action, src, dst, protocol, port);
        }
    }

    private Space randomSpace() {
        Protocol proto = randomProtocol();
        return new Space(randomPrefix(8, 24), randomPrefix(16, 30), proto,
                proto.hasPorts() ? randomPortRange() : PortRange.ANY);
    }

    /** Verilen alanın tamamen içinde kalan, ondan farklı bir alan. */
    private Space subSpace(Space s) {
        while (true) {
            IpPrefix src = random.nextBoolean() ? childPrefix(s.src) : s.src;
            IpPrefix dst = random.nextBoolean() ? childPrefix(s.dst) : s.dst;
            Protocol proto = s.protocol;
            PortRange port = s.port;
            if (s.protocol == Protocol.ANY && random.nextInt(3) == 0) {
                proto = randomOf(Protocol.TCP, Protocol.UDP, Protocol.ICMP);
                port = proto.hasPorts() ? randomPortRange() : PortRange.ANY;
            } else if (s.protocol.hasPorts() && random.nextBoolean()) {
                port = subRange(s.port);
            }
            Space sub = new Space(src, dst, proto, port);
            if (!sub.equals(s)) {
                return sub;
            }
        }
    }

    /** Verilen alanı tamamen kapsayan, ondan farklı bir alan. */
    private Space superSpace(Space s) {
        IpPrefix src = s.src.length() > 0 ? parentPrefix(s.src) : s.src;
        IpPrefix dst = random.nextBoolean() ? IpPrefix.ANY : parentPrefix(s.dst);
        Protocol proto = random.nextBoolean() ? Protocol.ANY : s.protocol;
        return new Space(src, dst, proto, PortRange.ANY);
    }

    /**
     * Kısmen kesişen, birbirini kapsamayan iki alan: birincinin kaynağı geniş, hedefi dar;
     * ikincinin kaynağı dar, hedefi geniş.
     */
    private Space[] crossingSpaces() {
        Protocol proto = randomProtocol();
        PortRange port = proto.hasPorts() ? randomPortRange() : PortRange.ANY;
        IpPrefix wideSrc = randomPrefix(8, 24);
        IpPrefix wideDst = randomPrefix(16, 28);
        Space first = new Space(wideSrc, childPrefix(wideDst), proto, port);
        Space second = new Space(childPrefix(wideSrc), wideDst, proto, port);
        return new Space[]{first, second};
    }

    // ---------------------------------------------------------------- adres ve port yardımcıları

    private IpPrefix randomPrefix(int minLen, int maxLen) {
        int len = minLen + random.nextInt(maxLen - minLen + 1);
        long base = 10L << 24; // 10.0.0.0/8 içinde kal
        long address = base | (random.nextLong() & 0x00FF_FFFFL);
        long mask = len == 0 ? 0 : (0xFFFF_FFFFL << (32 - len)) & 0xFFFF_FFFFL;
        long first = address & mask;
        return new IpPrefix(first, first | (~mask & 0xFFFF_FFFFL), len);
    }

    /** Verilen önekin içinde kalan, daha uzun (1–8 bit) bir önek. */
    private IpPrefix childPrefix(IpPrefix parent) {
        if (parent.length() == 32) {
            return parent;
        }
        int extra = 1 + random.nextInt(Math.min(8, 32 - parent.length()));
        int len = parent.length() + extra;
        long size = parent.last() - parent.first() + 1;
        long childSize = 1L << (32 - len);
        long offset = (Math.floorMod(random.nextLong(), size / childSize)) * childSize;
        long first = parent.first() + offset;
        return new IpPrefix(first, first + childSize - 1, len);
    }

    /** Verilen öneki kapsayan, daha kısa (1–4 bit) bir önek. */
    private IpPrefix parentPrefix(IpPrefix child) {
        int len = Math.max(0, child.length() - 1 - random.nextInt(4));
        long mask = len == 0 ? 0 : (0xFFFF_FFFFL << (32 - len)) & 0xFFFF_FFFFL;
        long first = child.first() & mask;
        return new IpPrefix(first, first | (~mask & 0xFFFF_FFFFL), len);
    }

    /** Verilen önekle kesişmeyen, aynı uzunlukta bir önek. */
    private IpPrefix disjointPrefix(IpPrefix p) {
        long size = p.last() - p.first() + 1;
        long first = p.first() ^ size; // bir üst biti çevir: komşu blok
        return new IpPrefix(first, first + size - 1, p.length());
    }

    private PortRange randomPortRange() {
        return switch (random.nextInt(3)) {
            case 0 -> PortRange.ANY;
            case 1 -> {
                int p = 1 + random.nextInt(65535);
                yield new PortRange(p, p);
            }
            default -> {
                int from = 1 + random.nextInt(60000);
                yield new PortRange(from, Math.min(65535, from + 1 + random.nextInt(5000)));
            }
        };
    }

    private PortRange subRange(PortRange r) {
        int from = r.from() + random.nextInt(r.to() - r.from() + 1);
        int to = from + random.nextInt(r.to() - from + 1);
        return new PortRange(from, to);
    }

    private Protocol randomProtocol() {
        return randomOf(Protocol.TCP, Protocol.TCP, Protocol.UDP, Protocol.ICMP, Protocol.ANY);
    }

    private Action randomAction() {
        return random.nextBoolean() ? Action.ALLOW : Action.DENY;
    }

    private static Action opposite(Action a) {
        return a == Action.ALLOW ? Action.DENY : Action.ALLOW;
    }

    private int priorityBetween(int min, int max) {
        return min + random.nextInt(max - min + 1);
    }

    @SafeVarargs
    private <T> T randomOf(T... values) {
        return values[random.nextInt(values.length)];
    }
}
