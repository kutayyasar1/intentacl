package com.intentacl.auth;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Bir kullanıcı. Kullanıcılar silinmez, devre dışı bırakılır (SRS FR-49, DB-05).
 *
 * @param id           depo tarafından verilen sıra numarası; kaydedilmemişse 0
 * @param username     küçük harfli oturum adı
 * @param passwordHash bcrypt özeti (SRS NFR-SEC-01); düz parola hiçbir yerde saklanmaz
 * @param roles        en az bir rol
 * @param enabled      devre dışı bırakılan kullanıcı oturum açamaz, açık oturumu da geçersiz olur
 */
public record AppUser(long id, String username, String passwordHash, Set<Role> roles, boolean enabled,
                      Instant createdAt, Instant updatedAt) {

    public AppUser {
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(passwordHash, "passwordHash");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
        roles = roles.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(roles));
    }

    public boolean has(Role role) {
        return roles.contains(role);
    }

    public AppUser withId(long newId) {
        return new AppUser(newId, username, passwordHash, roles, enabled, createdAt, updatedAt);
    }

    AppUser withRoles(Set<Role> newRoles, Instant at) {
        return new AppUser(id, username, passwordHash, newRoles, enabled, createdAt, at);
    }

    AppUser withEnabled(boolean value, Instant at) {
        return new AppUser(id, username, passwordHash, roles, value, createdAt, at);
    }

    AppUser withPasswordHash(String hash, Instant at) {
        return new AppUser(id, username, hash, roles, enabled, createdAt, at);
    }

    /** Parola özeti günlüğe ya da hata iletisine düşmesin. */
    @Override
    public String toString() {
        return "AppUser[" + id + ", " + username + ", " + roles + (enabled ? "" : ", devre dışı") + "]";
    }
}
