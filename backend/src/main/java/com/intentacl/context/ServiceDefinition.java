package com.intentacl.context;

import com.intentacl.rule.PortRange;
import com.intentacl.rule.Protocol;

import java.util.Objects;

/**
 * Envanterdeki bir hizmetin değeri: protokol ve port. Biçim: "tcp/443", "udp/53", "tcp/8000-8080".
 */
public record ServiceDefinition(Protocol protocol, PortRange ports) {

    public ServiceDefinition {
        Objects.requireNonNull(protocol);
        Objects.requireNonNull(ports);
        if (!protocol.hasPorts()) {
            throw new IllegalArgumentException("Hizmet protokolü tcp veya udp olmalı: " + protocol.irValue());
        }
    }

    public static ServiceDefinition parse(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Hizmet değeri boş olamaz");
        }
        int slash = value.indexOf('/');
        if (slash <= 0 || slash == value.length() - 1) {
            throw new IllegalArgumentException("Hizmet değeri 'protokol/port' biçiminde olmalı (ör. tcp/443): " + value);
        }
        Protocol protocol = Protocol.fromIr(value.substring(0, slash));
        PortRange ports = PortRange.parse(value.substring(slash + 1));
        if (ports.isAny()) {
            throw new IllegalArgumentException("Hizmetin portu belirli olmalı: " + value);
        }
        return new ServiceDefinition(protocol, ports);
    }

    @Override
    public String toString() {
        return protocol.irValue() + "/" + ports;
    }
}
