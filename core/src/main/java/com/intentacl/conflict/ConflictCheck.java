package com.intentacl.conflict;

import java.util.List;

/**
 * Bir çakışma denetim modülü. Yeni bir çakışma türü, mevcut koda dokunmadan bu arayüzü
 * gerçekleştiren yeni bir sınıf olarak eklenebilir (SRS FR-25, SDD TK-13).
 *
 * <p>Modüller ciddiyeti türün varsayılanıyla doldurur; yapılandırmaya göre yeniden atama
 * {@link ConflictDetector} tarafından yapılır.
 */
public interface ConflictCheck {

    List<Conflict> check(ConflictContext context);
}
