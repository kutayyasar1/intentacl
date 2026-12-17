package com.intentacl.auth;

import java.util.List;
import java.util.Optional;

/** Kullanıcı deposu. Silme yoktur (SRS DB-05). */
public interface UserRepository {

    /** Yeni kullanıcıyı ({@code id == 0}) ekler ya da var olanı günceller; kaydedilmiş hâlini döndürür. */
    AppUser save(AppUser user);

    Optional<AppUser> find(String username);

    /** Kullanıcı adına göre sıralı. */
    List<AppUser> findAll();
}
