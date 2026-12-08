package com.intentacl.validation;

import com.intentacl.rule.AclRule;

import java.util.Objects;

/**
 * Doğrulamadan geçmiş ve adları adreslere çevrilmiş aday kural.
 *
 * @param rule            adresleri çözülmüş kural (kimlik: c1, c2, ...)
 * @param sourceName      LLM çıktısındaki kaynak değeri (ör. "guest_net")
 * @param destinationName LLM çıktısındaki hedef değeri (ör. "web_server")
 * @param portName        LLM çıktısındaki hedef_port değeri (ör. "https" veya "443")
 * @param rationale       LLM'in gerekçesi (SRS FR-12)
 */
public record CandidateRule(AclRule rule, String sourceName, String destinationName, String portName,
                            String rationale) {

    public CandidateRule {
        Objects.requireNonNull(rule);
        Objects.requireNonNull(sourceName);
        Objects.requireNonNull(destinationName);
        Objects.requireNonNull(portName);
        Objects.requireNonNull(rationale);
    }
}
