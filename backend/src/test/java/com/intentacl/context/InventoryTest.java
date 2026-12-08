package com.intentacl.context;

import com.intentacl.rule.IpPrefix;
import com.intentacl.rule.PortRange;
import com.intentacl.rule.Protocol;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InventoryTest {

    static Inventory sample() {
        return new Inventory(List.of(
                new InventoryObject("guest_net", InventoryObjectType.SUBNET, "10.0.3.0/24", "misafir Wi-Fi ağı"),
                new InventoryObject("mgmt_net", InventoryObjectType.SUBNET, "10.0.9.0/24", "yönetim ağı"),
                new InventoryObject("server_net", InventoryObjectType.SUBNET, "10.0.1.0/24", "sunucu ağı"),
                new InventoryObject("web_server", InventoryObjectType.HOST, "10.0.1.10", "web sunucusu"),
                new InventoryObject("accounting", InventoryObjectType.HOST, "10.0.2.10", "muhasebe sunucusu"),
                new InventoryObject("https", InventoryObjectType.SERVICE, "tcp/443", "HTTPS"),
                new InventoryObject("dns", InventoryObjectType.SERVICE, "udp/53", "DNS"),
                new InventoryObject("web_alt", InventoryObjectType.SERVICE, "tcp/8000-8080", "alternatif web portları")));
    }

    @Test
    void resolvesAddressesAndServices() {
        Inventory inv = sample();
        assertEquals(IpPrefix.parse("10.0.3.0/24"), inv.resolveAddress("guest_net").orElseThrow());
        assertEquals(IpPrefix.parse("10.0.1.10/32"), inv.resolveAddress("web_server").orElseThrow());
        assertTrue(inv.resolveAddress("https").isEmpty());
        assertTrue(inv.resolveAddress("unknown").isEmpty());

        ServiceDefinition https = inv.resolveService("https").orElseThrow();
        assertEquals(Protocol.TCP, https.protocol());
        assertEquals(new PortRange(443, 443), https.ports());
        assertEquals(new PortRange(8000, 8080), inv.resolveService("web_alt").orElseThrow().ports());
        assertEquals(Protocol.UDP, inv.resolveService("dns").orElseThrow().protocol());
        assertTrue(inv.resolveService("guest_net").isEmpty());
    }

    @Test
    void ownerOfReturnsNarrowestContainingObject() {
        // SRS FR-18
        Inventory inv = sample();
        assertEquals("web_server", inv.ownerOf(IpPrefix.parse("10.0.1.10/32")).orElseThrow().name());
        assertEquals("server_net", inv.ownerOf(IpPrefix.parse("10.0.1.20/32")).orElseThrow().name());
        assertEquals("guest_net", inv.ownerOf(IpPrefix.parse("10.0.3.0/25")).orElseThrow().name());
        assertTrue(inv.ownerOf(IpPrefix.parse("192.168.1.0/24")).isEmpty());
        assertTrue(inv.ownerOf(IpPrefix.parse("10.0.0.0/16")).isEmpty());
    }

    @Test
    void rejectsInvalidObjects() {
        assertThrows(IllegalArgumentException.class,
                () -> new InventoryObject("Guest_Net", InventoryObjectType.SUBNET, "10.0.3.0/24", ""));
        assertThrows(IllegalArgumentException.class,
                () -> new InventoryObject("any", InventoryObjectType.SUBNET, "10.0.3.0/24", ""));
        assertThrows(IllegalArgumentException.class,
                () -> new InventoryObject("web", InventoryObjectType.HOST, "10.0.1.0/24", ""));
        assertThrows(IllegalArgumentException.class,
                () -> new InventoryObject("net", InventoryObjectType.SUBNET, "10.0.3.5/24", ""));
        assertThrows(IllegalArgumentException.class,
                () -> new InventoryObject("ping", InventoryObjectType.SERVICE, "icmp/any", ""));
        assertThrows(IllegalArgumentException.class,
                () -> new InventoryObject("web", InventoryObjectType.SERVICE, "443", ""));
        assertThrows(IllegalArgumentException.class,
                () -> new InventoryObject("web", InventoryObjectType.SERVICE, "tcp/any", ""));
        assertThrows(IllegalArgumentException.class, () -> new Inventory(List.of(
                new InventoryObject("a_net", InventoryObjectType.SUBNET, "10.0.3.0/24", ""),
                new InventoryObject("a_net", InventoryObjectType.SUBNET, "10.0.4.0/24", ""))));
    }

    @Test
    void listsNamesByType() {
        Inventory inv = sample();
        assertEquals(List.of("dns", "https", "web_alt"), inv.namesOf(InventoryObjectType.SERVICE));
        assertEquals(List.of("accounting", "web_server"), inv.namesOf(InventoryObjectType.HOST));
        assertEquals(InventoryObjectType.SUBNET, InventoryObjectType.fromValue("alt_ag"));
    }
}
