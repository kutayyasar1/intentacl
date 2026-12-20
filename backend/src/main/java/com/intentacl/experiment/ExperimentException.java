package com.intentacl.experiment;

/** Deney isteğinin reddedilme nedenleri (UI-11). */
public abstract class ExperimentException extends RuntimeException {

    protected ExperimentException(String message) {
        super(message);
    }

    /** Geçersiz istek. */
    public static final class Invalid extends ExperimentException {
        public Invalid(String message) {
            super(message);
        }
    }

    /** Aynı anda yalnızca bir deney çalışır. */
    public static final class Busy extends ExperimentException {
        public Busy(String message) {
            super(message);
        }
    }

    /** Test kümesi okunamıyor: sunucu tarafı sorun (ayrıntı sunucu günlüğünde). */
    public static final class Unavailable extends ExperimentException {
        public Unavailable(String message) {
            super(message);
        }
    }

    /** Böyle bir deney yok. */
    public static final class NotFound extends ExperimentException {
        public NotFound(String message) {
            super(message);
        }
    }
}
