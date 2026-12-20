package com.intentacl.context;

/** Envanter değişikliğinin reddedilme nedenleri. */
public abstract class InventoryException extends RuntimeException {

    protected InventoryException(String message) {
        super(message);
    }

    /** Geçersiz nesne, yinelenen ad, korunan akışın kullandığı adın silinmesi gibi. */
    public static final class Invalid extends InventoryException {
        public Invalid(String message) {
            super(message);
        }
    }

    /** Değişiklik eski bir sürümün üzerine yapılmak istendi (başka bir yönetici araya girdi). */
    public static final class Conflict extends InventoryException {
        public Conflict(String message) {
            super(message);
        }
    }
}
