package com.intentacl.conflict.dataset;

import com.intentacl.conflict.ConflictContext;
import com.intentacl.conflict.ConflictType;
import com.intentacl.conflict.ProtectedFlow;
import com.intentacl.rule.AclRule;
import com.intentacl.rule.Action;
import com.intentacl.rule.IpPrefix;
import com.intentacl.rule.PortRange;
import com.intentacl.rule.Protocol;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.TreeSet;

/**
 * Çakışma denetleyicisinden bağımsız doğrulayıcı (test kâhini).
 *
 * <p>Denetleyici, eşleşme alanlarını aralık karşılaştırmasıyla ({@code MatchSpace.covers},
 * {@code intersects}) inceler. Bu sınıf o kodu hiç kullanmaz. Bunun yerine vakadaki kuralların
 * sınırlarından sonlu bir "paket evreni" kurar ve her kuralın eşleştiği paketleri tek tek
 * hesaplar. Her boyut, kuralların sınırlarında temel aralıklara bölünür; bir aralıktaki bütün
 * adresler bütün kurallar için aynı davrandığından her aralıktan bir temsilci yeterlidir.
 * Sonuç bu nedenle kesindir; örnekleme değildir.
 *
 * <p>Türler SRS Çizelge 2.9'daki tanımlarla belirlenir (Ry yüksek, Rd düşük öncelikli kural):
 * <ul>
 *   <li>kesişim yok → çakışma yok</li>
 *   <li>aynı öncelik, farklı eylem → doğrudan çelişki; aynı eylem ve biri diğerini kapsıyor → gereksizlik</li>
 *   <li>Rd'nin paketlerinin tamamı Ry'de → farklı eylemse gölgeleme (Rd hiç uygulanmaz), aynıysa gereksizlik</li>
 *   <li>Ry'nin paketlerinin tamamı Rd'de → farklı eylemse genelleme; aynı eylemse Ry ancak
 *       <b>kaldırıldığında hiçbir paketin kararı değişmiyorsa</b> gereksizdir (davranışsal tanım)</li>
 *   <li>kısmi kesişim ve farklı eylem → korelasyon</li>
 *   <li>aday ret kuralı korunan akışın en az bir paketini kapsıyor → korunan akış ihlali</li>
 * </ul>
 * Denetleyici gibi her aday kuralı aktif kurallarla ve diğer adaylarla karşılaştırır; iki aday
 * arasında kimliği alfabetik olarak önce geleni "aday" sayar; varsayılan politika kuralını
 * (öncelik 1) dışarıda bırakır.
 *
 * <p>Gereksizlik, SRS'teki "kaldırılması davranışı değiştirmez" tanımının aday kurallar için
 * karşılığıyla hesaplanır: kuralın ağa eklenmesi (veya ağdan çıkarılması) hiçbir paketin kararını
 * değiştirmiyorsa kural gereksizdir. Aynı öncelikte farklı eylemli iki kuralın eşleştiği paketin
 * kararı "belirsiz" sayılır.
 */
public final class SemanticOracle {

    private enum Proto { TCP, UDP, ICMP, OTHER }

    private static final long ADDRESS_END = 1L << 32;
    private static final int PORT_END = PortRange.MAX_PORT + 1;

    /** Karar kodları. */
    private static final int NO_MATCH = 0;
    private static final int ALLOW = 1;
    private static final int DENY = 2;
    private static final int AMBIGUOUS = 3;

    private final List<AclRule> rules;          // aktif + aday, varsayılan politika hariç
    private final long[] srcPoints;
    private final long[] dstPoints;
    private final int[] portPoints;
    private final int packetCount;

    private SemanticOracle(List<AclRule> rules, List<ProtectedFlow> flows) {
        this.rules = rules;
        TreeSet<Long> src = new TreeSet<>(List.of(0L));
        TreeSet<Long> dst = new TreeSet<>(List.of(0L));
        TreeSet<Integer> port = new TreeSet<>(List.of(PortRange.MIN_PORT));
        for (AclRule r : rules) {
            addBounds(src, r.source());
            addBounds(dst, r.destination());
            addBounds(port, r.destinationPort());
        }
        for (ProtectedFlow f : flows) {
            addBounds(src, f.source());
            addBounds(dst, f.destination());
            addBounds(port, f.destinationPort());
        }
        src.remove(ADDRESS_END);
        dst.remove(ADDRESS_END);
        port.remove(PORT_END);
        this.srcPoints = src.stream().mapToLong(Long::longValue).toArray();
        this.dstPoints = dst.stream().mapToLong(Long::longValue).toArray();
        this.portPoints = port.stream().mapToInt(Integer::intValue).toArray();
        this.packetCount = srcPoints.length * dstPoints.length * Proto.values().length * portPoints.length;
    }

