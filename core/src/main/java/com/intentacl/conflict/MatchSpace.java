package com.intentacl.conflict;

import com.intentacl.rule.AclRule;
import com.intentacl.rule.IpPrefix;
import com.intentacl.rule.PortRange;
import com.intentacl.rule.Protocol;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Bir kuralın eşleşme alanı: kaynak öneki × hedef öneki × protokol kümesi × hedef port aralığı
 * (SDD 5.5). Tüm işlemler tamsayı karşılaştırmasıdır; sonuçlar deterministiktir.
 *
 * <p>"any" protokolü TCP, UDP, ICMP ve diğer IP protokollerini (OTHER) kapsar. Böylece
 * "tcp + udp + icmp" kuralları birlikte bile "any" kuralını kapsamış sayılmaz.
 */
public record MatchSpace(IpPrefix source, IpPrefix destination, Set<ProtocolClass> protocols, PortRange ports) {

    /** Eşleşme alanındaki protokol sınıfları. */
    public enum ProtocolClass { TCP, UDP, ICMP, OTHER }

    public MatchSpace {
        Objects.requireNonNull(source);
        Objects.requireNonNull(destination);
        Objects.requireNonNull(ports);
        if (protocols == null || protocols.isEmpty()) {
            throw new IllegalArgumentException("Protokol kümesi boş olamaz");
        }
        protocols = Set.copyOf(EnumSet.copyOf(protocols));
    }

    public static MatchSpace of(AclRule rule) {
        return of(rule.source(), rule.destination(), rule.protocol(), rule.destinationPort());
    }

    public static MatchSpace of(IpPrefix source, IpPrefix destination, Protocol protocol, PortRange port) {
        EnumSet<ProtocolClass> set = switch (protocol) {
            case TCP -> EnumSet.of(ProtocolClass.TCP);
            case UDP -> EnumSet.of(ProtocolClass.UDP);
            case ICMP -> EnumSet.of(ProtocolClass.ICMP);
            case ANY -> EnumSet.allOf(ProtocolClass.class);
        };
        return new MatchSpace(source, destination, set, protocol.hasPorts() ? port : PortRange.ANY);
    }

    /** Bu alan diğerini her boyutta tamamen kapsıyor mu? (SDD 5.5: kapsar) */
    public boolean covers(MatchSpace other) {
        return source.contains(other.source)
                && destination.contains(other.destination)
                && protocols.containsAll(other.protocols)
                && ports.contains(other.ports);
    }

    /** İki alan her boyutta kesişiyor mu? (SDD 5.5: kesisim) */
    public boolean intersects(MatchSpace other) {
        return source.intersects(other.source)
                && destination.intersects(other.destination)
                && protocols.stream().anyMatch(other.protocols::contains)
                && ports.intersects(other.ports);
    }

    /** Kesişim alanı; kesişim yoksa {@code null}. */
    public MatchSpace intersection(MatchSpace other) {
        if (!intersects(other)) {
            return null;
        }
        EnumSet<ProtocolClass> common = EnumSet.copyOf(protocols);
        common.retainAll(other.protocols);
        return new MatchSpace(source.intersection(other.source), destination.intersection(other.destination),
                common, ports.intersection(other.ports));
    }

    /** İnsan tarafından okunabilir gösterim (FR-21). */
    public String describe() {
        String proto;
        boolean portsMatter;
        if (protocols.size() == ProtocolClass.values().length) {
            proto = "any";
            portsMatter = false;
        } else {
            proto = protocols.stream().sorted().map(p -> p.name().toLowerCase()).collect(Collectors.joining("+"));
            portsMatter = protocols.contains(ProtocolClass.TCP) || protocols.contains(ProtocolClass.UDP);
        }
        String text = "kaynak " + source + ", hedef " + destination + ", protokol " + proto;
        return portsMatter ? text + ", port " + ports : text;
    }
}
