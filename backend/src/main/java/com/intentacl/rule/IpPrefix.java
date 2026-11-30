package com.intentacl.rule;

/**
 * IPv4 öneki. Çakışma denetiminde tamsayı aralığı olarak kullanılır (SDD 5.5):
 * 10.0.3.0/24 → [167773952, 167774207].
 *
 * <p>İki IPv4 öneki ya iç içedir ya da tamamen ayrıktır; bu nedenle iki önekin kesişimi
 * her zaman yine bir önektir (küçük olanı).
 *
 * @param first  aralığın ilk adresi (dahil)
 * @param last   aralığın son adresi (dahil)
 * @param length önek uzunluğu (0–32)
 */
public record IpPrefix(long first, long last, int length) {

    private static final long MAX = 0xFFFF_FFFFL;

    /** "any" karşılığı: 0.0.0.0/0. */
    public static final IpPrefix ANY = new IpPrefix(0, MAX, 0);

    public IpPrefix {
        if (length < 0 || length > 32) {
            throw new IllegalArgumentException("Önek uzunluğu 0–32 olmalı: " + length);
        }
        if (first < 0 || last > MAX || first > last) {
            throw new IllegalArgumentException("Geçersiz adres aralığı");
        }
    }

    /**
     * "any", "10.0.3.0/24" veya "10.0.1.10" (yani /32) biçimindeki değeri ayrıştırır.
     * Ağ adresi önekle hizalı değilse (ör. 10.0.3.5/24) hata verir.
     */
    public static IpPrefix parse(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Adres boş olamaz");
        }
        String v = value.trim();
        if (v.equalsIgnoreCase("any")) {
            return ANY;
        }
        String addressPart = v;
        int len = 32;
        int slash = v.indexOf('/');
        if (slash >= 0) {
            addressPart = v.substring(0, slash);
            try {
                len = Integer.parseInt(v.substring(slash + 1));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Geçersiz önek uzunluğu: " + v);
            }
            if (len < 0 || len > 32) {
                throw new IllegalArgumentException("Önek uzunluğu 0–32 olmalı: " + v);
            }
        }
        long address = parseAddress(addressPart, v);
        long mask = len == 0 ? 0 : (MAX << (32 - len)) & MAX;
        if ((address & ~mask & MAX) != 0) {
            throw new IllegalArgumentException(
                    "Ağ adresi önekle hizalı değil: " + v + " (beklenen: " + format(address & mask) + "/" + len + ")");
        }
        long first = address & mask;
        long last = first | (~mask & MAX);
        return new IpPrefix(first, last, len);
    }

    private static long parseAddress(String text, String original) {
        String[] parts = text.split("\\.", -1);
        if (parts.length != 4) {
            throw new IllegalArgumentException("Geçersiz IPv4 adresi: " + original);
        }
        long result = 0;
        for (String part : parts) {
            if (part.isEmpty() || part.length() > 3 || !part.chars().allMatch(Character::isDigit)) {
                throw new IllegalArgumentException("Geçersiz IPv4 adresi: " + original);
            }
            int octet = Integer.parseInt(part);
            if (octet > 255) {
                throw new IllegalArgumentException("Geçersiz IPv4 adresi: " + original);
            }
            result = (result << 8) | octet;
        }
        return result;
    }

    private static String format(long address) {
        return ((address >> 24) & 0xFF) + "." + ((address >> 16) & 0xFF) + "."
                + ((address >> 8) & 0xFF) + "." + (address & 0xFF);
    }

    public boolean isAny() {
        return length == 0;
    }

    /** Bu önek diğerini tamamen kapsıyor mu? */
    public boolean contains(IpPrefix other) {
        return first <= other.first && other.last <= last;
    }

    public boolean intersects(IpPrefix other) {
        return first <= other.last && other.first <= last;
    }

    /** Kesişim; kesişim yoksa {@code null}. */
    public IpPrefix intersection(IpPrefix other) {
        if (!intersects(other)) {
            return null;
        }
        return length >= other.length ? this : other;
    }

    /** CIDR gösterimi ("10.0.3.0/24") veya "any". */
    @Override
    public String toString() {
        return isAny() ? "any" : format(first) + "/" + length;
    }
}
