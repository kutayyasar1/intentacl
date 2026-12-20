package com.intentacl.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Kullanıcı yönetiminin kuralları (YB-03, SRS FR-49, NFR-SEC-01). */
class UserServiceTest {

    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-17T10:00:00Z"), ZoneOffset.UTC);

    final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    final InMemoryUserRepository repository = new InMemoryUserRepository();
    final UserService users = new UserService(repository, encoder, CLOCK);

    @Test
    void passwordsAreStoredOnlyAsBcryptHashes() {
        AppUser ayse = users.create("  Ayse ", "gizli-parola", List.of(Role.TALEP_EDEN));

        assertThat(ayse.username()).isEqualTo("ayse");
        assertThat(ayse.passwordHash()).startsWith("$2").doesNotContain("gizli-parola");
        assertThat(encoder.matches("gizli-parola", ayse.passwordHash())).isTrue();
        assertThat(ayse.toString()).doesNotContain(ayse.passwordHash());
        assertThat(ayse.enabled()).isTrue();
        assertThat(ayse.createdAt()).isEqualTo(CLOCK.instant());
        assertThat(users.get("AYSE")).isEqualTo(ayse);
    }

    @Test
    void initialAdminIsCreatedOnlyOnce() {
        assertThat(users.createInitialAdmin("ilk-parola-1")).isTrue();
        assertThat(users.createInitialAdmin("baska-parola")).isFalse();
        AppUser admin = users.get("yonetici");
        assertThat(admin.roles()).containsExactly(Role.YONETICI);
        assertThat(encoder.matches("ilk-parola-1", admin.passwordHash())).isTrue();

        UserService other = new UserService(new InMemoryUserRepository(), encoder, CLOCK);
        assertThat(other.createInitialAdmin("")).isTrue();
        assertThat(other.get("yonetici").passwordHash()).startsWith("$2");
    }

    @Test
    void inputIsValidated() {
        assertThatThrownBy(() -> users.create("ab", "gizli-parola", List.of(Role.TALEP_EDEN)))
                .isInstanceOf(UserException.InvalidInput.class).hasMessageContaining("3–32");
        assertThatThrownBy(() -> users.create("ayşe", "gizli-parola", List.of(Role.TALEP_EDEN)))
                .isInstanceOf(UserException.InvalidInput.class);
        assertThatThrownBy(() -> users.create(" ", "gizli-parola", List.of(Role.TALEP_EDEN)))
                .isInstanceOf(UserException.InvalidInput.class).hasMessageContaining("boş");
        assertThatThrownBy(() -> users.create("ayse", "kisa", List.of(Role.TALEP_EDEN)))
                .isInstanceOf(UserException.InvalidInput.class).hasMessageContaining("en az 8");
        assertThatThrownBy(() -> users.create("ayse", "ğ".repeat(37), List.of(Role.TALEP_EDEN)))
                .isInstanceOf(UserException.InvalidInput.class).hasMessageContaining("72 bayt");
        assertThatThrownBy(() -> users.create("ayse", null, List.of(Role.TALEP_EDEN)))
                .isInstanceOf(UserException.InvalidInput.class);
        assertThatThrownBy(() -> users.create("ayse", "gizli-parola", List.of()))
                .isInstanceOf(UserException.InvalidInput.class).hasMessageContaining("rol");
        assertThatThrownBy(() -> users.create("ayse", "gizli-parola", null))
                .isInstanceOf(UserException.InvalidInput.class);
        assertThatThrownBy(() -> users.create("ayse", "gizli-parola", java.util.Arrays.asList(Role.TALEP_EDEN, null)))
                .isInstanceOf(UserException.InvalidInput.class);
        users.create("ayse", "gizli-parola", List.of(Role.TALEP_EDEN));
        assertThatThrownBy(() -> users.create("AYSE", "gizli-parola", List.of(Role.TALEP_EDEN)))
                .isInstanceOf(UserException.Conflict.class).hasMessageContaining("zaten var");
        assertThatThrownBy(() -> users.get("yok")).isInstanceOf(UserException.NotFound.class);
        assertThat(repository.findAll()).hasSize(1);
    }

