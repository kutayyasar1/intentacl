package com.intentacl.rule;

/**
 * ACL kuralının eylemi. Ara temsilde "izin" / "ret" olarak yazılır (SRS Çizelge 2.5).
 */
public enum Action {
    ALLOW("izin"),
    DENY("ret");

    private final String irValue;

    Action(String irValue) {
        this.irValue = irValue;
    }

    /** Ara temsildeki karşılığı ("izin" veya "ret"). */
    public String irValue() {
        return irValue;
    }

    /** "izin" / "ret" değerini eyleme çevirir. */
    public static Action fromIr(String value) {
        if (value == null) {
            throw new IllegalArgumentException("eylem boş olamaz");
        }
        for (Action a : values()) {
            if (a.irValue.equalsIgnoreCase(value.trim())) {
                return a;
            }
        }
        throw new IllegalArgumentException("Geçersiz eylem: " + value + " (izin veya ret olmalı)");
    }
}
