package com.intentacl.verification;

import com.intentacl.rule.IpPrefix;
import com.intentacl.rule.PortRange;
import com.intentacl.rule.Protocol;

/** İki IPv4 adresi arasındaki erişim denemesi. ICMP için port belirtilmez. */
public record Probe(String sourceIp, String destinationIp, Protocol protocol, Integer port) {

    public Probe {
        validateAddress(sourceIp);
        validateAddress(destinationIp);
        if (protocol == null || protocol == Protocol.ANY) {
            throw new IllegalArgumentException("Deneme protokolü TCP, UDP veya ICMP olmalı");
        }
        if (protocol.hasPorts()) {
            if (port == null || port < PortRange.MIN_PORT || port > PortRange.MAX_PORT) {
                throw new IllegalArgumentException("TCP ve UDP için 1–65535 aralığında bir port gerekli");
            }
        } else if (port != null) {
            throw new IllegalArgumentException("ICMP için port belirtilemez");
        }
    }

    private static void validateAddress(String address) {
        if (!IpPrefix.parse(address).toString().equals(address + "/32")) {
            throw new IllegalArgumentException("Maskesiz bir IPv4 adresi gerekli");
        }
    }
}
