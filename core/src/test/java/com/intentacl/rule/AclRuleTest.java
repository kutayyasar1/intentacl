package com.intentacl.rule;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AclRuleTest {

    @Test
    void createsRuleFromIrValues() {
        AclRule r = AclRule.of("r1", 1100, "izin", "10.0.3.0/24", "10.0.1.10/32", "tcp", "443");
        assertEquals(Action.ALLOW, r.action());
        assertEquals(Protocol.TCP, r.protocol());
        assertEquals(new PortRange(443, 443), r.destinationPort());
        assertEquals("#r1 [1100] izin 10.0.3.0/24 → 10.0.1.10/32 tcp 443", r.describe());
    }

    @Test
    void portIsOnlyAllowedForTcpAndUdp() {
        // SRS FR-17
        assertThrows(IllegalArgumentException.class,
                () -> AclRule.of("r1", 100, "ret", "any", "any", "icmp", "80"));
        assertThrows(IllegalArgumentException.class,
                () -> AclRule.of("r1", 100, "ret", "any", "any", "any", "443"));
        AclRule icmp = AclRule.of("r2", 100, "ret", "any", "any", "icmp", "any");
        assertTrue(icmp.destinationPort().isAny());
    }

    @Test
    void rejectsInvalidPriorityActionAndProtocol() {
        assertThrows(IllegalArgumentException.class,
                () -> AclRule.of("r1", 0, "izin", "any", "any", "any", "any"));
        assertThrows(IllegalArgumentException.class,
                () -> AclRule.of("r1", 65534, "izin", "any", "any", "any", "any"));
        assertThrows(IllegalArgumentException.class,
                () -> AclRule.of("r1", 100, "allow", "any", "any", "any", "any"));
        assertThrows(IllegalArgumentException.class,
                () -> AclRule.of("r1", 100, "izin", "any", "any", "gre", "any"));
    }

    @Test
    void priorityOneIsTheDefaultPolicy() {
        assertTrue(AclRule.of("d", 1, "izin", "any", "any", "any", "any").isDefaultPolicy());
        assertFalse(AclRule.of("r", 2, "izin", "any", "any", "any", "any").isDefaultPolicy());
    }
}
