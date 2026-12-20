package com.intentacl.api;

import com.intentacl.adapter.ControllerException;
import com.intentacl.audit.AuditEventType;
import com.intentacl.audit.AuditTrail;
import com.intentacl.auth.UserException;
import com.intentacl.context.InventoryException;
import com.intentacl.experiment.ExperimentException;
import com.intentacl.llm.LlmSettingsException;
import com.intentacl.verification.VerificationException;
import com.intentacl.workflow.WorkflowException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.context.request.WebRequest;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Standart hata biçimi (RFC 9457 "problem details"): {@code type}, {@code title}, {@code status},
 * {@code detail}. Çerçevenin kendi hataları (bozuk JSON, eksik gövde, yanlış yöntem) da aynı
 * biçimde döner.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private final AuditTrail audit;

    ApiExceptionHandler() {
        this(AuditTrail.discarding());
    }

    @Autowired
    public ApiExceptionHandler(AuditTrail audit) {
        this.audit = audit;
    }

    @ExceptionHandler(WorkflowException.NotFound.class)
    ProblemDetail notFound(WorkflowException e) {
        return problem(HttpStatus.NOT_FOUND, "Bulunamadı", e.getMessage());
    }

    @ExceptionHandler(WorkflowException.InvalidInput.class)
    ProblemDetail invalidInput(WorkflowException e) {
        return problem(HttpStatus.BAD_REQUEST, "Geçersiz istek", e.getMessage());
    }

    @ExceptionHandler(WorkflowException.NotAllowed.class)
    ProblemDetail notAllowed(WorkflowException e, HttpServletRequest request) {
        // Rolü yeten ama kuralın izin vermediği istek (ör. görevler ayrılığı)
        audit.record(request.getRemoteUser(), request.getRemoteAddr(), AuditEventType.YETKISIZ_ISTEK,
                request.getMethod() + " " + request.getRequestURI(), e.getMessage());
        return problem(HttpStatus.FORBIDDEN, "İzin yok", e.getMessage());
    }

    @ExceptionHandler(UserException.NotFound.class)
    ProblemDetail userNotFound(UserException e) {
        return problem(HttpStatus.NOT_FOUND, "Bulunamadı", e.getMessage());
    }

    @ExceptionHandler(UserException.InvalidInput.class)
    ProblemDetail userInvalid(UserException e) {
        return problem(HttpStatus.BAD_REQUEST, "Geçersiz istek", e.getMessage());
    }

    @ExceptionHandler(UserException.Conflict.class)
    ProblemDetail userConflict(UserException e) {
        return problem(HttpStatus.CONFLICT, "Bu durumda yapılamaz", e.getMessage());
    }

    @ExceptionHandler(InventoryException.Invalid.class)
    ProblemDetail inventoryInvalid(InventoryException e) {
        return problem(HttpStatus.BAD_REQUEST, "Geçersiz envanter", e.getMessage());
    }

    @ExceptionHandler(InventoryException.Conflict.class)
    ProblemDetail inventoryConflict(InventoryException e) {
        return problem(HttpStatus.CONFLICT, "Envanter değişti", e.getMessage());
    }

    @ExceptionHandler(ExperimentException.Invalid.class)
    ProblemDetail experimentInvalid(ExperimentException e) {
        return problem(HttpStatus.BAD_REQUEST, "Deney başlatılamadı", e.getMessage());
    }

    @ExceptionHandler(ExperimentException.Busy.class)
    ProblemDetail experimentBusy(ExperimentException e) {
        return problem(HttpStatus.CONFLICT, "Deney çalışıyor", e.getMessage());
    }

    @ExceptionHandler(ExperimentException.Unavailable.class)
    ProblemDetail experimentUnavailable(ExperimentException e) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "Test kümesi okunamadı", e.getMessage());
    }

    @ExceptionHandler(ExperimentException.NotFound.class)
    ProblemDetail experimentNotFound(ExperimentException e) {
        return problem(HttpStatus.NOT_FOUND, "Deney bulunamadı", e.getMessage());
    }

    @ExceptionHandler(LlmSettingsException.Invalid.class)
    ProblemDetail settingsInvalid(LlmSettingsException e) {
        return problem(HttpStatus.BAD_REQUEST, "Geçersiz ayar", e.getMessage());
    }

    @ExceptionHandler(LlmSettingsException.Conflict.class)
    ProblemDetail settingsConflict(LlmSettingsException e) {
        return problem(HttpStatus.CONFLICT, "Ayarlar değişti", e.getMessage());
    }

    @ExceptionHandler(VerificationException.Disabled.class)
    ProblemDetail verificationDisabled(VerificationException e) {
        return problem(HttpStatus.CONFLICT, "Ağ doğrulaması kapalı", e.getMessage());
    }

    @ExceptionHandler(VerificationException.NotApplicable.class)
    ProblemDetail verificationNotApplicable(VerificationException e) {
        return problem(HttpStatus.CONFLICT, "Bu durumda doğrulanamaz", e.getMessage());
    }

    @ExceptionHandler(VerificationException.AgentUnavailable.class)
    ProblemDetail agentUnavailable(VerificationException e) {
        LOG.warn("Doğrulama ajanı hatası: {}", e.getMessage());
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "Doğrulama ajanına ulaşılamadı", e.getMessage());
    }

    @ExceptionHandler(WorkflowException.InvalidTransition.class)
    ProblemDetail invalidTransition(WorkflowException e) {
        return problem(HttpStatus.CONFLICT, "Bu durumda yapılamaz", e.getMessage());
    }

    /**
     * Denetleyici hatası. Ulaşılamıyorsa 503 (geçici), ulaşılıp hata döndüyse 502. Ağın durumu
     * bilinmeden çakışma denetimi yapılamayacağı için istek reddedilir.
     */
    @ExceptionHandler(ControllerException.class)
    ProblemDetail controller(ControllerException e) {
        LOG.warn("Denetleyici hatası: {}", e.getMessage());
        return e.reachable()
                ? problem(HttpStatus.BAD_GATEWAY, "Denetleyici hatası", e.getMessage())
                : problem(HttpStatus.SERVICE_UNAVAILABLE, "Denetleyiciye ulaşılamadı",
                        e.getMessage() + ". Ağın güncel durumu okunamadan çakışma denetimi yapılamaz.");
    }

    /** Bozuk ya da UTF-8 olmayan JSON gövdesi: çerçevenin İngilizce iletisi yerine ne yapılacağını söyler. */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        ProblemDetail p = problem(HttpStatus.BAD_REQUEST, "Geçersiz istek",
                "İstek gövdesi okunamadı: UTF-8 kodlu geçerli bir JSON nesnesi olmalı.");
        return handleExceptionInternal(ex, p, headers, HttpStatus.BAD_REQUEST, request);
    }

    static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(status, detail);
        p.setTitle(title);
        return p;
    }
}
