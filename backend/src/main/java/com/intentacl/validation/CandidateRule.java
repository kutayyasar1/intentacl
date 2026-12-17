package com.intentacl.validation;

import com.intentacl.rule.AclRule;

import java.util.Objects;

/**
 * Doğrulamadan geçmiş ve adları adreslere çevrilmiş aday kural.
 *
 * @param rule              adresleri çözülmüş kural (kimlik: c1, c2, ...)
 * @param sourceName        LLM çıktısındaki kaynak değeri (ör. "guest_net")
 * @param destinationName   LLM çıktısındaki hedef değeri (ör. "web_server")
 * @param portName          LLM çıktısındaki hedef_port değeri (ör. "https" veya "443")
 * @param rationale         LLM'in gerekçesi (SRS FR-12)
 * @param operation         kural eklenecek mi, kaldırılacak mı (SRS FR-14)
 * @param deleteTargetIndex {@link RuleOperation#DELETE} ise, doğrulamaya verilen aktif kurallar
 *                          listesinde kaldırılacak kuralın sırası (0'dan başlar). Aktif kurallar
 *                          verilmeden doğrulanmışsa ya da işlem ekleme ise {@code null}.
 */
public record CandidateRule(AclRule rule, String sourceName, String destinationName, String portName,
                            String rationale, RuleOperation operation, Integer deleteTargetIndex) {

    public CandidateRule {
        Objects.requireNonNull(rule);
        Objects.requireNonNull(sourceName);
        Objects.requireNonNull(destinationName);
        Objects.requireNonNull(portName);
        Objects.requireNonNull(rationale);
        Objects.requireNonNull(operation);
        if (operation == RuleOperation.ADD && deleteTargetIndex != null) {
            throw new IllegalArgumentException("Ekleme işleminde silinecek kural sırası olamaz");
        }
        if (deleteTargetIndex != null && deleteTargetIndex < 0) {
            throw new IllegalArgumentException("Silinecek kural sırası negatif olamaz");
        }
    }

    /** Eklenecek bir kural. */
    public CandidateRule(AclRule rule, String sourceName, String destinationName, String portName,
                         String rationale) {
        this(rule, sourceName, destinationName, portName, rationale, RuleOperation.ADD, null);
    }

    public boolean isDelete() {
        return operation == RuleOperation.DELETE;
    }

    /** Aynı kural, aktif kurallar listesindeki silinecek kuralın sırasıyla. */
    CandidateRule withDeleteTarget(int index) {
        return new CandidateRule(rule, sourceName, destinationName, portName, rationale, operation, index);
    }
}
