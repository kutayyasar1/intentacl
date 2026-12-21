package com.intentacl.api;

import java.util.List;

/**
 * REST isteklerinin gövdeleri. Niyeti giren ve karar veren kişi gövdede yazılmaz: oturum açmış
 * kullanıcıdır (YB-03).
 */
public final class ApiRequests {

    private ApiRequests() {
    }

    /** {@code POST /api/intents} */
    public record IntentRequest(String text) {
    }

    /**
     * {@code POST /api/change-sets/{id}/approve}, {@code /reject} ve {@code /revise}; ret ve düzeltmede
     * {@code note} gerekçedir, onayda isteğe bağlı nottur.
     */
    /** Ağdaki bir kuralın kaldırılması: ağ durumu ekranındaki kimliği ve gerekçe. */
    public record RemovalRequest(String controllerId, String reason) {
    }

    public record DecisionRequest(String note) {
    }

    /** {@code POST /api/auth/login} */
    public record LoginRequest(String username, String password) {
    }

    /** {@code POST /api/auth/password}: kendi parolasını değiştirme. */
    public record PasswordChangeRequest(String currentPassword, String newPassword) {
    }

    /** {@code POST /api/users} */
    public record NewUserRequest(String username, String password, List<String> roles) {
    }

    /** {@code PUT /api/users/{name}/roles} */
    public record RolesRequest(List<String> roles) {
    }

    /** {@code PUT /api/users/{name}/enabled} */
    public record EnabledRequest(Boolean enabled) {
    }

    /** {@code PUT /api/users/{name}/password}: yöneticinin parolayı yeniden belirlemesi. */
    public record PasswordResetRequest(String newPassword) {
    }
}
