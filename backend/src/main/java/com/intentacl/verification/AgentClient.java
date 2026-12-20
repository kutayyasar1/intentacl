package com.intentacl.verification;

import com.intentacl.rule.Protocol;
import java.util.List;

/**
 * Mininet doğrulama ajanıyla konuşan istemci (SDD AR-05). Ajan topolojideki hostları listeler ve verilen
 * hosttan bir adrese test trafiği göndererek erişimin olup olmadığını söyler (YB-14).
 */
public interface AgentClient {

    /** Topolojideki hostlar. */
    List<AgentHost> hosts();

    /**
     * Test trafiği: ICMP için ping, TCP ve UDP için bağlantı denemesi.
     *
     * @param sourceHost    trafiği gönderecek hostun topolojideki adı
     * @param destinationIp hedef IPv4 adresi
     * @param protocol      {@link Protocol#ICMP}, {@link Protocol#TCP} ya da {@link Protocol#UDP}
     * @param port          TCP ve UDP için hedef port; ICMP için {@code null}
     */
    ProbeResult probe(String sourceHost, String destinationIp, Protocol protocol, Integer port);

    /** Topolojideki bir host. */
    record AgentHost(String name, String ip) {
    }

    /** Ajanın gözlemi. */
    record ProbeResult(boolean reachable, String detail, long durationMillis) {
    }
}
