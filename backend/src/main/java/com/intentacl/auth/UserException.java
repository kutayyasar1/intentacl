package com.intentacl.auth;

/** Kullanıcı yönetimi hataları; REST katmanı her türü bir HTTP durumuna çevirir. */
public abstract sealed class UserException extends RuntimeException
        permits UserException.NotFound, UserException.InvalidInput, UserException.Conflict {

    private static final long serialVersionUID = 1L;

    UserException(String message) {
        super(message);
    }

    /** 404 */
    public static final class NotFound extends UserException {
        private static final long serialVersionUID = 1L;

        NotFound(String message) {
            super(message);
        }
    }

    /** 400 */
    public static final class InvalidInput extends UserException {
        private static final long serialVersionUID = 1L;

        public InvalidInput(String message) {
            super(message);
        }
    }

    /** 409 */
    public static final class Conflict extends UserException {
        private static final long serialVersionUID = 1L;

        Conflict(String message) {
            super(message);
        }
    }
}
