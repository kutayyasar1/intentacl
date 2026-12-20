package com.intentacl.auth;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Kullanıcı yönetimi (YB-03, SRS FR-49): kullanıcı oluşturma, rol atama, devre dışı bırakma, parola
 * değiştirme. Kurallar:
 * <ul>
 *   <li>kullanıcı adı 3–32 karakter, küçük harf, rakam, nokta, tire ya da alt çizgi;</li>
 *   <li>parola en az {@value #MIN_PASSWORD} karakter, en fazla 72 bayt (bcrypt sınırı);</li>
 *   <li>her kullanıcının en az bir rolü olur;</li>
 *   <li>etkin en az bir yönetici kalır: son yönetici devre dışı bırakılamaz, yönetici rolü alınamaz.</li>
 * </ul>
 * Yönetici işlemleri tek kilitle sıraya sokulur; "son yönetici" denetimi aynı anda iki istekle
 * aşılamaz.
 */
public class UserService {

    private static final Logger LOG = LoggerFactory.getLogger(UserService.class);

    public static final int MIN_PASSWORD = 8;
    static final int MAX_PASSWORD_BYTES = 72;
    static final Pattern USERNAME = Pattern.compile("[a-z0-9._-]{3,32}");
    static final String INITIAL_ADMIN = "yonetici";

    private final UserRepository repository;
    private final PasswordEncoder encoder;
    private final Clock clock;
    private final Object lock = new Object();

    public UserService(UserRepository repository, PasswordEncoder encoder, Clock clock) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.encoder = Objects.requireNonNull(encoder, "encoder");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Hiç kullanıcı yoksa {@value #INITIAL_ADMIN} adlı yöneticiyi oluşturur. Parola verilmemişse rastgele
     * üretilir ve bir kez günlüğe yazılır; ilk oturumdan sonra değiştirilmesi gerekir.
     *
     * @param password {@code intentacl.auth.initial-admin-password} ayarı (ortam değişkeniyle verilmeli,
     *                 SRS NFR-SEC-04); boş olabilir
     * @return kullanıcı oluşturulduysa {@code true}
     */
    public boolean createInitialAdmin(String password) {
        synchronized (lock) {
            if (!repository.findAll().isEmpty()) {
                return false;
            }
            boolean generated = password == null || password.isBlank();
            String pw = generated ? randomPassword() : password;
            create(INITIAL_ADMIN, pw, Set.of(Role.YONETICI));
            if (generated) {
                LOG.warn("İlk yönetici oluşturuldu. Kullanıcı: {}  Parola: {}  — oturum açıp parolayı değiştirin "
                        + "(ya da intentacl.auth.initial-admin-password ayarıyla verin).", INITIAL_ADMIN, pw);
            } else {
                LOG.info("İlk yönetici \"{}\" ayardaki parolayla oluşturuldu.", INITIAL_ADMIN);
            }
            return true;
        }
    }

    public AppUser create(String username, String password, Collection<Role> roles) {
        String name = normalize(username);
        if (!USERNAME.matcher(name).matches()) {
            throw new UserException.InvalidInput("Kullanıcı adı 3–32 karakter olmalı; yalnızca küçük harf, rakam, "
                    + "nokta, tire ve alt çizgi içerebilir: \"" + username + "\"");
        }
        Set<Role> r = roles(roles);
        String hash = encoder.encode(checkPassword(password));
        synchronized (lock) {
            if (repository.find(name).isPresent()) {
                throw new UserException.Conflict("Bu adla bir kullanıcı zaten var: " + name);
            }
            Instant now = clock.instant();
            AppUser saved = repository.save(new AppUser(0, name, hash, r, true, now, now));
            LOG.info("Kullanıcı oluşturuldu: {} {}", name, r);
            return saved;
        }
    }

    /** Rol değişikliği: önceki ve sonraki hâl, aynı kilit altında okunmuş. */
    public record RoleChange(AppUser before, AppUser after) {
    }

    public AppUser setRoles(String username, Collection<Role> roles) {
        return changeRoles(username, roles).after();
    }

    /** Rolleri atar; denetim kaydı için önceki hâli de döndürür (başka bir yöneticinin araya giremeyeceği). */
    public RoleChange changeRoles(String username, Collection<Role> roles) {
        Set<Role> r = roles(roles);
        synchronized (lock) {
            AppUser user = require(username);
            if (user.has(Role.YONETICI) && !r.contains(Role.YONETICI)) {
                requireAnotherAdmin(user, "yönetici rolü alınamaz");
            }
            AppUser saved = repository.save(user.withRoles(r, clock.instant()));
            LOG.info("Kullanıcının rolleri değişti: {} {} → {}", user.username(), user.roles(), r);
            return new RoleChange(user, saved);
        }
    }

    public AppUser setEnabled(String username, boolean enabled) {
        synchronized (lock) {
            AppUser user = require(username);
            if (!enabled && user.has(Role.YONETICI)) {
                requireAnotherAdmin(user, "devre dışı bırakılamaz");
            }
            AppUser saved = repository.save(user.withEnabled(enabled, clock.instant()));
            LOG.info("Kullanıcı {}: {}", enabled ? "etkinleştirildi" : "devre dışı bırakıldı", user.username());
            return saved;
        }
    }

    /** Yöneticinin bir kullanıcının parolasını yeniden belirlemesi. */
    public AppUser resetPassword(String username, String newPassword) {
        String hash = encoder.encode(checkPassword(newPassword));
        synchronized (lock) {
            AppUser saved = repository.save(require(username).withPasswordHash(hash, clock.instant()));
            LOG.info("Kullanıcının parolası yönetici tarafından değiştirildi: {}", saved.username());
            return saved;
        }
    }

    /** Kullanıcının kendi parolasını değiştirmesi: eski parola doğru olmalı. */
    public AppUser changeOwnPassword(String username, String currentPassword, String newPassword) {
        String checked = checkPassword(newPassword);
        synchronized (lock) {
            AppUser user = require(username);
            if (currentPassword == null || !encoder.matches(currentPassword, user.passwordHash())) {
                throw new UserException.InvalidInput("Mevcut parola yanlış");
            }
            AppUser saved = repository.save(user.withPasswordHash(encoder.encode(checked), clock.instant()));
            LOG.info("Kullanıcı parolasını değiştirdi: {}", user.username());
            return saved;
        }
    }

    public List<AppUser> list() {
        return repository.findAll();
    }

    public AppUser get(String username) {
        return require(username);
    }

    private AppUser require(String username) {
        String name = normalize(username);
        return repository.find(name).orElseThrow(() -> new UserException.NotFound("Kullanıcı bulunamadı: " + name));
    }

    private void requireAnotherAdmin(AppUser user, String what) {
        boolean another = repository.findAll().stream()
                .anyMatch(u -> u.enabled() && u.has(Role.YONETICI) && !u.username().equals(user.username()));
        if (!another) {
            throw new UserException.Conflict("Etkin tek yönetici " + user.username() + "; " + what
                    + ". Önce başka bir kullanıcıya yönetici rolü verin.");
        }
    }

    private static String normalize(String username) {
        if (username == null || username.isBlank()) {
            throw new UserException.InvalidInput("Kullanıcı adı boş olamaz");
        }
        return username.strip().toLowerCase(Locale.ROOT);
    }

    private static Set<Role> roles(Collection<Role> roles) {
        if (roles == null || roles.isEmpty() || roles.stream().anyMatch(Objects::isNull)) {
            throw new UserException.InvalidInput("En az bir rol seçilmeli: " + List.of(Role.values()));
        }
        return EnumSet.copyOf(roles);
    }

    private static String checkPassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD) {
            throw new UserException.InvalidInput("Parola en az " + MIN_PASSWORD + " karakter olmalı");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new UserException.InvalidInput("Parola en fazla " + MAX_PASSWORD_BYTES + " bayt olabilir");
        }
        return password;
    }

    private static String randomPassword() {
        String alphabet = "abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 16; i++) {
            sb.append(alphabet.charAt(random.nextInt(alphabet.length())));
        }
        return sb.toString();
    }
}
