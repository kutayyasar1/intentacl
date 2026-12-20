package com.intentacl.adapter;

import java.util.List;
import java.util.Objects;

/**
 * Denetleyici çağrılarının kalıcı kaydı (SRS FR-41, {@code uygulama_kaydi}). Yalnızca eklenebilir.
 *
 * <p>{@link ControllerCallLog} olarak bağdaştırıcıya verilir; hangi çağrıların saklanacağına
 * {@link #worthStoring} karar verir.
 */
public interface ControllerCallStore extends ControllerCallLog {

    /** Yanıt gövdesinin saklanan en çok uzunluğu. */
    int MAX_STORED_BODY = 4000;

    /** Saklanmış bir çağrı. {@code changeSetId} çağrı bir kümenin onayı sırasında yapılmadıysa boş. */
    record StoredCall(long id, Long changeSetId, ControllerCall call) {
        public StoredCall {
            Objects.requireNonNull(call, "call");
        }
    }

    /**
     * Saklanan çağrılar, en yeni önce.
     *
     * @param changeSetId yalnızca bu kümenin çağrıları; boşsa hepsi
     * @param beforeId    yalnızca bu numaradan küçükler (sayfalama); boşsa en yeniden başlar
     */
    List<StoredCall> find(Long changeSetId, Long beforeId, int limit);

    /** Yazma çağrıları ve başarısız her çağrı saklanır; başarılı okumalar (GET) yalnızca günlüğe gider. */
    static boolean worthStoring(ControllerCall call) {
        return !call.success() || !"GET".equalsIgnoreCase(call.method());
    }

    /** Gövdeyi saklanabilir uzunluğa indirir. */
    static String clip(String body) {
        return body.length() <= MAX_STORED_BODY ? body
                : body.substring(0, MAX_STORED_BODY) + "… (" + body.length() + " karakter)";
    }
}
