package com.intentacl.api;

/** REST isteklerinin gövdeleri. Kullanıcı ve rol birimi (YB-03) gelene kadar kişi adı gövdede yazılır. */
public final class ApiRequests {

    private ApiRequests() {
    }

    /** {@code POST /api/intents} */
    public record IntentRequest(String text, String submittedBy) {
    }

    /** {@code POST /api/change-sets/{id}/approve} ve {@code /reject}; retde {@code note} gerekçedir. */
    public record DecisionRequest(String actor, String note) {
    }
}
