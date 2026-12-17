package com.intentacl.auth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Bellekte tutan depo ({@code intentacl.store=memory} ve testler için). */
public final class InMemoryUserRepository implements UserRepository {

    private final Map<String, AppUser> users = new LinkedHashMap<>();
    private long nextId = 1;

    @Override
    public synchronized AppUser save(AppUser user) {
        AppUser existing = users.get(user.username());
        if (user.id() == 0) {
            if (existing != null) {
                throw new IllegalArgumentException("Kullanıcı zaten var: " + user.username());
            }
            user = user.withId(nextId++);
        } else if (existing == null || existing.id() != user.id()) {
            throw new IllegalArgumentException("Kullanıcı #" + user.id() + " yok");
        }
        users.put(user.username(), user);
        return user;
    }

    @Override
    public synchronized Optional<AppUser> find(String username) {
        return Optional.ofNullable(users.get(username));
    }

    @Override
    public synchronized List<AppUser> findAll() {
        List<AppUser> all = new ArrayList<>(users.values());
        all.sort(Comparator.comparing(AppUser::username));
        return all;
    }
}
