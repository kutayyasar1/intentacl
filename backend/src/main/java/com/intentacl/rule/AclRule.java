package com.intentacl.rule;

import java.util.Objects;

/**
 * Denetleyiciden bağımsız ACL kuralı (SRS Çizelge 2.5, ara temsil).
 * Kaynak ve hedef, ağ envanterindeki adlar çözüldükten sonraki CIDR değerleridir (SDD TK-06).
 *
 * @param id              kuralın kimliği (veritabanı kimliği veya aday kurallar için geçici kimlik)
 * @param priority        öncelik; büyük değer önce değerlendirilir
 * @param action          eylem
 * @param source          kaynak öneki
 * @param destination     hedef öneki
 * @param protocol        protokol
 * @param destinationPort hedef port aralığı; TCP/UDP dışında her zaman {@link PortRange#ANY}
 */
public record AclRule(
        String id,
        int priority,
        Action action,
        IpPrefix source,
        IpPrefix destination,
        Protocol protocol,
        PortRange destinationPort) {

    /**
     * Varsayılan "izin ver" politikası için ayrılmış öncelik. Ryu rest_firewall'da öncelik 0
     * kullanılamadığından varsayılan kural öncelik 1 ile eklenir (bkz. docs/ryu-deneme-notlari.md).
     */
    public static final int DEFAULT_POLICY_PRIORITY = 1;

    /** IntentACL kuralları için izin verilen en küçük öncelik. */
    public static final int MIN_PRIORITY = 2;

    /** IntentACL kuralları için izin verilen en büyük öncelik (Ryu rest_firewall sınırı). */
    public static final int MAX_PRIORITY = 65533;

    public AclRule {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(destination, "destination");
        Objects.requireNonNull(protocol, "protocol");
        Objects.requireNonNull(destinationPort, "destinationPort");
        if (priority < DEFAULT_POLICY_PRIORITY || priority > MAX_PRIORITY) {
            throw new IllegalArgumentException(
                    "Öncelik " + DEFAULT_POLICY_PRIORITY + "–" + MAX_PRIORITY + " aralığında olmalı: " + priority);
        }
        if (!protocol.hasPorts() && !destinationPort.isAny()) {
            throw new IllegalArgumentException(
                    "Port yalnızca tcp ve udp için belirtilebilir (protokol: " + protocol.irValue() + ")");
        }
    }

    /**
     * Ara temsildeki metin değerlerinden kural oluşturur.
     * Örnek: {@code AclRule.of("r1", 1100, "izin", "10.0.3.0/24", "10.0.1.10/32", "tcp", "443")}
     */
    public static AclRule of(String id, int priority, String action, String source, String destination,
                             String protocol, String destinationPort) {
        return new AclRule(id, priority, Action.fromIr(action), IpPrefix.parse(source),
                IpPrefix.parse(destination), Protocol.fromIr(protocol), PortRange.parse(destinationPort));
    }

    /** Öncelik 1'deki varsayılan politika kuralı mı? Bu kural çakışma denetimine katılmaz. */
    public boolean isDefaultPolicy() {
        return priority == DEFAULT_POLICY_PRIORITY;
    }

    /** Kısa, okunabilir gösterim: "#r1 [1100] izin 10.0.3.0/24 → 10.0.1.10/32 tcp 443". */
    public String describe() {
        String port = protocol.hasPorts() ? " " + destinationPort : "";
        return "#" + id + " [" + priority + "] " + action.irValue() + " " + source + " → " + destination
                + " " + protocol.irValue() + port;
    }
}
