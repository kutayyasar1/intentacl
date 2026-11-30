package com.intentacl.rule;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IpPrefixTest {

    @Test
    void parsesCidrToIntegerRange() {
        // 10.0.3.0 = 10*2^24 + 3*256 = 167772928.
        // Not: SDD 1.0, 5.5'teki örnekte [167773952, 167774207] yazıyor; bu 10.0.7.0/24'tür (SDD'de düzeltilmeli).
        IpPrefix p = IpPrefix.parse("10.0.3.0/24");
        assertEquals(167772928L, p.first());
        assertEquals(167773183L, p.last());
        assertEquals(24, p.length());
        assertEquals("10.0.3.0/24", p.toString());
    }

    @Test
    void addressWithoutLengthIsSlash32() {
        IpPrefix p = IpPrefix.parse("10.0.1.10");
        assertEquals(32, p.length());
        assertEquals(p.first(), p.last());
        assertEquals("10.0.1.10/32", p.toString());
    }

    @Test
    void anyCoversWholeAddressSpace() {
        IpPrefix any = IpPrefix.parse("any");
        assertTrue(any.isAny());
        assertEquals(0L, any.first());
        assertEquals(0xFFFF_FFFFL, any.last());
        assertEquals("any", any.toString());
        assertEquals(IpPrefix.ANY, IpPrefix.parse("0.0.0.0/0"));
    }

    @Test
    void rejectsInvalidValues() {
        assertThrows(IllegalArgumentException.class, () -> IpPrefix.parse("10.0.3.5/24"));   // hizalı değil
        assertThrows(IllegalArgumentException.class, () -> IpPrefix.parse("10.0.3.0/33"));
        assertThrows(IllegalArgumentException.class, () -> IpPrefix.parse("10.0.256.0/24"));
        assertThrows(IllegalArgumentException.class, () -> IpPrefix.parse("10.0.3/24"));
        assertThrows(IllegalArgumentException.class, () -> IpPrefix.parse("abc"));
        assertThrows(IllegalArgumentException.class, () -> IpPrefix.parse(""));
        assertThrows(IllegalArgumentException.class, () -> IpPrefix.parse("10.0.3.0/x"));
    }

    @Test
    void containmentAndIntersection() {
        IpPrefix net16 = IpPrefix.parse("10.0.0.0/16");
        IpPrefix net24 = IpPrefix.parse("10.0.3.0/24");
        IpPrefix host = IpPrefix.parse("10.0.3.15/32");
        IpPrefix other = IpPrefix.parse("192.168.1.0/24");

        assertTrue(net16.contains(net24));
        assertTrue(net24.contains(host));
        assertFalse(net24.contains(net16));
        assertTrue(net16.intersects(host));
        assertFalse(net24.intersects(other));

        assertEquals(net24, net16.intersection(net24));
        assertEquals(net24, net24.intersection(net16));
        assertNull(net24.intersection(other));
    }
}
