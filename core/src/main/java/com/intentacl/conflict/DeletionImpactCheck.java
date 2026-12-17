package com.intentacl.conflict;

import com.intentacl.rule.AclRule;
import com.intentacl.rule.Action;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Silmenin korunan akışlara etkisi (SRS FR-14, FR-24). Bir kuralı kaldırmak da trafiği
 * engelleyebilir: yüksek öncelikli bir izin kuralı silindiğinde, onun altında kalan daha düşük
 * öncelikli bir ret kuralı açığa çıkar ve korunan bir akışı kesebilir.
 *
 * <p>Her silinen izin kuralı {@code a} ve onunla kesişen her korunan akış {@code f} için,
 * değişiklikten sonra ağda kalacak her ret kuralı {@code d} incelenir. Şu koşulların hepsini
 * sağlayan en az bir {@code d} varsa ({@code a}, {@code f}) çifti için tek bir ihlal raporlanır;
 * açıklamada açığa çıkan bütün ret kuralları listelenir:
 * <ul>
 *   <li>{@code d}, {@code a ∩ f} ile kesişiyor;</li>
 *   <li>{@code d}'nin önceliği {@code a}'nınkinden büyük değil (büyükse o trafik silmeden önce de
 *       engelliydi; ihlali silme yaratmıyor);</li>
 *   <li>{@code d ∩ a ∩ f} alanının tamamını, {@code d}'den yüksek öncelikli ve ağda kalacak tek
 *       bir izin kuralı kapsamıyor;</li>
 *   <li>{@code d ∩ a ∩ f} alanının tamamını, {@code a}'dan yüksek öncelikli ve ağda kalacak tek
 *       bir ret kuralı kapsamıyor (kapsıyorsa o trafik silmeden önce de engelliydi).</li>
 * </ul>
 *
 * <p><b>Tutarlılık güvencesi.</b> Denetim bilinçli olarak tutucudur: kesişimi birden fazla izin
 * kuralı birlikte karşılıyorsa yine ihlal raporlar. Ters yönde ise atlamaz: silme yüzünden bir
 * korunan akışın herhangi bir paketi engellenir hâle geliyorsa mutlaka raporlanır. Bu iki özellik
 * bağımsız doğrulayıcıyla rastgele vakalarda sınanır ({@code DeletionOracleDifferentialTest}).
 *
 * <p>Silinen ret kuralları denetlenmez: ret kuralını kaldırmak hiçbir trafiği engellemez.
 */
public class DeletionImpactCheck implements ConflictCheck {

    private static final Comparator<AclRule> BY_ID = Comparator.comparing(AclRule::id);

    @Override
    public List<Conflict> check(ConflictContext context) {
        List<AclRule> remaining = context.resultingRules();
        List<AclRule> denies = remaining.stream().filter(r -> r.action() == Action.DENY).sorted(BY_ID).toList();
        List<AclRule> allows = remaining.stream().filter(r -> r.action() == Action.ALLOW).toList();

        List<Conflict> result = new ArrayList<>();
        for (AclRule deleted : context.deletedRules().stream().sorted(BY_ID).toList()) {
            if (deleted.action() != Action.ALLOW) {
                continue;
            }
            MatchSpace deletedSpace = MatchSpace.of(deleted);
            for (ProtectedFlow flow : context.protectedFlows()) {
                MatchSpace exposed = deletedSpace.intersection(flow.matchSpace());
                if (exposed == null) {
                    continue;
                }
                List<AclRule> exposing = new ArrayList<>();
                MatchSpace firstBlocked = null;
                for (AclRule deny : denies) {
                    if (deny.priority() > deleted.priority()) {
                        continue;
                    }
                    MatchSpace blocked = exposed.intersection(MatchSpace.of(deny));
                    if (blocked == null || coveredByHigherAllow(blocked, deny, allows)
                            || alreadyDenied(blocked, deleted, denies)) {
                        continue;
                    }
                    exposing.add(deny);
                    if (firstBlocked == null) {
                        firstBlocked = blocked;
                    }
                }
                if (exposing.isEmpty()) {
                    continue;
                }
                String denyIds = exposing.stream().map(r -> "#" + r.id()).collect(Collectors.joining(", "));
                result.add(new Conflict(ConflictType.PROTECTED_FLOW_VIOLATION,
                        ConflictType.PROTECTED_FLOW_VIOLATION.defaultSeverity(),
                        deleted.id(), flow.id(), firstBlocked.describe(),
                        "Mevcut izin kuralı #" + deleted.id() + " silinirse, daha düşük öncelikli ret kuralı "
                                + denyIds + " açığa çıkar ve korunan akış \"" + flow.name()
                                + "\" engellenir."));
            }
        }
        return result;
    }

    /**
     * Kesişimin tamamı, silinen kuraldan daha yüksek öncelikli ve ağda kalan tek bir ret kuralının
     * içindeyse o trafik silmeden önce de engelliydi; ihlali bu silme yaratmıyor.
     */
    private static boolean alreadyDenied(MatchSpace blocked, AclRule deleted, List<AclRule> denies) {
        for (AclRule deny : denies) {
            if (deny.priority() > deleted.priority() && MatchSpace.of(deny).covers(blocked)) {
                return true;
            }
        }
        return false;
    }

    private static boolean coveredByHigherAllow(MatchSpace blocked, AclRule deny, List<AclRule> allows) {
        for (AclRule allow : allows) {
            if (allow.priority() > deny.priority() && MatchSpace.of(allow).covers(blocked)) {
                return true;
            }
        }
        return false;
    }
}
