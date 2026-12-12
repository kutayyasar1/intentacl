package com.intentacl.adapter;

import com.intentacl.rule.AclRule;

import java.util.Objects;

/**
 * Denetleyicide duran bir kural: ara temsildeki kural ile denetleyicinin ona verdiği kimlik.
 *
 * <p>Kimlik {@code switch_id} + {@code rule_id} çiftidir; her anahtarın kural numarası sayacı
 * ayrıdır (docs/ryu-deneme-notlari.md, 6.5/5). Ryu yeniden başlatıldığında numaralar değiştiği
 * için sapma denetimi (SRS FR-35) kuralları numaraya değil içeriğe göre eşleştirir.
 *
 * @param switchId denetleyicideki anahtar kimliği (ör. "0000000000000001")
 * @param ruleId   denetleyicinin verdiği kural numarası
 * @param rule     kuralın ara temsildeki hâli
 */
public record ControllerRule(String switchId, int ruleId, AclRule rule) {

    public ControllerRule {
        Objects.requireNonNull(switchId, "switchId");
        Objects.requireNonNull(rule, "rule");
        if (switchId.isBlank()) {
            throw new IllegalArgumentException("switchId boş olamaz");
        }
        if (ruleId < 0) {
            throw new IllegalArgumentException("ruleId negatif olamaz: " + ruleId);
        }
    }

    /** Kuralın denetleyicideki kimliği: "0000000000000001/3". */
    public String controllerId() {
        return switchId + "/" + ruleId;
    }

    /** Kısa gösterim: "0000000000000001/3 [1100] izin 10.0.3.0/24 → 10.0.1.10/32 tcp 443". */
    public String describe() {
        return controllerId() + " [" + rule.priority() + "] " + rule.action().irValue() + " "
                + rule.source() + " → " + rule.destination() + " " + rule.protocol().irValue()
                + (rule.protocol().hasPorts() ? " " + rule.destinationPort() : "");
    }
}
