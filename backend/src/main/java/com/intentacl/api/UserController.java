package com.intentacl.api;

import com.intentacl.api.ApiRequests.EnabledRequest;
import com.intentacl.api.ApiRequests.NewUserRequest;
import com.intentacl.api.ApiRequests.PasswordResetRequest;
import com.intentacl.api.ApiRequests.RolesRequest;
import com.intentacl.api.ApiViews.UserView;
import com.intentacl.auth.Role;
import com.intentacl.auth.UserException;
import com.intentacl.auth.UserService;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Kullanıcı yönetimi (YB-03, SRS FR-49); yalnızca Yönetici ({@code SecurityConfig}).
 *
 * <pre>
 * GET  /api/users                     kullanıcılar
 * POST /api/users                     kullanıcı oluştur (201)
 * PUT  /api/users/{name}/roles        rolleri ata
 * PUT  /api/users/{name}/enabled      etkinleştir ya da devre dışı bırak
 * PUT  /api/users/{name}/password     parolayı yeniden belirle
 * </pre>
 * Kullanıcı silinmez (SRS DB-05).
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @GetMapping
    public List<UserView> list() {
        return users.list().stream().map(UserView::of).toList();
    }

    @PostMapping
    public ResponseEntity<UserView> create(@RequestBody NewUserRequest request) {
        UserView view = UserView.of(users.create(request.username(), request.password(), roles(request.roles())));
        return ResponseEntity.created(URI.create("/api/users/" + view.username())).body(view);
    }

    @PutMapping("/{name}/roles")
    public UserView roles(@PathVariable String name, @RequestBody RolesRequest request) {
        return UserView.of(users.setRoles(name, roles(request.roles())));
    }

    @PutMapping("/{name}/enabled")
    public UserView enabled(@PathVariable String name, @RequestBody EnabledRequest request) {
        if (request.enabled() == null) {
            throw new UserException.InvalidInput("\"enabled\" alanı true ya da false olmalı");
        }
        return UserView.of(users.setEnabled(name, request.enabled()));
    }

    @PutMapping("/{name}/password")
    public UserView password(@PathVariable String name, @RequestBody PasswordResetRequest request) {
        return UserView.of(users.resetPassword(name, request.newPassword()));
    }

    private static List<Role> roles(List<String> names) {
        if (names == null) {
            return List.of();
        }
        List<Role> roles = new ArrayList<>();
        for (String n : names) {
            try {
                roles.add(Role.valueOf(n == null ? "" : n.strip().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                throw new UserException.InvalidInput("Geçersiz rol: \"" + n + "\". Geçerli roller: "
                        + Arrays.toString(Role.values()));
            }
        }
        return roles;
    }
}
