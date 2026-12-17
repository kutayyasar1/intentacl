package com.intentacl.conflict;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Çakışma denetleyicisi (YB-09). Kayıtlı bütün denetim modüllerini çalıştırır, ciddiyetleri
 * yapılandırmaya göre atar ve sonucu deterministik bir sırayla döndürür (NFR-REL-01).
 *
 * <p>LLM kullanmaz (SRS FR-19). Spring'e bağımlı değildir; Spring bileşeni olarak kaydı
 * yapılandırma sınıfında yapılır.
 */
public class ConflictDetector {

    private static final Comparator<Conflict> ORDER = Comparator
            .comparing(Conflict::candidateRuleId)
            .thenComparing(Conflict::otherId)
            .thenComparing(Conflict::type)
            .thenComparing(Conflict::intersection);

    private final List<ConflictCheck> checks;
    private final Map<ConflictType, Severity> severities;

    /**
     * @param checks             çalıştırılacak denetim modülleri
     * @param severityOverrides  varsayılan ciddiyetlerin üzerine yazılacak değerler (boş olabilir)
     */
    public ConflictDetector(List<ConflictCheck> checks, Map<ConflictType, Severity> severityOverrides) {
        this.checks = List.copyOf(checks);
        this.severities = new EnumMap<>(ConflictType.class);
        for (ConflictType t : ConflictType.values()) {
            severities.put(t, t.defaultSeverity());
        }
        severities.putAll(severityOverrides);
    }

    /** Kural çifti, korunan akış ve silme etkisi denetimleriyle, varsayılan ciddiyetlerle çalışan denetleyici. */
    public static ConflictDetector withDefaults() {
        return withDefaults(Map.of());
    }

    /** Kural çifti, korunan akış ve silme etkisi denetimleriyle, verilen ciddiyet değişiklikleriyle çalışan denetleyici. */
    public static ConflictDetector withDefaults(Map<ConflictType, Severity> severityOverrides) {
        return new ConflictDetector(List.of(new PairwiseConflictCheck(), new ProtectedFlowCheck(),
                new DeletionImpactCheck()), severityOverrides);
    }

    public ConflictReport detect(ConflictContext context) {
        List<Conflict> all = new ArrayList<>();
        for (ConflictCheck check : checks) {
            for (Conflict c : check.check(context)) {
                all.add(c.withSeverity(severities.get(c.type())));
            }
        }
        all.sort(ORDER);
        return new ConflictReport(all);
    }
}
