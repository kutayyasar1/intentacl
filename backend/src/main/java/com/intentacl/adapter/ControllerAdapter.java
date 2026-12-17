package com.intentacl.adapter;

import com.intentacl.rule.AclRule;

import java.util.List;

/**
 * YB-12 – denetleyici bağdaştırıcısı arayüzü (SRS SW-01, AR-02).
 *
 * <p>Kural ekleme, silme ve listeleme işlemlerini denetleyiciden bağımsız biçimde tanımlar.
 * Yeni bir denetleyici desteği, çekirdek koda dokunmadan bu arayüzü gerçekleştiren bir sınıf
 * eklenerek sağlanır (SRS NFR-MNT-02, SW-02: ONOS).
 *
 * <p>Bütün yöntemler başarısızlıkta {@link ControllerException} atar ve her çağrıyı
 * {@link ControllerCallLog}'a yazar.
 */
public interface ControllerAdapter {

    /** Bağdaştırıcının adı; günlükte ve denetim kaydında kullanılır. */
    String name();

    /**
     * Denetleyiciyi IntentACL için kullanılabilir duruma getirir: güvenlik duvarı modülünü
     * etkinleştirir ve varsayılan politika kuralını (öncelik 1, "izin ver") yoksa ekler
     * (SRS 1.1.8; docs/ryu-deneme-notlari.md 3.3–3.4).
     *
     * <p>Birden çok kez çağrılabilir; var olan varsayılan kural yeniden eklenmez. Ryu yeniden
     * başlatıldığında kuralların tamamı silindiği için bu çağrı tekrarlanır (SDD Çizelge 4.2).
     *
     * @return varsayılan politika kuralı
     */
    ControllerRule prepare();

    /** Denetleyicideki kuralları okur. Varsayılan politika kuralı da listede yer alır. */
    List<ControllerRule> listRules();

    /**
     * Bir ara temsil kuralını denetleyiciye ekler.
     *
     * <p>Ryu {@code tp_dst} alanında tek port kabul ettiğinden, port aralığı içeren bir kural
     * port başına bir denetleyici kuralına bölünür; bu yüzden dönüş değeri birden fazla kural
     * içerebilir (SDD Çizelge 4.5, 5.6).
     *
     * @return eklenen denetleyici kuralları, gönderilme sırasıyla
     */
    List<ControllerRule> addRule(AclRule rule);

    /**
     * Kuralı yalnızca verilen anahtara ekler. Geri almada silinen bir kuralı yalnızca silindiği
     * anahtara geri koymak için kullanılır; {@link #addRule(AclRule)} ise yapılandırılmış anahtar
     * kümesine (çoğunlukla "all") yazar.
     */
    List<ControllerRule> addRule(AclRule rule, String switchId);

    /** Tek bir denetleyici kuralını siler. */
    void deleteRule(ControllerRule rule);

    /**
     * {@link #addRule} ile eklenmiş kuralları ters sırada siler (SRS FR-33: kısmi uygulama
     * hatasında geri alma). Silinemeyen kurallar varsa sonuncunun hatası atılır, ama önce
     * kalanların hepsi denenir.
     *
     * @return silinemeyen kurallar; hepsi silindiyse boş liste
     */
    default List<ControllerRule> deleteRules(List<ControllerRule> rules) {
        List<ControllerRule> failed = new java.util.ArrayList<>();
        for (int i = rules.size() - 1; i >= 0; i--) {
            try {
                deleteRule(rules.get(i));
            } catch (ControllerException e) {
                failed.add(rules.get(i));
            }
        }
        return List.copyOf(failed);
    }
}
