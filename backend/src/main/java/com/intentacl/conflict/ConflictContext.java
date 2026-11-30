package com.intentacl.conflict;

import com.intentacl.rule.AclRule;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Bir çakışma denetiminin girdisi: ağdaki aktif kurallar, değişiklik kümesindeki aday kurallar
 * ve korunan akışlar.
 */
public record ConflictContext(List<AclRule> activeRules, List<AclRule> candidateRules,
                              List<ProtectedFlow> protectedFlows) {

    public ConflictContext {
        activeRules = List.copyOf(Objects.requireNonNull(activeRules));
        candidateRules = List.copyOf(Objects.requireNonNull(candidateRules));
        protectedFlows = List.copyOf(Objects.requireNonNull(protectedFlows));
    }

    public static ConflictContext of(List<AclRule> activeRules, List<AclRule> candidateRules) {
        return new ConflictContext(activeRules, candidateRules, List.of());
    }

    /**
     * Kurallar uygulandıktan sonra ağda bulunacak bütün kurallar (aktif + aday),
     * varsayılan politika kuralı hariç.
     */
    public List<AclRule> resultingRules() {
        return Stream.concat(activeRules.stream(), candidateRules.stream())
                .filter(r -> !r.isDefaultPolicy())
                .toList();
    }
}
