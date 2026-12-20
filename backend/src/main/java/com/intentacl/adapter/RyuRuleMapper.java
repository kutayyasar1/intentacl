package com.intentacl.adapter;

import com.intentacl.rule.AclRule;
import com.intentacl.rule.Action;
import com.intentacl.rule.IpPrefix;
import com.intentacl.rule.PortRange;
import com.intentacl.rule.Protocol;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ara temsil ile Ryu {@code rest_firewall} alanları arasındaki dönüşüm (SDD Çizelge 4.5).
 * Bu sınıf saftır: HTTP bilmez, durum tutmaz; bu yüzden dosya tabanlı test vakalarıyla
 * doğrudan sınanabilir ({@code datasets/bagdastirici/}).
 *
 * <p>Dönüşüm kuralları docs/ryu-deneme-notlari.md 6.5 bölümünden gelir:
 * <ul>
 *   <li>Her kurala {@code dl_type=IPv4} eklenir; aksi hâlde kaynağı ve hedefi "any" olan kurallar
 *       {@code no dl_type was specified} hatasıyla reddedilir.</li>
 *   <li>"any" olan alanlar hiç gönderilmez.</li>
 *   <li>{@code tp_dst} tek port kabul eder; port aralığı port başına bir kurala bölünür.</li>
 *   <li>Ryu'dan okunan adresler CIDR'e çevrilir: {@code 10.0.3.0/255.255.255.0} → {@code 10.0.3.0/24},
 *       {@code 10.0.1.10} → {@code 10.0.1.10/32}.</li>
 * </ul>
 */
public final class RyuRuleMapper {

    static final String DL_TYPE = "dl_type";
    static final String DL_TYPE_IPV4 = "IPv4";
    static final String PRIORITY = "priority";
    static final String NW_SRC = "nw_src";
    static final String NW_DST = "nw_dst";
    static final String NW_PROTO = "nw_proto";
    static final String TP_DST = "tp_dst";
    static final String ACTIONS = "actions";
    static final String RULE_ID = "rule_id";

    private RyuRuleMapper() {
    }

    // ------------------------------------------------------------------ ara temsil → Ryu

