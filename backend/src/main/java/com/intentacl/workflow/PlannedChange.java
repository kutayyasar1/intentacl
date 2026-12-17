package com.intentacl.workflow;

import com.intentacl.rule.AclRule;
import com.intentacl.validation.RuleOperation;
import java.util.List;
import java.util.Objects;

/**
 * Değişiklik kümesindeki tek bir değişiklik: bir kuralın eklenmesi ya da ağdaki bir kuralın silinmesi.
 *
 * @param operation         ekle ya da sil
 * @param rule              eklenecek aday kural; silmede ağdaki kuralın kendisi (önceliği ağdakidir)
 * @param sourceName        kaynağın modelin kullandığı adı (ör. guest_net)
 * @param destinationName   hedefin modelin kullandığı adı
 * @param portName          portun modelin kullandığı adı (ör. ssh)
 * @param rationale         modelin gerekçesi
 * @param controllerRuleIds silmede, aynı içerikle ağda duran bütün kuralların denetleyici kimlikleri
 *                          (her anahtarda bir tane); eklemede boş
 */
public record PlannedChange(RuleOperation operation, AclRule rule, String sourceName, String destinationName,
                            String portName, String rationale, List<String> controllerRuleIds) {

    public PlannedChange {
        Objects.requireNonNull(operation, "operation");
        Objects.requireNonNull(rule, "rule");
        controllerRuleIds = List.copyOf(controllerRuleIds);
        if (operation == RuleOperation.DELETE && controllerRuleIds.isEmpty()) {
            throw new IllegalArgumentException("Silme değişikliği ağdaki en az bir kurala bağlı olmalı");
        }
        if (operation == RuleOperation.ADD && !controllerRuleIds.isEmpty()) {
            throw new IllegalArgumentException("Ekleme değişikliğinin ağda karşılığı olamaz");
        }
    }

    public boolean isDelete() {
        return operation == RuleOperation.DELETE;
    }
}
