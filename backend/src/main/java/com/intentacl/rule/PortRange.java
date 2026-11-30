package com.intentacl.rule;

/**
 * Hedef port aralığı. Ara temsilde "443", "8000-8080" veya "any" olarak yazılır.
 * "any" ve "1-65535" aynı kabul edilir.
 *
 * @param from ilk port (dahil)
 * @param to   son port (dahil)
 */
public record PortRange(int from, int to) {

    public static final int MIN_PORT = 1;
    public static final int MAX_PORT = 65535;

    /** "any" karşılığı. */
    public static final PortRange ANY = new PortRange(MIN_PORT, MAX_PORT);

    public PortRange {
        if (from < MIN_PORT || to > MAX_PORT) {
            throw new IllegalArgumentException("Port değerleri 1–65535 aralığında olmalı: " + from + "-" + to);
        }
        if (from > to) {
            throw new IllegalArgumentException("Port aralığında başlangıç bitişten büyük olamaz: " + from + "-" + to);
        }
    }

    public static PortRange parse(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Port boş olamaz");
        }
        String v = value.trim();
        if (v.equalsIgnoreCase("any")) {
            return ANY;
        }
        try {
            int dash = v.indexOf('-');
            if (dash < 0) {
                int p = Integer.parseInt(v);
                return new PortRange(p, p);
            }
            return new PortRange(Integer.parseInt(v.substring(0, dash).trim()),
                    Integer.parseInt(v.substring(dash + 1).trim()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Geçersiz port: " + v);
        }
    }

    public boolean isAny() {
        return from == MIN_PORT && to == MAX_PORT;
    }

    public boolean contains(PortRange other) {
        return from <= other.from && other.to <= to;
    }

    public boolean intersects(PortRange other) {
        return from <= other.to && other.from <= to;
    }

    public PortRange intersection(PortRange other) {
        if (!intersects(other)) {
            return null;
        }
        return new PortRange(Math.max(from, other.from), Math.min(to, other.to));
    }

    @Override
    public String toString() {
        if (isAny()) {
            return "any";
        }
        return from == to ? Integer.toString(from) : from + "-" + to;
    }
}
