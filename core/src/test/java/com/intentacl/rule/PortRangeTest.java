package com.intentacl.rule;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PortRangeTest {

    @Test
    void parsesSinglePortRangeAndAny() {
        assertEquals(new PortRange(443, 443), PortRange.parse("443"));
        assertEquals(new PortRange(8000, 8080), PortRange.parse("8000-8080"));
        assertEquals(PortRange.ANY, PortRange.parse("any"));
        assertEquals(PortRange.ANY, PortRange.parse("1-65535"));
        assertEquals("443", PortRange.parse("443").toString());
        assertEquals("8000-8080", PortRange.parse("8000-8080").toString());
        assertEquals("any", PortRange.ANY.toString());
    }

    @Test
    void rejectsInvalidValues() {
        // SRS FR-16: 1–65535 aralığı, başlangıç bitişten büyük olamaz
        assertThrows(IllegalArgumentException.class, () -> PortRange.parse("0"));
        assertThrows(IllegalArgumentException.class, () -> PortRange.parse("70000"));
        assertThrows(IllegalArgumentException.class, () -> PortRange.parse("8080-8000"));
        assertThrows(IllegalArgumentException.class, () -> PortRange.parse("http"));
        assertThrows(IllegalArgumentException.class, () -> PortRange.parse(""));
    }

    @Test
    void containmentAndIntersection() {
        PortRange web = PortRange.parse("8000-8080");
        PortRange single = PortRange.parse("8010");
        PortRange other = PortRange.parse("9000-9100");

        assertTrue(PortRange.ANY.contains(web));
        assertTrue(web.contains(single));
        assertFalse(single.contains(web));
        assertTrue(web.intersects(PortRange.parse("8080-8090")));
        assertEquals(new PortRange(8080, 8080), web.intersection(PortRange.parse("8080-8090")));
        assertNull(web.intersection(other));
    }
}
