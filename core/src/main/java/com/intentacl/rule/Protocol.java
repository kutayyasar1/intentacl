package com.intentacl.rule;

/**
 * ACL kuralının protokol alanı. Ara temsilde "tcp", "udp", "icmp" veya "any" olarak yazılır.
 */
public enum Protocol {
    TCP("tcp", true),
    UDP("udp", true),
    ICMP("icmp", false),
    ANY("any", false);

    private final String irValue;
    private final boolean hasPorts;

    Protocol(String irValue, boolean hasPorts) {
        this.irValue = irValue;
        this.hasPorts = hasPorts;
    }

    public String irValue() {
        return irValue;
    }

    /** Hedef port alanı yalnızca TCP ve UDP için anlamlıdır (SRS FR-17). */
    public boolean hasPorts() {
        return hasPorts;
    }

    public static Protocol fromIr(String value) {
        if (value == null) {
            throw new IllegalArgumentException("protokol boş olamaz");
        }
        for (Protocol p : values()) {
            if (p.irValue.equalsIgnoreCase(value.trim())) {
                return p;
            }
        }
        throw new IllegalArgumentException("Geçersiz protokol: " + value + " (tcp, udp, icmp veya any olmalı)");
    }
}
