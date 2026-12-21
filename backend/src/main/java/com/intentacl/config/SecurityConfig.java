package com.intentacl.config;

import com.intentacl.audit.AuditEventType;
import com.intentacl.audit.AuditTrail;
import com.intentacl.auth.AppUser;
import com.intentacl.auth.Role;
import com.intentacl.auth.UserRepository;
import com.intentacl.auth.UserService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Kimlik doğrulama ve yetkilendirme (YB-03, SRS FR-48, FR-49, NFR-SEC-01, NFR-SEC-02).
 *
 * <p>Oturum: arayüz {@code POST /api/auth/login} ile oturum açar, sunucu oturum çerezi verir. Çerezle
 * gelen her yazma isteği CSRF belirteci taşımalıdır ({@code XSRF-TOKEN} çerezi, {@code X-XSRF-TOKEN}
 * başlığı). Betikler ve {@code curl} için HTTP Basic de kabul edilir ({@code curl -u ad:parola});
 * tarayıcı kimlik bilgisini kendiliğinden göndermediği için bu isteklerde CSRF denetimi yoktur.
 * Sunucu Basic sorgusu ({@code WWW-Authenticate}) göndermez: tarayıcı parola penceresi açmaz.
 *
 * <p>Yetkiler (RBAC):
 * <pre>
 * GET  /api/auth/session, POST /api/auth/login         herkes
 * POST /api/intents                                    Talep Eden
 * POST /api/change-sets/{id}/approve|reject|revise     Ağ Uzmanı (SRS NFR-SEC-02)
 * /api/users/**, /api/admin/**, /api/audit           Yönetici
 * diğer /api/**                                        oturum açmış herkes
 * arayüz dosyaları                                     herkes (giriş ekranı oradadır)
 * </pre>
 *
 * <p>Her istekte oturumdaki kullanıcı veritabanından yeniden okunur: devre dışı bırakılan kullanıcının
 * açık oturumu hemen geçersiz olur, rol değişiklikleri hemen geçerli olur.
 *
 * <pre>
 * intentacl.auth.initial-admin-password=   ilk yöneticinin parolası (ortam değişkeniyle verin); boşsa
 *                                          rastgele üretilip günlüğe bir kez yazılır
 * intentacl.auth.separation-of-duties=true kimse kendi niyetini onaylayamaz
 * </pre>
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

    private static final Logger LOG = LoggerFactory.getLogger(SecurityConfig.class);
    private static final ObjectMapper JSON = JsonMapper.builder().build();

    static final String INITIAL_ADMIN_PASSWORD = "intentacl.auth.initial-admin-password";

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserService userService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                                   Environment environment, AuditTrail audit) {
        UserService service = new UserService(userRepository, passwordEncoder, Clock.systemUTC());
        String password = Binder.get(environment).bind(INITIAL_ADMIN_PASSWORD, String.class).orElse("");
        if (service.createInitialAdmin(password)) {
            audit.record(AuditTrail.SYSTEM, "", AuditEventType.ILK_YONETICI_OLUSTURULDU, "kullanıcı yonetici",
                    password.isBlank() ? "parola rastgele üretildi ve günlüğe yazıldı" : "parola ayardan alındı");
        }
        return service;
    }

    @Bean
    public UserDetailsService userDetailsService(UserRepository userRepository) {
        return username -> userRepository.find(normalize(username))
                .map(u -> User.withUsername(u.username()).password(u.passwordHash())
                        .authorities(authorities(u)).disabled(!u.enabled()).build())
                .orElseThrow(() -> new UsernameNotFoundException("Kullanıcı yok"));
    }

    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                                       PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }

    @Bean
    public CookieCsrfTokenRepository csrfTokenRepository() {
        CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repository.setCookieCustomizer(c -> c.sameSite("Strict"));
        return repository;
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    /** Oturum açılınca: oturum kimliği değişir (oturum sabitleme), CSRF belirteci yenilenir. */
    @Bean
    public SessionAuthenticationStrategy sessionAuthenticationStrategy(CookieCsrfTokenRepository csrfTokenRepository) {
        return new CompositeSessionAuthenticationStrategy(List.of(new ChangeSessionIdAuthenticationStrategy(),
                new CsrfAuthenticationStrategy(csrfTokenRepository)));
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, CookieCsrfTokenRepository csrfTokenRepository,
                                                   SecurityContextRepository securityContextRepository,
                                                   UserRepository userRepository, AuditTrail audit) {
        CsrfTokenRequestAttributeHandler csrfHandler = new CsrfTokenRequestAttributeHandler();
        // Belirteç her istekte yüklenir; çerez ilk sayfa açılışında yazılır
        csrfHandler.setCsrfRequestAttributeName(null);
        AuthenticationEntryPoint unauthenticated = (request, response, e) -> {
            // Kimlik bilgisi gönderilip reddedildiyse (curl -u ile yanlış parola) kayda geçer; hiç bilgi
            // gönderilmediyse (InsufficientAuthenticationException) geçmez
            if (!(e instanceof InsufficientAuthenticationException)) {
                audit.record(basicUser(request), request.getRemoteAddr(), AuditEventType.OTURUM_ACILAMADI,
                        request.getMethod() + " " + request.getRequestURI(), "HTTP Basic: " + failure(e));
            }
            problem(response, HttpStatus.UNAUTHORIZED, "Oturum açılmamış", "Bu işlem için oturum açın.");
        };
        AccessDeniedHandler denied = (request, response, e) -> {
            audit.record(currentUser(), request.getRemoteAddr(),
                    AuditEventType.YETKISIZ_ISTEK, request.getMethod() + " " + request.getRequestURI(),
                    e instanceof CsrfException ? "CSRF belirteci eksik ya da geçersiz" : "rolü yetmiyor");
            if (e instanceof CsrfException) {
                problem(response, HttpStatus.FORBIDDEN, "Güvenlik belirteci geçersiz",
                        "CSRF belirteci eksik ya da geçersiz; sayfayı yenileyip yeniden deneyin.");
            } else {
                problem(response, HttpStatus.FORBIDDEN, "İzin yok", "Bu işlem için rolünüz yetmiyor.");
            }
        };
        http.csrf(c -> c.csrfTokenRepository(csrfTokenRepository).csrfTokenRequestHandler(csrfHandler)
                        .ignoringRequestMatchers(r -> r.getHeader(HttpHeaders.AUTHORIZATION) != null))
                .securityContext(c -> c.securityContextRepository(securityContextRepository))
                .httpBasic(b -> b.authenticationEntryPoint(unauthenticated))
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(l -> l.logoutUrl("/api/auth/logout")
                        .addLogoutHandler((request, response, auth) -> {
                            if (auth != null) {
                                audit.record(auth.getName(), request.getRemoteAddr(), AuditEventType.OTURUM_KAPATILDI,
                                        "", "");
                            }
                        })
                        .logoutSuccessHandler((request, response, auth) -> response.setStatus(204)))
                .exceptionHandling(e -> e.authenticationEntryPoint(unauthenticated).accessDeniedHandler(denied))
                .headers(h -> h.contentSecurityPolicy(csp -> csp.policyDirectives(
                        "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; "
                                + "img-src 'self' data:; object-src 'none'; frame-ancestors 'none'; base-uri 'none'")))
                .addFilterAfter(new CurrentUserFilter(userRepository, audit), SecurityContextHolderFilter.class)
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.GET, "/api/auth/session").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/intents").hasRole(Role.TALEP_EDEN.name())
                        .requestMatchers(HttpMethod.POST, "/api/change-sets/*/approve", "/api/change-sets/*/reject",
                                "/api/change-sets/*/revise", "/api/change-sets/*/revert", "/api/change-sets/*/verify",
                                "/api/change-sets/removal")
                                .hasRole(Role.AG_UZMANI.name())
                        .requestMatchers(HttpMethod.PUT, "/api/network/inventory").hasRole(Role.YONETICI.name())
                        .requestMatchers("/api/settings/llm/**", "/api/settings/llm").hasRole(Role.YONETICI.name())
                        .requestMatchers("/api/experiments/**", "/api/experiments").hasRole(Role.YONETICI.name())
                        .requestMatchers("/api/controller-calls", "/api/change-sets/*/controller-calls")
                                .hasAnyRole(Role.AG_UZMANI.name(), Role.YONETICI.name())
                        .requestMatchers("/api/users/**", "/api/admin/**", "/api/audit/**", "/api/audit")
                        .hasRole(Role.YONETICI.name())
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll());
        return http.build();
    }

    /**
     * İsteği yapan kullanıcı. CSRF denetimi, istek kullanıcı bilgisiyle sarılmadan önce yapıldığı için
     * ad güvenlik bağlamından okunur; oturum açmamış istekte "?".
     */
    static String currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null || auth instanceof AnonymousAuthenticationToken || !auth.isAuthenticated() ? "?"
                : auth.getName();
    }

    /** Basic başlığındaki kullanıcı adı (parola hiçbir zaman okunmaz); çözülemezse "?". */
    static String basicUser(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.regionMatches(true, 0, "Basic ", 0, 6)) {
            return "?";
        }
        try {
            String decoded = new String(java.util.Base64.getDecoder().decode(header.substring(6).strip()),
                    StandardCharsets.UTF_8);
            int colon = decoded.indexOf(':');
            String name = normalize(colon < 0 ? "" : decoded.substring(0, colon));
            return name.isEmpty() ? "?" : name;
        } catch (IllegalArgumentException e) {
            return "?";
        }
    }

    static String failure(AuthenticationException e) {
        if (e instanceof DisabledException) {
            return "kullanıcı devre dışı";
        }
        if (e instanceof BadCredentialsException) {
            return "kullanıcı adı ya da parola yanlış";
        }
        return e.getClass().getSimpleName();
    }

    static String normalize(String username) {
        return username == null ? "" : username.strip().toLowerCase(Locale.ROOT);
    }

    static List<GrantedAuthority> authorities(AppUser user) {
        return user.roles().stream().map(r -> (GrantedAuthority) new SimpleGrantedAuthority(r.authority())).toList();
    }

    static void problem(HttpServletResponse response, HttpStatus status, String title, String detail)
            throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "about:blank");
        body.put("title", title);
        body.put("status", status.value());
        body.put("detail", detail);
        response.setStatus(status.value());
        response.setContentType("application/problem+json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(JSON.writeValueAsString(body));
    }

    /**
     * Oturumdaki kullanıcıyı her istekte veritabanından yeniden okur. Kullanıcı yoksa ya da devre
     * dışıysa oturum kapatılır (istek oturumsuz sürer ve korunan uçlarda 401 alır); rolleri değiştiyse
     * istek yeni rollerle sürer ve oturuma yazılır.
     */
    static final class CurrentUserFilter extends OncePerRequestFilter {

        private final UserRepository users;
        private final AuditTrail audit;
        private final SecurityContextHolderStrategy holder = SecurityContextHolder.getContextHolderStrategy();
        private final HttpSessionSecurityContextRepository sessions = new HttpSessionSecurityContextRepository();

        CurrentUserFilter(UserRepository users, AuditTrail audit) {
            this.users = users;
            this.audit = audit;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            Authentication auth = holder.getContext().getAuthentication();
            if (auth instanceof UsernamePasswordAuthenticationToken && auth.isAuthenticated()) {
                Optional<AppUser> user = users.find(auth.getName());
                if (user.isEmpty() || !user.get().enabled()) {
                    LOG.info("Devre dışı ya da silinmiş kullanıcının oturumu kapatıldı: {}", auth.getName());
                    holder.clearContext();
                    HttpSession session = request.getSession(false);
                    if (session != null) {
                        session.invalidate();
                        audit.record(auth.getName(), request.getRemoteAddr(), AuditEventType.OTURUM_KAPATILDI, "",
                                "kullanıcı devre dışı; oturum sunucu tarafından kapatıldı");
                    }
                } else if (!names(auth.getAuthorities()).equals(names(authorities(user.get())))) {
                    SecurityContext context = holder.createEmptyContext();
                    context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                            auth.getPrincipal(), null, authorities(user.get())));
                    holder.setContext(context);
                    if (request.getSession(false) != null) {
                        sessions.saveContext(context, request, response);
                    }
                }
            }
            chain.doFilter(request, response);
        }

        private static Set<String> names(java.util.Collection<? extends GrantedAuthority> authorities) {
            return authorities.stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet());
        }
    }
}