    /** Vaka için beklenen çakışmaları (varsayılan ciddiyetlerle) sıralı olarak döndürür. */
    public static List<ExpectedConflict> expectedFor(ConflictContext context) {
        List<AclRule> active = context.activeRules().stream().filter(r -> !r.isDefaultPolicy()).toList();
        List<AclRule> candidates = context.candidateRules().stream().filter(r -> !r.isDefaultPolicy()).toList();
        List<AclRule> all = new ArrayList<>(active);
        all.addAll(candidates);
        SemanticOracle oracle = new SemanticOracle(all, context.protectedFlows());

        List<ExpectedConflict> result = new ArrayList<>();
        for (int i = 0; i < candidates.size(); i++) {
            AclRule c = candidates.get(i);
            for (AclRule o : active) {
                ConflictType t = oracle.classify(c, o);
                if (t != null) {
                    result.add(ExpectedConflict.withDefaultSeverity(t, c.id(), o.id()));
                }
            }
            for (AclRule o : candidates.subList(i + 1, candidates.size())) {
                ConflictType t = oracle.classify(c, o);
                if (t != null) {
                    // İki aday arasında kimliği alfabetik olarak önce gelen "aday" olarak raporlanır
                    boolean cFirst = c.id().compareTo(o.id()) <= 0;
                    result.add(ExpectedConflict.withDefaultSeverity(t, cFirst ? c.id() : o.id(),
                            cFirst ? o.id() : c.id()));
                }
            }
            if (c.action() == Action.DENY) {
                BitSet sc = oracle.packetsOf(c);
                for (ProtectedFlow f : context.protectedFlows()) {
                    if (sc.intersects(oracle.packetsOf(f))) {
                        result.add(ExpectedConflict.withDefaultSeverity(
                                ConflictType.PROTECTED_FLOW_VIOLATION, c.id(), f.id()));
                    }
                }
            }
        }
        result.sort(null);
        return result;
    }

    /**
     * Silmenin korunan akışlara etkisi, tanımdan: değişiklikten önce ve sonra her paketin kararı
     * hesaplanır; bir korunan akışın en az bir paketi daha "kapalı" bir karara geçiyorsa (izin →
     * belirsiz/ret, belirsiz → ret) o akış silme yüzünden engellenmiş sayılır. Eşleşme olmayan
     * paket varsayılan politika gereği izinli kabul edilir.
     *
     * <p>Denetleyiciden farklı olarak hangi silinen kuralın sorumlu olduğunu değil, yalnızca hangi
     * akışların etkilendiğini döndürür.
     *
     * @return engellenen korunan akışların kimlikleri, alfabetik
     */
    public static List<String> flowsBlockedByDeletion(ConflictContext context) {
        List<AclRule> before = context.activeRules().stream().filter(r -> !r.isDefaultPolicy()).toList();
        List<AclRule> after = context.resultingRules();
        List<AclRule> universe = new ArrayList<>(before);
        universe.addAll(context.candidateRules().stream().filter(r -> !r.isDefaultPolicy()).toList());
        SemanticOracle oracle = new SemanticOracle(universe, context.protectedFlows());
        List<String> blocked = new ArrayList<>();
        for (ProtectedFlow f : context.protectedFlows()) {
            BitSet packets = oracle.packetsOf(f);
            for (int p = packets.nextSetBit(0); p >= 0; p = packets.nextSetBit(p + 1)) {
                if (closedness(oracle.decisionAmong(before, p)) < closedness(oracle.decisionAmong(after, p))) {
                    blocked.add(f.id());
                    break;
                }
            }
        }
        blocked.sort(null);
        return blocked;
    }

    /** Kararın ne kadar "kapalı" olduğu: izin (veya eşleşme yok) 0, belirsiz 1, ret 2. */
    private static int closedness(int decision) {
        return switch (decision) {
            case DENY -> 2;
            case AMBIGUOUS -> 1;
            default -> 0;
        };
    }

    /** Verilen kural kümesinde ilk eşleşme kararı. */
    private int decisionAmong(List<AclRule> set, int packet) {
        int bestPriority = -1;
        int result = NO_MATCH;
        for (AclRule r : set) {
            if (!matches(r.source(), r.destination(), r.protocol(), r.destinationPort(), packet)) {
                continue;
            }
            int code = r.action() == Action.ALLOW ? ALLOW : DENY;
            if (r.priority() > bestPriority) {
                bestPriority = r.priority();
                result = code;
            } else if (r.priority() == bestPriority && result != code) {
                result = AMBIGUOUS;
            }
        }
        return result;
    }