    @Test
    void rolesCanBeChangedAndUsersDisabledButTheLastAdminStays() {
        users.createInitialAdmin("ilk-parola-1");
        users.create("uzman", "gizli-parola", List.of(Role.AG_UZMANI));

        assertThatThrownBy(() -> users.setEnabled("yonetici", false))
                .isInstanceOf(UserException.Conflict.class).hasMessageContaining("tek yönetici");
        assertThatThrownBy(() -> users.setRoles("yonetici", List.of(Role.AG_UZMANI)))
                .isInstanceOf(UserException.Conflict.class);

        UserService.RoleChange change = users.changeRoles("uzman", List.of(Role.AG_UZMANI, Role.YONETICI));
        assertThat(change.before().roles()).doesNotContain(Role.YONETICI);
        assertThat(change.after().roles()).contains(Role.YONETICI);
        AppUser both = users.setRoles("uzman", List.of(Role.AG_UZMANI, Role.YONETICI, Role.AG_UZMANI));
        assertThat(both.roles()).containsExactlyInAnyOrder(Role.AG_UZMANI, Role.YONETICI);
        assertThat(users.setEnabled("yonetici", false).enabled()).isFalse();
        // Devre dışı yönetici sayılmaz
        assertThatThrownBy(() -> users.setRoles("uzman", Set.of(Role.AG_UZMANI))).isInstanceOf(UserException.Conflict.class);
        assertThat(users.setEnabled("yonetici", true).enabled()).isTrue();
        assertThat(users.setRoles("uzman", Set.of(Role.AG_UZMANI)).has(Role.YONETICI)).isFalse();
        assertThat(users.setEnabled("uzman", false).enabled()).isFalse();
        assertThat(users.list()).extracting(AppUser::username).containsExactly("uzman", "yonetici");
    }

    @Test
    void passwordsCanBeChangedByTheUserOrResetByAnAdmin() {
        users.create("ayse", "gizli-parola", List.of(Role.TALEP_EDEN));

        assertThatThrownBy(() -> users.changeOwnPassword("ayse", "yanlis-parola", "yeni-parola-1"))
                .isInstanceOf(UserException.InvalidInput.class).hasMessageContaining("Mevcut parola yanlış");
        assertThatThrownBy(() -> users.changeOwnPassword("ayse", null, "yeni-parola-1"))
                .isInstanceOf(UserException.InvalidInput.class);
        assertThatThrownBy(() -> users.changeOwnPassword("ayse", "gizli-parola", "kisa"))
                .isInstanceOf(UserException.InvalidInput.class);
        AppUser changed = users.changeOwnPassword("ayse", "gizli-parola", "yeni-parola-1");
        assertThat(encoder.matches("yeni-parola-1", changed.passwordHash())).isTrue();

        AppUser reset = users.resetPassword("ayse", "sifirlanan-1");
        assertThat(encoder.matches("sifirlanan-1", reset.passwordHash())).isTrue();
        assertThat(encoder.matches("yeni-parola-1", reset.passwordHash())).isFalse();
    }

    @Test
    void memoryRepositoryRejectsUnknownUpdatesAndDuplicates() {
        AppUser saved = repository.save(new AppUser(0, "ayse", "$2a$x", Set.of(Role.TALEP_EDEN), true,
                CLOCK.instant(), CLOCK.instant()));
        assertThatThrownBy(() -> repository.save(saved.withId(0))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repository.save(saved.withId(9))).isInstanceOf(IllegalArgumentException.class);
        assertThat(new AppUser(0, "x", "$2", Set.of(), true, CLOCK.instant(), CLOCK.instant()).roles()).isEmpty();
        assertThat(saved.withEnabled(false, CLOCK.instant()).toString()).contains("devre dışı");
    }
}
