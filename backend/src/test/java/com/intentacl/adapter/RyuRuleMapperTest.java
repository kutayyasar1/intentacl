package com.intentacl.adapter;

import com.intentacl.rule.AclRule;
import com.intentacl.rule.IpPrefix;
import com.intentacl.rule.PortRange;
import com.intentacl.rule.Protocol;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Ara temsil ↔ rest_firewall dönüşümünün birim testleri (SDD Çizelge 4.5).
 * Uçtan uca dönüşüm vakaları {@code datasets/bagdastirici/} altındadır; burada yalnızca
 * dosyadan sınanması zor olan sınır durumları var.
 */
class RyuRuleMapperTest {

    @Test
    @DisplayName("Alan sırası sabittir: aynı kural her zaman aynı gövdeyi üretir (NFR-REL-01)")
    void requestFieldOrderIsFixed() {
        AclRule rule = AclRule.of("c1", 1100, "izin", "10.0.3.0/24", "10.0.1.10/32", "tcp", "443");
        List<String> keys = List.copyOf(RyuRuleMapper.toRequests(rule).get(0).keySet());
        assertEquals(List.of("priority", "dl_type", "nw_src", "nw_dst", "nw_proto", "tp_dst", "actions"), keys);
        assertEquals(RyuRuleMapper.toRequests(rule), RyuRuleMapper.toRequests(rule));
    }

    @Test
    @DisplayName("Port aralığı port başına bir isteğe bölünür (6.5/7)")
    void portRangeIsSplitPerPort() {
        AclRule rule = AclRule.of("c1", 1200, "izin", "any", "any", "tcp", "8000-8003");
        List<Map<String, Object>> requests = RyuRuleMapper.toRequests(rule);
        assertEquals(4, requests.size());
        assertEquals(List.of("8000", "8001", "8002", "8003"),
                requests.stream().map(r -> r.get("tp_dst")).toList());
    }

    @Test
    @DisplayName("\"any\" alanlar hiç gönderilmez, dl_type her zaman gönderilir (6.5/1)")
    void anyFieldsAreOmittedButDlTypeIsNot() {
        AclRule rule = AclRule.of("c1", 1000, "ret", "any", "any", "any", "any");
        Map<String, Object> body = RyuRuleMapper.toRequests(rule).get(0);
        assertEquals(Map.of("priority", "1000", "dl_type", "IPv4", "actions", "DENY"), body);
    }

    @Test
    @DisplayName("Varsayılan politika kuralı öncelik 1'de ve çakışma denetimine katılmaz")
    void defaultPolicyRule() {
        assertTrue(RyuRuleMapper.DEFAULT_POLICY.isDefaultPolicy());
        assertEquals(Map.of("priority", "1", "dl_type", "IPv4", "actions", "ALLOW"),
                RyuRuleMapper.toRequests(RyuRuleMapper.DEFAULT_POLICY).get(0));
    }

    @ParameterizedTest
    @CsvSource({
            "255.255.255.255, 32",
            "255.255.255.128, 25",
            "255.255.255.0, 24",
            "255.255.0.0, 16",
            "255.0.0.0, 8",
            "0.0.0.0, 0"
    })
    @DisplayName("Ağ maskesi önek uzunluğuna çevrilir (6.5/3)")
    void netmaskToPrefixLength(String netmask, int expected) {
        assertEquals(expected, RyuRuleMapper.prefixLength(netmask));
    }

    @ParameterizedTest
    @ValueSource(strings = {"255.0.255.0", "255.255.255", "255.255.255.256", "a.b.c.d", "255.255.255.1"})
    @DisplayName("Bitişik olmayan veya bozuk maske kabul edilmez")
    void invalidNetmaskIsRejected(String netmask) {
        assertThrows(IllegalArgumentException.class, () -> RyuRuleMapper.prefixLength(netmask));
    }

    @Test
    @DisplayName("Adres alanı yoksa \"any\", maskesizse /32 sayılır")
    void addressFieldForms() {
        assertEquals(IpPrefix.ANY, RyuRuleMapper.toPrefix(null, "nw_src"));
        assertEquals(IpPrefix.parse("10.0.1.10/32"), RyuRuleMapper.toPrefix("10.0.1.10", "nw_src"));
        assertEquals(IpPrefix.parse("10.0.3.0/24"), RyuRuleMapper.toPrefix("10.0.3.0/255.255.255.0", "nw_src"));
        assertEquals(IpPrefix.parse("10.0.3.0/24"), RyuRuleMapper.toPrefix("10.0.3.0/24", "nw_src"));
        assertThrows(IllegalArgumentException.class, () -> RyuRuleMapper.toPrefix(443, "nw_src"));
    }

    @Test
    @DisplayName("Listeleme girdisinde eksik veya bozuk alanlar hata verir")
    void listEntryValidation() {
        assertThrows(IllegalArgumentException.class, () -> RyuRuleMapper.fromListEntry("s1",
                Map.of("priority", 100, "actions", "ALLOW")));
        assertThrows(IllegalArgumentException.class, () -> RyuRuleMapper.fromListEntry("s1",
                Map.of("rule_id", 3, "priority", 100)));
        assertThrows(IllegalArgumentException.class, () -> RyuRuleMapper.fromListEntry("s1",
                Map.of("rule_id", 3, "priority", "yüz", "actions", "ALLOW")));
        // ICMP kuralında tp_dst olamaz
        assertThrows(IllegalArgumentException.class, () -> RyuRuleMapper.fromListEntry("s1",
                Map.of("rule_id", 3, "priority", 100, "actions", "ALLOW", "nw_proto", "ICMP", "tp_dst", 8)));
    }

    @Test
    @DisplayName("Metin olarak gelen sayılar da okunur")
    void numbersAsText() {
        ControllerRule rule = RyuRuleMapper.fromListEntry("s1",
                Map.of("rule_id", "3", "priority", "1100", "actions", "allow", "nw_proto", "TCP", "tp_dst", "443"));
        assertEquals(3, rule.ruleId());
        assertEquals(1100, rule.rule().priority());
        assertEquals(new PortRange(443, 443), rule.rule().destinationPort());
    }

    @Test
    @DisplayName("İçerik anahtarı kimliği içermez: sapma denetimi içeriğe göre eşleştirir (FR-35)")
    void contentKeyIgnoresId() {
        AclRule a = AclRule.of("3", 1100, "izin", "10.0.3.0/24", "10.0.1.10/32", "tcp", "443");
        AclRule b = AclRule.of("91", 1100, "izin", "10.0.3.0/24", "10.0.1.10/32", "tcp", "443");
        AclRule c = AclRule.of("3", 1100, "ret", "10.0.3.0/24", "10.0.1.10/32", "tcp", "443");
        assertEquals(RyuRuleMapper.contentKey(a), RyuRuleMapper.contentKey(b));
        assertTrue(!RyuRuleMapper.contentKey(a).equals(RyuRuleMapper.contentKey(c)));
    }

    @Test
    @DisplayName("Port anlamsızsa tek bir istek üretilir")
    void protocolsWithoutPorts() {
        assertEquals(1, RyuRuleMapper.expandPorts(Protocol.ICMP, PortRange.ANY).size());
        assertEquals(1, RyuRuleMapper.expandPorts(Protocol.ANY, PortRange.ANY).size());
        assertEquals(1, RyuRuleMapper.expandPorts(Protocol.TCP, PortRange.ANY).size());
        assertEquals(2, RyuRuleMapper.expandPorts(Protocol.TCP, PortRange.parse("80-81")).size());
    }
}