    private ConflictType classify(AclRule a, AclRule b) {
        BitSet sa = packetsOf(a);
        BitSet sb = packetsOf(b);
        if (!sa.intersects(sb)) {
            return null;
        }
        boolean differentAction = a.action() != b.action();
        if (a.priority() == b.priority()) {
            if (differentAction) {
                return ConflictType.DIRECT_CONTRADICTION;
            }
            return (subset(sa, sb) || subset(sb, sa)) ? ConflictType.REDUNDANCY : null;
        }
        AclRule high = a.priority() > b.priority() ? a : b;
        BitSet sh = high == a ? sa : sb;
        BitSet sl = high == a ? sb : sa;
        if (subset(sl, sh)) {
            // Rd'nin her paketini Ry daha önce yakalıyor: Rd hiçbir zaman uygulanmaz
            return differentAction ? ConflictType.SHADOWING : ConflictType.REDUNDANCY;
        }
        if (subset(sh, sl)) {
            if (differentAction) {
                return ConflictType.GENERALIZATION;
            }
            return removalChangesNothing(high, sh) ? ConflictType.REDUNDANCY : null;
        }
        return differentAction ? ConflictType.CORRELATION : null;
    }

    /** Kural kaldırıldığında, kuralın eşleştiği paketlerin hiçbirinde karar değişmiyor mu? */
    private boolean removalChangesNothing(AclRule removed, BitSet packets) {
        for (int p = packets.nextSetBit(0); p >= 0; p = packets.nextSetBit(p + 1)) {
            if (decision(p, null) != decision(p, removed)) {
                return false;
            }
        }
        return true;
    }

    /** İlk eşleşme (en yüksek öncelik) kararı. Aynı öncelikte farklı eylemler "belirsiz" sayılır. */
    private int decision(int packet, AclRule excluded) {
        int bestPriority = -1;
        int result = NO_MATCH;
        for (AclRule r : rules) {
            if (r == excluded || !matches(r.source(), r.destination(), r.protocol(), r.destinationPort(), packet)) {
                continue;
            }
            int code = r.action() == Action.ALLOW ? ALLOW : DENY;
            if (r.priority() > bestPriority) {
                bestPriority = r.priority();
                result = code;
            } else if (r.priority() == bestPriority && result != code) {
                result = AMBIGUOUS;
            }
        }
        return result;
    }

    private BitSet packetsOf(AclRule r) {
        return packetsOf(r.source(), r.destination(), r.protocol(), r.destinationPort());
    }

    private BitSet packetsOf(ProtectedFlow f) {
        return packetsOf(f.source(), f.destination(), f.protocol(), f.destinationPort());
    }

    private BitSet packetsOf(IpPrefix src, IpPrefix dst, Protocol protocol, PortRange port) {
        BitSet set = new BitSet(packetCount);
        for (int p = 0; p < packetCount; p++) {
            if (matches(src, dst, protocol, port, p)) {
                set.set(p);
            }
        }
        return set;
    }

    /** Paket numarası → (kaynak, hedef, protokol, port) temsilcisi; kural o paketi eşliyor mu? */
    private boolean matches(IpPrefix src, IpPrefix dst, Protocol protocol, PortRange port, int packet) {
        int ports = portPoints.length;
        int protos = Proto.values().length;
        int portIdx = packet % ports;
        int rest = packet / ports;
        Proto proto = Proto.values()[rest % protos];
        rest /= protos;
        int dstIdx = rest % dstPoints.length;
        int srcIdx = rest / dstPoints.length;

        long s = srcPoints[srcIdx];
        long d = dstPoints[dstIdx];
        if (s < src.first() || s > src.last() || d < dst.first() || d > dst.last()) {
            return false;
        }
        int pt = portPoints[portIdx];
        return switch (protocol) {
            case ANY -> true;
            case ICMP -> proto == Proto.ICMP;
            case TCP -> proto == Proto.TCP && pt >= port.from() && pt <= port.to();
            case UDP -> proto == Proto.UDP && pt >= port.from() && pt <= port.to();
        };
    }

    private static boolean subset(BitSet a, BitSet b) {
        BitSet rest = (BitSet) a.clone();
        rest.andNot(b);
        return rest.isEmpty();
    }

    private static void addBounds(TreeSet<Long> points, IpPrefix p) {
        points.add(p.first());
        points.add(p.last() + 1);
    }

    private static void addBounds(TreeSet<Integer> points, PortRange r) {
        points.add(r.from());
        points.add(r.to() + 1);
    }
}
