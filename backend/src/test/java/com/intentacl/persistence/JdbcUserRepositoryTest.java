package com.intentacl.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.intentacl.auth.AppUser;
import com.intentacl.auth.Role;
import java.time.Instant;
import java.util.Set;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Kullanıcı tablosu (YB-03, SQLite). */
class JdbcUserRepositoryTest {

    static final Instant T0 = Instant.parse("2026-12-17T10:00:00.123456789Z");

    final DataSource db = TestDatabases.fresh();
    final JdbcUserRepository repo = new JdbcUserRepository(db);

    static AppUser user(String name, Role... roles) {
        return new AppUser(0, name, "$2a$10$abcdefghijklmnopqrstuv", Set.of(roles), true, T0, T0);
    }

    @Test
    void usersSurviveTheRoundTripAndAreSortedByName() {
        AppUser uzman = repo.save(user("uzman", Role.AG_UZMANI, Role.TALEP_EDEN));
        AppUser ayse = repo.save(user("ayse", Role.TALEP_EDEN));

        assertThat(uzman.id()).isEqualTo(1);
        assertThat(repo.find("uzman")).contains(uzman);
        assertThat(repo.find("yok")).isEmpty();
        assertThat(repo.findAll()).containsExactly(ayse, uzman);
        assertThat(JdbcClient.create(db).sql("SELECT roller FROM kullanici WHERE id = 1").query(String.class).single())
                .isEqualTo("AG_UZMANI,TALEP_EDEN");
    }

    @Test
    void updatesChangeRolesStateAndPasswordButNotTheName() {
        AppUser saved = repo.save(user("ayse", Role.TALEP_EDEN));
        AppUser changed = new AppUser(saved.id(), "ayse", "$2a$10$yeni", Set.of(Role.YONETICI), false, T0,
                T0.plusSeconds(5));

        repo.save(changed);
        assertThat(repo.find("ayse")).contains(changed);
        assertThatThrownBy(() -> repo.save(new AppUser(saved.id(), "baska", "$2a$10$x", Set.of(Role.YONETICI), true,
                T0, T0))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repo.save(saved.withId(42))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void databaseEnforcesUniqueNamesHashesAndNoDeletes() {
        repo.save(user("ayse", Role.TALEP_EDEN));
        JdbcClient jdbc = JdbcClient.create(db);

        assertThatThrownBy(() -> repo.save(user("ayse", Role.TALEP_EDEN))).hasMessageContaining("UNIQUE");
        assertThatThrownBy(() -> repo.save(new AppUser(0, "duz", "duz-parola", Set.of(Role.TALEP_EDEN), true, T0, T0)))
                .hasMessageContaining("CHECK");
        assertThatThrownBy(() -> jdbc.sql("DELETE FROM kullanici").update()).hasMessageContaining("silinemez");
        assertThat(repo.findAll()).hasSize(1);
    }
}
