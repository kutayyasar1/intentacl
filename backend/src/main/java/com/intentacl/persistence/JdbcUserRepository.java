package com.intentacl.persistence;

import com.intentacl.auth.AppUser;
import com.intentacl.auth.Role;
import com.intentacl.auth.UserRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Kullanıcıları {@code kullanici} tablosunda saklayan depo (YB-03, SQLite). */
public final class JdbcUserRepository implements UserRepository {

    private final JdbcClient jdbc;

    public JdbcUserRepository(DataSource dataSource) {
        Objects.requireNonNull(dataSource, "dataSource");
        this.jdbc = JdbcClient.create(dataSource);
        SqliteDatabase.prepare(dataSource);
    }

    @Override
    public AppUser save(AppUser u) {
        if (u.id() == 0) {
            long id = jdbc.sql("""
                            INSERT INTO kullanici (kullanici_adi, parola_ozeti, roller, etkin, olusturma_zamani,
                                                   guncelleme_zamani)
                            VALUES (?, ?, ?, ?, ?, ?) RETURNING id""")
                    .params(u.username(), u.passwordHash(), roles(u.roles()), u.enabled() ? 1 : 0,
                            u.createdAt().toString(), u.updatedAt().toString())
                    .query(Long.class).single();
            return u.withId(id);
        }
        int updated = jdbc.sql("""
                        UPDATE kullanici SET parola_ozeti = ?, roller = ?, etkin = ?, guncelleme_zamani = ?
                        WHERE id = ? AND kullanici_adi = ?""")
                .params(u.passwordHash(), roles(u.roles()), u.enabled() ? 1 : 0, u.updatedAt().toString(), u.id(),
                        u.username())
                .update();
        if (updated == 0) {
            throw new IllegalArgumentException("Kullanıcı #" + u.id() + " (" + u.username() + ") yok");
        }
        return u;
    }

    @Override
    public Optional<AppUser> find(String username) {
        return jdbc.sql("SELECT * FROM kullanici WHERE kullanici_adi = ?").param(username).query(this::read).optional();
    }

    @Override
    public List<AppUser> findAll() {
        return jdbc.sql("SELECT * FROM kullanici ORDER BY kullanici_adi").query(this::read).list();
    }

    private static String roles(Set<Role> roles) {
        return roles.stream().map(Role::name).sorted().collect(Collectors.joining(","));
    }

    private AppUser read(ResultSet rs, int rowNum) throws SQLException {
        Set<Role> roles = EnumSet.noneOf(Role.class);
        Arrays.stream(rs.getString("roller").split(",")).map(String::strip).filter(s -> !s.isEmpty())
                .map(Role::valueOf).forEach(roles::add);
        return new AppUser(rs.getLong("id"), rs.getString("kullanici_adi"), rs.getString("parola_ozeti"), roles,
                rs.getInt("etkin") == 1, Instant.parse(rs.getString("olusturma_zamani")),
                Instant.parse(rs.getString("guncelleme_zamani")));
    }
}
