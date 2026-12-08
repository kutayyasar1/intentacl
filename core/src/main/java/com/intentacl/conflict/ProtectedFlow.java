package com.intentacl.conflict;

import com.intentacl.rule.IpPrefix;
import com.intentacl.rule.PortRange;
import com.intentacl.rule.Protocol;

import java.util.Objects;

/**
 * Hiçbir ACL değişikliğiyle engellenmemesi gereken, yönetici tarafından tanımlanmış trafik
 * (SRS FR-24; ör. yönetim ağından denetleyiciye erişim).
 */
public record ProtectedFlow(
        String id,
        String name,
        IpPrefix source,
        IpPrefix destination,
        Protocol protocol,
        PortRange destinationPort) {

    public ProtectedFlow {
        Objects.requireNonNull(id);
        Objects.requireNonNull(name);
        Objects.requireNonNull(source);
        Objects.requireNonNull(destination);
        Objects.requireNonNull(protocol);
        Objects.requireNonNull(destinationPort);
        if (!protocol.hasPorts() && !destinationPort.isAny()) {
            throw new IllegalArgumentException("Port yalnızca tcp ve udp için belirtilebilir");
        }
    }

    public static ProtectedFlow of(String id, String name, String source, String destination,
                                   String protocol, String destinationPort) {
        return new ProtectedFlow(id, name, IpPrefix.parse(source), IpPrefix.parse(destination),
                Protocol.fromIr(protocol), PortRange.parse(destinationPort));
    }

    public MatchSpace matchSpace() {
        return MatchSpace.of(source, destination, protocol, destinationPort);
    }
}
