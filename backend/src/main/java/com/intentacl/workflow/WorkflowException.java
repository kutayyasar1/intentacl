package com.intentacl.workflow;

/**
 * İş akışının kullanıcıya dönük hataları. REST katmanı her türü bir HTTP durumuna çevirir.
 */
public abstract sealed class WorkflowException extends RuntimeException
        permits WorkflowException.NotFound, WorkflowException.InvalidInput, WorkflowException.InvalidTransition,
        WorkflowException.NotAllowed {

    private static final long serialVersionUID = 1L;

    WorkflowException(String message) {
        super(message);
    }

    /** İstenen değişiklik kümesi yok (HTTP 404). */
    public static final class NotFound extends WorkflowException {
        private static final long serialVersionUID = 1L;

        NotFound(long id) {
            super("Değişiklik kümesi #" + id + " bulunamadı");
        }
    }

    /** İstekteki bir alan eksik ya da geçersiz (HTTP 400). */
    public static final class InvalidInput extends WorkflowException {
        private static final long serialVersionUID = 1L;

        public InvalidInput(String message) {
            super(message);
        }
    }

    /** İstenen geçiş kümenin şimdiki durumunda yapılamaz (HTTP 409). */
    public static final class InvalidTransition extends WorkflowException {
        private static final long serialVersionUID = 1L;

        public InvalidTransition(String message) {
            super(message);
        }
    }

    /** Kişinin bu işlemi yapmasına izin yok (ör. görevler ayrılığı); 403. */
    public static final class NotAllowed extends WorkflowException {
        private static final long serialVersionUID = 1L;

        NotAllowed(String message) {
            super(message);
        }
    }
}
