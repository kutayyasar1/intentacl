package com.intentacl.validation;

/**
 * Ara temsildeki bir kuralın ağa ne yapacağı: eklenecek mi, mevcut bir kural mı kaldırılacak
 * (SRS FR-14). Alan ara temsilde isteğe bağlıdır; yazılmazsa {@link #ADD} kabul edilir.
 *
 * <p>Bu alan eklenmeden önce model bir silme niyetini ifade edemiyordu: kaldırılacak kuralı
 * listelemesi bekleniyor, ama aynı liste bir ekleme olarak da okunabiliyordu. Ölçümde silme
 * kalıbının doğruluğu bu yüzden %8,3'te kalmıştı.
 */
public enum RuleOperation {
    /** Kural ağa eklenecek. */
    ADD("ekle"),
    /** Ağdaki aynı içerikli kural kaldırılacak. */
    DELETE("sil");

    private final String irValue;

    RuleOperation(String irValue) {
        this.irValue = irValue;
    }

    /** Ara temsildeki değer ("ekle" / "sil"). */
    public String irValue() {
        return irValue;
    }

    /** Ara temsil değerinden çözer; tanınmayan değerde {@code null} döner. */
    public static RuleOperation fromIr(String value) {
        for (RuleOperation op : values()) {
            if (op.irValue.equals(value)) {
                return op;
            }
        }
        return null;
    }
}
