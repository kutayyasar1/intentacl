package com.intentacl.conflict;

/**
 * Desteklenen çakışma türleri ve varsayılan ciddiyetleri (SRS Çizelge 2.9).
 */
public enum ConflictType {
    /** Aynı öncelik, kesişen eşleşme alanı, farklı eylem. */
    DIRECT_CONTRADICTION("Doğrudan çelişki", Severity.BLOCKING),
    /** Düşük öncelikli kural, yüksek öncelikli ve farklı eylemli bir kural tarafından tamamen kapsanıyor. */
    SHADOWING("Gölgeleme", Severity.BLOCKING),
    /** Ret kuralı, yöneticinin tanımladığı korunan bir akışla kesişiyor. */
    PROTECTED_FLOW_VIOLATION("Korunan akış ihlali", Severity.BLOCKING),
    /** Kural, aynı eylemli başka bir kural tarafından etkisiz kılınıyor; kaldırılması davranışı değiştirmez. */
    REDUNDANCY("Gereksizlik", Severity.WARNING),
    /** Kısmi kesişim, hiçbiri diğerini kapsamıyor, eylemler farklı. */
    CORRELATION("Korelasyon", Severity.WARNING),
    /** Yüksek öncelikli kural, düşük öncelikli ve farklı eylemli kuralın özel bir alt kümesi (bilinçli istisna). */
    GENERALIZATION("Genelleme", Severity.INFO);

    private final String displayName;
    private final Severity defaultSeverity;

    ConflictType(String displayName, Severity defaultSeverity) {
        this.displayName = displayName;
        this.defaultSeverity = defaultSeverity;
    }

    /** Arayüzde gösterilecek Türkçe ad. */
    public String displayName() {
        return displayName;
    }

    public Severity defaultSeverity() {
        return defaultSeverity;
    }
}
