package com.intentacl.adapter.dataset;

import com.intentacl.adapter.ControllerRule;
import com.intentacl.adapter.RyuStubServer.StubResponse;
import com.intentacl.rule.AclRule;

import java.util.List;
import java.util.Map;

/**
 * {@code datasets/bagdastirici/*.json} dosyalarındaki tek bir bağdaştırıcı test vakası.
 * Biçim {@code datasets/bagdastirici/README.md} dosyasında anlatılmıştır.
 *
 * @param file             vakanın geldiği dosya adı
 * @param name             vaka adı (dosya içinde tek)
 * @param description      vakanın ne sınadığı
 * @param operation        çalıştırılacak bağdaştırıcı işlemi
 * @param rule             {@code ekle} işlemi için ara temsil kuralı
 * @param controllerRule   {@code sil} işlemi için silinecek denetleyici kuralı
 * @param responses        sahte Ryu'nun sırayla döneceği yanıtlar
 * @param expectedRequests bağdaştırıcının göndermesi beklenen istekler, sırayla
 * @param expectedRules    işlemin döndürmesi beklenen denetleyici kuralları
 * @param expectError      işlemin hata vermesi mi bekleniyor
 * @param expectedError    hata iletisinde geçmesi beklenen metin ({@code expectError} ise)
 * @param expectedReachable denetleyiciye ulaşılabildiği beklentisi; {@code null} ise denetlenmez
 */
public record AdapterCase(
        String file,
        String name,
        String description,
        Operation operation,
        AclRule rule,
        ControllerRule controllerRule,
        List<StubResponse> responses,
        List<ExpectedRequest> expectedRequests,
        List<ControllerRule> expectedRules,
        boolean expectError,
        String expectedError,
        Boolean expectedReachable) {

    /** Vakanın raporlarda kullanılan kimliği: "dosya / vaka adı". */
    public String id() {
        return file + " / " + name;
    }

    /** Dosyadaki {@code islem} alanının değerleri. */
    public enum Operation {
        /** Güvenlik duvarı modülünü etkinleştirir. */
        ETKINLESTIR,
        /** Modülü etkinleştirir ve varsayılan politika kuralını garanti eder. */
        HAZIRLA,
        /** Denetleyicideki kuralları okur. */
        LISTELE,
        /** Bir ara temsil kuralını ekler. */
        EKLE,
        /** Bir denetleyici kuralını siler. */
        SIL
    }

    /**
     * Bağdaştırıcının göndermesi beklenen istek.
     *
     * @param method HTTP yöntemi
     * @param path   istek yolu
     * @param body   istek gövdesi; {@code null} ise gövdesiz istek beklenir. Alan sırası da
     *               karşılaştırılır, çünkü aynı kural her zaman aynı gövdeyi üretmelidir
     *               (SRS NFR-REL-01)
     */
    public record ExpectedRequest(String method, String path, Map<String, Object> body) {

        public String describe() {
            return method + " " + path + (body == null ? "" : " " + body);
        }
    }
}
