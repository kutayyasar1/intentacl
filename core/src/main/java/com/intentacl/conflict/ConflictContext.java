package com.intentacl.conflict;

import com.intentacl.rule.AclRule;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Bir çakışma denetiminin girdisi: ağdaki aktif kurallar, değişiklik kümesinde eklenecek aday
 * kurallar, değişiklik kümesinde kaldırılacak kurallar ve korunan akışlar.
 *
 * @param activeRules    ağdaki aktif kurallar
 * @param candidateRules eklenecek kurallar
 * @param protectedFlows korunan akışlar
 * @param deletedRules   kaldırılacak kurallar (SRS FR-14); her biri {@code activeRules} içinde aynı
 *                       kimlikle bulunmalıdır
 */
public record ConflictContext(List<AclRule> activeRules, List<AclRule> candidateRules,
                              List<ProtectedFlow> protectedFlows, List<AclRule> deletedRules) {

    public ConflictContext {
        activeRules = List.copyOf(Objects.requireNonNull(activeRules));
        candidateRules = List.copyOf(Objects.requireNonNull(candidateRules));
        protectedFlows = List.copyOf(Objects.requireNonNull(protectedFlows));
        deletedRules = List.copyOf(Objects.requireNonNull(deletedRules));
        // Silinenler kimlikle ayıklandığı için kimlikler benzersiz olmalı; aksi halde aynı kimlikli
        // başka bir kural da sessizce "silinmiş" sayılır ve açığa çıkan bir ret kuralı gözden kaçar.
        Set<String> seen = new java.util.HashSet<>();
        for (AclRule r : activeRules) {
            if (!seen.add(r.id())) {
                throw new IllegalArgumentException("Aktif kurallarda yinelenen kimlik: #" + r.id());
            }
        }
        for (AclRule d : deletedRules) {
            // Kimlik yetmez: analiz silinen kuralın alanlarını kullanır, bu yüzden ağdaki kuralla
            // birebir aynı olmalı. Aksi halde eski ya da değiştirilmiş bir kopya, gerçekte açığa
            // çıkacak bir ret kuralını gizleyebilir.
            if (!activeRules.contains(d)) {
                throw new IllegalArgumentException("Silinecek kural #" + d.id()
                        + " aktif kurallar arasında aynı içerikle yok: " + d.describe());
            }
            if (d.isDefaultPolicy()) {
                throw new IllegalArgumentException("Varsayılan politika kuralı silinemez");
            }
        }
    }

    /** Silme içermeyen değişiklik kümesi. */
    public ConflictContext(List<AclRule> activeRules, List<AclRule> candidateRules,
                           List<ProtectedFlow> protectedFlows) {
        this(activeRules, candidateRules, protectedFlows, List.of());
    }

    public static ConflictContext of(List<AclRule> activeRules, List<AclRule> candidateRules) {
        return new ConflictContext(activeRules, candidateRules, List.of());
    }

    /** Değişiklik uygulandıktan sonra ağda kalacak aktif kurallar (silinenler hariç). */
    public List<AclRule> remainingActiveRules() {
        Set<String> deletedIds = deletedRules.stream().map(AclRule::id).collect(Collectors.toSet());
        return activeRules.stream().filter(r -> !deletedIds.contains(r.id())).toList();
    }

    /**
     * Değişiklik uygulandıktan sonra ağda bulunacak bütün kurallar (kalan aktif + aday),
     * varsayılan politika kuralı hariç.
     */
    public List<AclRule> resultingRules() {
        return Stream.concat(remainingActiveRules().stream(), candidateRules.stream())
                .filter(r -> !r.isDefaultPolicy())
                .toList();
    }
}
