package com.intentacl.adapter;

/**
 * Denetleyiciye yapılan bir çağrı başarısız olduğunda atılır. Başarısızlığın ayrıntısı
 * {@link #call()} içindeki kayıttadır; uygulama orkestratörü (YB-11) geri alma kararını buna
 * göre verir (SRS FR-33, FR-34).
 *
 * <p>{@link #reachable()}, denetleyiciye hiç ulaşılamadığını (bağlantı hatası veya zaman aşımı)
 * ayırt eder: bu durumda değişiklik kümesi ONAYLANDI durumunda bırakılır ve yeniden denenir
 * (SRS FR-34, SDD Çizelge 4.2).
 */
public class ControllerException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient ControllerCall call;
    private final boolean reachable;

    public ControllerException(String message, ControllerCall call, boolean reachable, Throwable cause) {
        super(message, cause);
        this.call = call;
        this.reachable = reachable;
    }

    public ControllerException(String message, ControllerCall call) {
        this(message, call, true, null);
    }

    /** Başarısız çağrının kaydı; {@code null} olmaz. */
    public ControllerCall call() {
        return call;
    }

    /** Denetleyiciye ulaşılabildi mi? {@code false} ise istek hiç işlenmedi. */
    public boolean reachable() {
        return reachable;
    }
}
