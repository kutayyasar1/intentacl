package com.intentacl.adapter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Denetleyici çağrılarının kaydedildiği yer (SRS FR-40: uygulama ve geri alma işlemleri denetim
 * kaydına yazılmalıdır).
 *
 * <p>Kalıcılık katmanı (YB-17) eklenene kadar varsayılan gerçekleştirim çağrıları günlüğe basar.
 * Denetim kaydı birimi (YB-15) geldiğinde aynı arayüzü gerçekleştiren bir sınıf kayıtları
 * {@code uygulama_kaydi} tablosuna yazacaktır; bağdaştırıcıda değişiklik gerekmez
 * (SRS NFR-MNT-02).
 */
public interface ControllerCallLog {

    void record(ControllerCall call);

    /** Günlüğe basan varsayılan gerçekleştirim. */
    static ControllerCallLog slf4j() {
        return new Slf4jControllerCallLog();
    }

    /** Testler ve deneme aracı için: çağrıları bellekte tutar. */
    static Recording recording() {
        return new Recording();
    }

    /**
     * Çağrıları günlüğe basar. Başarılı çağrı INFO, başarısız çağrı WARN düzeyindedir; istek ve
     * yanıt gövdeleri DEBUG düzeyinde basılır (gövdelerde adresler bulunabildiği için).
     */
    final class Slf4jControllerCallLog implements ControllerCallLog {

        private static final Logger LOG = LoggerFactory.getLogger("com.intentacl.adapter.cagri");

        @Override
        public void record(ControllerCall call) {
            if (call.success()) {
                LOG.info("{}", call.describe());
            } else {
                LOG.warn("{}", call.describe());
            }
            if (LOG.isDebugEnabled()) {
                LOG.debug("istek  {} {} gövde: {}", call.method(), call.path(),
                        call.requestBody().isBlank() ? "(yok)" : call.requestBody());
                LOG.debug("yanit  {} {}", call.httpStatus(), ControllerCall.truncate(call.responseBody()));
            }
        }
    }

    /** Çağrıları sırayla bellekte tutar; aynı anda birden fazla iş parçacığından kullanılabilir. */
    final class Recording implements ControllerCallLog {

        private final List<ControllerCall> calls = Collections.synchronizedList(new ArrayList<>());

        @Override
        public void record(ControllerCall call) {
            calls.add(call);
        }

        /** Kaydedilen çağrılar, yapıldıkları sırayla. */
        public List<ControllerCall> calls() {
            synchronized (calls) {
                return List.copyOf(calls);
            }
        }

        public void clear() {
            calls.clear();
        }
    }
}
