package com.intentacl.conflict;

import com.intentacl.rule.AclRule;
import com.intentacl.rule.Action;

import java.util.ArrayList;
import java.util.List;

/**
 * Korunan akış ihlali (SRS FR-24, SDD 5.5): her aday ret kuralı korunan akışlarla karşılaştırılır;
 * kesişim varsa ihlal raporlanır.
 *
 * <p>Bilinçli olarak tutucu davranır: kesişimi daha yüksek öncelikli bir izin kuralı karşılasa
 * bile ihlal raporlanır, çünkü o izin kuralı ileride kaldırılabilir.
 */
public class ProtectedFlowCheck implements ConflictCheck {

    @Override
    public List<Conflict> check(ConflictContext context) {
        List<Conflict> result = new ArrayList<>();
        for (AclRule candidate : context.candidateRules()) {
            if (candidate.action() != Action.DENY || candidate.isDefaultPolicy()) {
                continue;
            }
            MatchSpace space = MatchSpace.of(candidate);
            for (ProtectedFlow flow : context.protectedFlows()) {
                MatchSpace intersection = space.intersection(flow.matchSpace());
                if (intersection != null) {
                    result.add(new Conflict(ConflictType.PROTECTED_FLOW_VIOLATION,
                            ConflictType.PROTECTED_FLOW_VIOLATION.defaultSeverity(),
                            candidate.id(), flow.id(), intersection.describe(),
                            "Aday ret kuralı #" + candidate.id() + ", korunan akış \"" + flow.name()
                                    + "\" ile kesişiyor; uygulanırsa bu trafik engellenir."));
                }
            }
        }
        return result;
    }
}
