package com.intentacl.conflict;

import com.intentacl.rule.AclRule;

import java.util.List;
import java.util.Optional;

/**
 * İki kural arasındaki ilişkiyi sınıflandırır (SDD 5.5, siniflandir(a, b)).
 *
 * <p>SDD'deki algoritmaya bir iyileştirme eklenmiştir: düşük öncelikli bir kural, aynı eylemli
 * yüksek öncelikli kuralı kapsıyorsa, yüksek öncelikli kural ancak iki kuralın öncelikleri
 * arasında (sınırlar dahil) onunla kesişen ve farklı eylemli başka bir kural yoksa gereksizdir.
 * Aksi halde yüksek öncelikli kuralın eklenmesi (veya kaldırılması) ağın davranışını değiştirir:
 * <ul>
 *   <li>aradaki ters kural, yüksek öncelikli kural olmasaydı uygulanacaktı;</li>
 *   <li>sınırda, iki kuraldan biriyle aynı öncelikteki ters kural ise karar belirsizliği yaratır
 *       veya ortadan kaldırır (Ryu'da aynı öncelikli kuralların sırası tanımsızdır).</li>
 * </ul>
 */
public final class RulePairClassifier {

    private RulePairClassifier() {
    }

    /**
     * @param a        birinci kural (genellikle aday kural)
     * @param b        ikinci kural
     * @param allRules değişiklikten sonra ağda bulunacak bütün kurallar (iyileştirme için)
     * @return çakışma türü; çakışma yoksa boş
     */
    public static Optional<ConflictType> classify(AclRule a, AclRule b, List<AclRule> allRules) {
        MatchSpace ma = MatchSpace.of(a);
        MatchSpace mb = MatchSpace.of(b);
        if (!ma.intersects(mb)) {
            return Optional.empty();
        }

        if (a.priority() == b.priority()) {
            if (a.action() != b.action()) {
                return Optional.of(ConflictType.DIRECT_CONTRADICTION);
            }
            return (ma.covers(mb) || mb.covers(ma)) ? Optional.of(ConflictType.REDUNDANCY) : Optional.empty();
        }

        AclRule high = a.priority() > b.priority() ? a : b;
        AclRule low = high == a ? b : a;
        MatchSpace mh = high == a ? ma : mb;
        MatchSpace ml = high == a ? mb : ma;
        boolean differentAction = high.action() != low.action();

        if (mh.covers(ml)) {
            return Optional.of(differentAction ? ConflictType.SHADOWING : ConflictType.REDUNDANCY);
        }
        if (ml.covers(mh)) {
            if (differentAction) {
                return Optional.of(ConflictType.GENERALIZATION);
            }
            return hasInterveningOppositeRule(high, low, mh, allRules)
                    ? Optional.empty()
                    : Optional.of(ConflictType.REDUNDANCY);
        }
        return differentAction ? Optional.of(ConflictType.CORRELATION) : Optional.empty();
    }

    /**
     * Önceliği iki kuralın arasında (sınırlar dahil) olan, yüksek öncelikli kuralla kesişen ve
     * farklı eylemli bir kural var mı? İki kuralın kendisi aynı eylemli olduğundan sayılmaz.
     */
    static boolean hasInterveningOppositeRule(AclRule high, AclRule low, MatchSpace highSpace,
                                              List<AclRule> allRules) {
        for (AclRule r : allRules) {
            if (r.priority() >= low.priority() && r.priority() <= high.priority()
                    && r.action() != high.action()
                    && MatchSpace.of(r).intersects(highSpace)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Gereksizlik ilişkisinde etkisiz olan (kaldırılabilecek) kural. Karşılıklı kapsama
     * (aynı eşleşme alanı) durumunda birinci kural döner.
     */
    static AclRule redundantRuleOf(AclRule a, AclRule b) {
        MatchSpace ma = MatchSpace.of(a);
        MatchSpace mb = MatchSpace.of(b);
        if (a.priority() == b.priority()) {
            return mb.covers(ma) ? a : b;
        }
        AclRule high = a.priority() > b.priority() ? a : b;
        AclRule low = high == a ? b : a;
        return MatchSpace.of(high).covers(MatchSpace.of(low)) ? low : high;
    }
}
