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
 * <p>Uygulamada çağrılar hem günlüğe basılır hem {@link ControllerCallStore} ile {@code uygulama_kaydi}
 * tablosuna yazılır (SRS FR-41); bağdaştırıcı bunu bilmez (SRS NFR-MNT-02). İş akışı bir kümeyi
 * uygularken {@link #changeSet(long)} ile kümenin numarasını bildirir, çağrılar o kümeye bağlanır.
 */
public interface ControllerCallLog {

    void record(ControllerCall call);

    /** O an uygulanan değişiklik kümesi; iş parçacığına bağlıdır. */
    ThreadLocal<Long> CURRENT_CHANGE_SET = new ThreadLocal<>();

    /** Kapatılınca önceki duruma dönen kapsam ({@code try}-with-resources ile). */
    interface Scope extends AutoCloseable {
        @Override
        void close();
    }

    /** Bu iş parçacığında kapsam kapanana kadar yapılan çağrılar {@code changeSetId} kümesine bağlanır. */
    static Scope changeSet(long changeSetId) {
        Long previous = CURRENT_CHANGE_SET.get();
        CURRENT_CHANGE_SET.set(changeSetId);
        return () -> {
            if (previous == null) {
                CURRENT_CHANGE_SET.remove();
            } else {
                CURRENT_CHANGE_SET.set(previous);
            }
        };
    }

    /** O an uygulanan kümenin numarası; küme dışındaysa {@code null}. */
    static Long currentChangeSet() {
        return CURRENT_CHANGE_SET.get();
    }

    /**
     * Çağrıyı sırayla bütün kayıtlara verir. Birinin hatası ötekileri ve denetleyici işlemini durdurmaz:
     * kayıt yazılamadı diye ağdaki işlem yarıda kalmamalı. Hata günlüğe yazılır.
     */
    static ControllerCallLog all(ControllerCallLog... logs) {
        List<ControllerCallLog> list = List.of(logs);
        return call -> {
            for (ControllerCallLog log : list) {
                try {
                    log.record(call);
                } catch (RuntimeException e) {
                    LoggerFactory.getLogger(ControllerCallLog.class)
                            .error("Denetleyici çağrısı kaydedilemedi: {}", call.describe(), e);
                }
            }
        };
    }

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