    /**
     * Bir ara temsil kuralını, Ryu'ya gönderilecek istek gövdelerine çevirir.
     * Port aralığı içeren kurallar birden fazla gövde üretir (port başına bir tane).
     *
     * <p>Alan sırası sabittir; böylece aynı kural her zaman aynı gövdeyi üretir (NFR-REL-01).
     */
    public static List<Map<String, Object>> toRequests(AclRule rule) {
        List<Map<String, Object>> bodies = new ArrayList<>();
        for (Integer port : expandPorts(rule.protocol(), rule.destinationPort())) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put(PRIORITY, Integer.toString(rule.priority()));
            body.put(DL_TYPE, DL_TYPE_IPV4);
            if (!rule.source().isAny()) {
                body.put(NW_SRC, rule.source().toString());
            }
            if (!rule.destination().isAny()) {
                body.put(NW_DST, rule.destination().toString());
            }
            if (rule.protocol() != Protocol.ANY) {
                body.put(NW_PROTO, rule.protocol().name());
            }
            if (port != null) {
                body.put(TP_DST, Integer.toString(port));
            }
            body.put(ACTIONS, rule.action() == Action.ALLOW ? "ALLOW" : "DENY");
            bodies.add(body);
        }
        return List.copyOf(bodies);
    }

    /**
     * Kuralın denetleyicide duracağı hâlleri: port aralığı içeren kural port başına bir kurala bölünür
     * ({@link #toRequests} gibi); öteki kurallar olduğu gibi döner. Ağdan okunan kurallar bu hâlleriyle
     * karşılaştırılır.
     */
    public static List<AclRule> expand(AclRule rule) {
        List<Integer> ports = expandPorts(rule.protocol(), rule.destinationPort());
        if (ports.size() == 1) {
            return List.of(rule);
        }
        return ports.stream().map(p -> new AclRule(rule.id(), rule.priority(), rule.action(), rule.source(),
                rule.destination(), rule.protocol(), new PortRange(p, p))).toList();
    }

    /**
     * Kuralın kaçlı porta bölüneceğini verir. Port anlamsızsa ya da "any" ise tek elemanlı
     * {@code [null]} döner (yani {@code tp_dst} gönderilmez).
     */
    static List<Integer> expandPorts(Protocol protocol, PortRange port) {
        if (!protocol.hasPorts() || port.isAny()) {
            return Collections.singletonList(null);
        }
        List<Integer> ports = new ArrayList<>(port.to() - port.from() + 1);
        for (int p = port.from(); p <= port.to(); p++) {
            ports.add(p);
        }
        return ports;
    }

    /**
     * Varsayılan politika kuralı: öncelik 1, bütün IPv4 trafiğine izin (SRS 1.1.8).
     * {@link #toRequests} bunu {@code {"priority":"1","dl_type":"IPv4","actions":"ALLOW"}} gövdesine
     * çevirir; docs/ryu-deneme-notlari.md 3.4'te elle doğrulanan gövdenin aynısıdır.
     *
     * <p>Çakışma denetimine katılmaz ({@link AclRule#isDefaultPolicy()}).
     */
    public static final AclRule DEFAULT_POLICY = new AclRule("varsayilan",
            AclRule.DEFAULT_POLICY_PRIORITY, Action.ALLOW, IpPrefix.ANY, IpPrefix.ANY,
            Protocol.ANY, PortRange.ANY);

    // ------------------------------------------------------------------ Ryu → ara temsil

    /**
     * Ryu'nun {@code GET /firewall/rules/...} çıktısındaki tek bir kuralı ara temsile çevirir.
     * Kuralın kimliği {@code rule_id} değerinin metin hâlidir.
     *
     * @throws IllegalArgumentException alanlar beklenen biçimde değilse
     */
    public static ControllerRule fromListEntry(String switchId, Map<String, Object> entry) {
        int ruleId = intValue(entry, RULE_ID);
        int priority = intValue(entry, PRIORITY);
        String actions = stringValue(entry, ACTIONS);
        Action action = switch (actions.toUpperCase(java.util.Locale.ROOT)) {
            case "ALLOW" -> Action.ALLOW;
            case "DENY" -> Action.DENY;
            default -> throw new IllegalArgumentException("Bilinmeyen actions değeri: " + actions);
        };
        IpPrefix source = toPrefix(entry.get(NW_SRC), NW_SRC);
        IpPrefix destination = toPrefix(entry.get(NW_DST), NW_DST);
        Protocol protocol = entry.containsKey(NW_PROTO)
                ? Protocol.fromIr(stringValue(entry, NW_PROTO))
                : Protocol.ANY;
        PortRange port = PortRange.ANY;
        if (entry.containsKey(TP_DST)) {
            if (!protocol.hasPorts()) {
                throw new IllegalArgumentException(
                        "tp_dst var ama protokol port kabul etmiyor: " + protocol.irValue());
            }
            int p = intValue(entry, TP_DST);
            port = new PortRange(p, p);
        }
        AclRule rule = new AclRule(Integer.toString(ruleId), priority, action, source, destination, protocol, port);
        return new ControllerRule(switchId, ruleId, rule);
    }

    /**
     * Ryu'nun yazdığı adres değerini CIDR önekine çevirir.
     * Alan yoksa (yani {@code null}) "any" demektir.
     */
    static IpPrefix toPrefix(Object value, String field) {
        if (value == null) {
            return IpPrefix.ANY;
        }
        if (!(value instanceof String text)) {
            throw new IllegalArgumentException(field + " metin olmalı: " + value);
        }
        String v = text.trim();
        int slash = v.indexOf('/');
        if (slash < 0) {
            return IpPrefix.parse(v + "/32");
        }
        String maskPart = v.substring(slash + 1);
        if (!maskPart.contains(".")) {
            return IpPrefix.parse(v);
        }
        return IpPrefix.parse(v.substring(0, slash) + "/" + prefixLength(maskPart));
    }

    /** "255.255.255.0" → 24. Bitişik olmayan maskeler kabul edilmez. */
    static int prefixLength(String netmask) {
        String[] parts = netmask.split("\\.", -1);
        if (parts.length != 4) {
            throw new IllegalArgumentException("Geçersiz ağ maskesi: " + netmask);
        }
        long mask = 0;
        for (String part : parts) {
            int octet;
            try {
                octet = Integer.parseInt(part);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Geçersiz ağ maskesi: " + netmask, e);
            }
            if (octet < 0 || octet > 255) {
                throw new IllegalArgumentException("Geçersiz ağ maskesi: " + netmask);
            }
            mask = (mask << 8) | octet;
        }
        int length = Long.bitCount(mask);
        long expected = length == 0 ? 0L : (0xFFFF_FFFFL << (32 - length)) & 0xFFFF_FFFFL;
        if (mask != expected) {
            throw new IllegalArgumentException("Ağ maskesi bitişik değil: " + netmask);
        }
        return length;
    }

    // ------------------------------------------------------------------ sapma denetimi

    /**
     * Kuralın içerik anahtarı: kimlik dışındaki bütün alanlar. Sapma denetimi (SRS FR-35)
     * kuralları numaraya göre değil içeriğe göre eşleştirir; Ryu yeniden başlatıldığında
     * numaralar değişir (docs/ryu-deneme-notlari.md 6.5/4).
     */
    public static String contentKey(AclRule rule) {
        return rule.priority() + "|" + rule.action().irValue() + "|" + rule.source() + "|"
                + rule.destination() + "|" + rule.protocol().irValue() + "|" + rule.destinationPort();
    }

    // ------------------------------------------------------------------ yardımcılar

    private static int intValue(Map<String, Object> m, String key) {
        Object v = m.get(key);
        if (v instanceof Number n) {
            return n.intValue();
        }
        if (v instanceof String s) {
            try {
                return Integer.parseInt(s.trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(key + " sayı olmalı: " + s, e);
            }
        }
        throw new IllegalArgumentException(key + " alanı eksik veya sayı değil: " + v);
    }

    private static String stringValue(Map<String, Object> m, String key) {
        Object v = m.get(key);
        if (v instanceof String s && !s.isBlank()) {
            return s;
        }
        throw new IllegalArgumentException(key + " alanı eksik veya metin değil: " + v);
    }
}
