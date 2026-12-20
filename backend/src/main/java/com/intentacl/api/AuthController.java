package com.intentacl.api;

import com.intentacl.api.ApiRequests.LoginRequest;
import com.intentacl.api.ApiRequests.PasswordChangeRequest;
import com.intentacl.api.ApiViews.SessionView;
import com.intentacl.api.ApiViews.UserView;
import com.intentacl.audit.AuditEventType;
import com.intentacl.audit.AuditTrail;
import com.intentacl.auth.UserService;
import com.intentacl.workflow.IntentWorkflowService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.security.Principal;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Oturum (YB-03).
 *
 * <pre>
 * GET  /api/auth/session    oturumdaki kullanıcı (yoksa user: null); CSRF çerezini de yazar
 * POST /api/auth/login      kullanıcı adı ve parolayla oturum açar
 * POST /api/auth/logout     oturumu kapatır (204; Spring Security)
 * POST /api/auth/password   kendi parolasını değiştirir
 * </pre>
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger LOG = LoggerFactory.getLogger(AuthController.class);

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository contextRepository;
    private final SessionAuthenticationStrategy sessionStrategy;
    private final UserService users;
    private final IntentWorkflowService workflow;
    private final AuditTrail audit;
    private final SecurityContextHolderStrategy holder = SecurityContextHolder.getContextHolderStrategy();

    public AuthController(AuthenticationManager authenticationManager, SecurityContextRepository contextRepository,
                          SessionAuthenticationStrategy sessionStrategy, UserService users,
                          IntentWorkflowService workflow, AuditTrail audit) {
        this.authenticationManager = authenticationManager;
        this.contextRepository = contextRepository;
        this.sessionStrategy = sessionStrategy;
        this.users = users;
        this.workflow = workflow;
        this.audit = audit;
    }

    @GetMapping("/session")
    public SessionView session(Principal principal, CsrfToken csrf) {
        if (csrf != null) {
            csrf.getToken();
        }
        UserView user = principal == null ? null : UserView.of(users.get(principal.getName()));
        return new SessionView(user, workflow.separationOfDuties());
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request, HttpServletRequest http,
                                   HttpServletResponse response) {
        String name = request.username() == null ? "" : request.username().strip().toLowerCase(Locale.ROOT);
        Authentication auth;
        try {
            auth = authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(name,
                    request.password() == null ? "" : request.password()));
        } catch (AuthenticationException e) {
            // Kullanıcının var olup olmadığı ya da devre dışı olduğu söylenmez
            LOG.info("Başarısız oturum açma denemesi: \"{}\" ({})", AuditTrail.clean(name, 100),
                    e.getClass().getSimpleName());
            // Yanıt nedeni söylemez; denetim kaydı (yalnızca Yönetici görür) söyler
            audit.record(name.isEmpty() ? "?" : name, http.getRemoteAddr(), AuditEventType.OTURUM_ACILAMADI, "",
                    reason(e));
            ProblemDetail p = ApiExceptionHandler.problem(HttpStatus.UNAUTHORIZED, "Oturum açılamadı",
                    "Kullanıcı adı ya da parola yanlış, ya da kullanıcı devre dışı.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(p);
        }
        sessionStrategy.onAuthentication(auth, http, response);
        // Oturum açılınca CSRF belirteci yenilendi; yenisi bu yanıtta çereze yazılsın
        if (http.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken fresh) {
            fresh.getToken();
        }
        SecurityContext context = holder.createEmptyContext();
        context.setAuthentication(auth);
        holder.setContext(context);
        contextRepository.saveContext(context, http, response);
        LOG.info("Oturum açıldı: {}", auth.getName());
        audit.record(auth.getName(), http.getRemoteAddr(), AuditEventType.OTURUM_ACILDI, "", "");
        return ResponseEntity.ok(new SessionView(UserView.of(users.get(auth.getName())), workflow.separationOfDuties()));
    }

    @PostMapping("/password")
    public UserView changePassword(@RequestBody PasswordChangeRequest request, Principal principal,
                                   HttpServletRequest http) {
        UserView view = UserView.of(users.changeOwnPassword(principal.getName(), request.currentPassword(),
                request.newPassword()));
        audit.record(principal.getName(), http.getRemoteAddr(), AuditEventType.PAROLA_DEGISTIRILDI,
                "kullanıcı " + view.username(), "");
        return view;
    }

    private static String reason(AuthenticationException e) {
        if (e instanceof DisabledException) {
            return "kullanıcı devre dışı";
        }
        if (e instanceof BadCredentialsException) {
            return "kullanıcı adı ya da parola yanlış";
        }
        return e.getClass().getSimpleName();
    }
}
