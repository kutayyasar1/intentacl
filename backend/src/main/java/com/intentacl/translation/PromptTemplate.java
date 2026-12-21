package com.intentacl.translation;

import com.intentacl.context.Inventory;
import com.intentacl.context.InventoryObject;
import com.intentacl.context.InventoryObjectType;
import com.intentacl.llm.LlmRequest;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Çeviri istemini kurar (SDD 5.3).
 *
 * <p>İstem iki parçadır: davranışı anlatan sabit sistem iletisi ve her niyette değişen kullanıcı
 * iletisi (envanter, aktif kurallar, niyet metni, varsa önceki denemenin hata özeti).
 *
 * <p>{@link #VERSION} her çeviri denemesiyle kaydedilir (SRS FR-13). Şablon değiştirilirse bu
 * sürüm de artırılmalıdır; böylece deney sonuçları hangi istemle elde edildiği bilinerek
 * karşılaştırılabilir.
 *
 * <p><b>Dil üzerine açık bir seçim.</b> Bu şablon Türkçedir, ara temsilin alan adları da şemadan
 * ötürü Türkçedir; buna karşılık test kümesindeki niyet cümleleri İngilizcedir
 * ({@code datasets/tools/niyet-uretim-istemi.md} böyle istemektedir). Yani model, Türkçe yönergeyle
 * İngilizce bir isteği Türkçe alan adlarına çevirmektedir. Büyük modeller için sorun değildir, ancak
 * küçük yerel modellerde başarımı düşürebilir. Bu bilinçli bir seçimdir, gözden kaçmış bir durum
 * değildir: şablonun İngilizce bir {@code v2} sürümü yazılıp aynı 200 cümlede karşılaştırılabilir ve
 * bu karşılaştırma YB-16'nın (model/istem karşılaştırması) doğal bir parçasıdır. Ölçüm yapılmadan
 * hangisinin daha iyi olduğu varsayılmamalıdır.
 */
public final class PromptTemplate {

    /**
     * İstem şablonunun sürümü. Şablon değişirse artırılır (SRS FR-13).
     *
     * <p>v5–v8'in sistem iletisi v4 ile aynıdır. Fark, sorunlu bir yanıtın yeniden istenmesidir
     * ({@link com.intentacl.validation.SelfConsistency}): v5 kuralları birbirini gölgeleyen yanıtın yalnızca
     * nedenini anlatıyordu, v6 somut düzeltmeyi de söyler, v7 hiçbir trafiği değiştirmeyen izin kuralını da
     * geri gönderir, v8 bu etkisiz izin için eklenecek ret kuralını hazır JSON olarak verir (v7'nin genel
     * tarifini qwen2.5:7b yok saydı). Modelin gördüğü istem bu durumlarda değiştiği için sürüm artırıldı.
     *
     * <p>v9 sistem iletisine dokunur: madde 8'e, modelin görmediği bir şeye atıf yapan istekler
     * ("geçen hafta konuştuğumuz cihazlar" gibi) eklendi. Sınama kümesinde (21.12.2026) modelin böyle
     * isteklerde soru sormak yerine envanterden benzer bir ad seçtiği görüldü. O küme bu yüzden artık
     * "görülmüş" sayılır; v9'un etkisi ikinci, yeni bir sınama kümesiyle ölçülür.
     *
     * <p>v10 silme maddesini (7) değiştirir: model silinecek kuralı aktif kurallar listesinden kopyalamaz,
     * tarif eder (kaynak ve hedef zorunlu; eylem, protokol, port biliniyorsa). Eşleştirmeyi doğrulayıcı yapar;
     * eşleşme yoksa ya da birden çok kural uyuyorsa kullanıcıya kendisi sorar
     * ({@link com.intentacl.validation.IrValidator}). İkinci sınama kümesinde silme %20–40'ta kalmıştı.
     */
    public static final String VERSION = "v10";

    private static final ObjectMapper JSON = JsonMapper.builder().build();

    private PromptTemplate() {
    }

    /**
     * Modelin davranışını belirleyen sabit sistem iletisi.
     *
     * <p>Şemanın tamamı yerine kullanım için gereken kadarı anlatılır; çıktının şemaya uygunluğu
     * zaten {@link com.intentacl.validation.IrValidator} tarafından denetlenir.
     */
    public static String system() {
        return """
               Sen bir ağ güvenliği yardımcısısın. Görevin, doğal dilde yazılmış bir ağ erişim \
               isteğini güvenlik duvarı (ACL) kurallarına çevirmektir.

               YANIT BİÇİMİ
               Yalnızca tek bir JSON nesnesi döndür. Açıklama, giriş cümlesi, markdown kod çiti ekleme.

               Niyet anlaşıldıysa:
               {"durum":"tamam","kurallar":[{"oncelik":1000,"eylem":"ret","kaynak":"guest_net",\
               "hedef":"db_server","protokol":"any","hedef_port":"any","gerekce":"kısa açıklama"}]}

               Niyet belirsizse ya da envanterde olmayan bir ad geçiyorsa:
               {"durum":"belirsiz","soru":"kullanıcıya sorulacak netleştirme sorusu"}

               ALANLAR
               - oncelik: tam sayı. BÜYÜK değer önce değerlendirilir. İlk kural için 1000 kullan,
                 her ek kural için 100 artır.
               - eylem: "izin" (trafiğe izin ver) veya "ret" (engelle).
               - kaynak: trafiği gönderen taraf. Envanterdeki bir ad ya da "any".
               - hedef: erişilmek istenen taraf. Envanterdeki bir ad ya da "any".
               - protokol: "tcp", "udp", "icmp" ya da "any". Ping istekleri "icmp" demektir.
               - hedef_port: envanterdeki bir hizmet adı (ör. "https", "ssh"), tek port ya da "any".
               - gerekce: kuralın niyetle ilişkisini anlatan kısa Türkçe cümle.
               - islem: "ekle" (kural ağa eklenir) ya da "sil" (ağdaki kural kaldırılır).
                 Yazılmazsa "ekle" kabul edilir; yalnızca silme isteklerinde yazman gerekir.
                 Silme isteğinde yalnızca kaynak ve hedef zorunludur (bkz. madde 7).

               KURALLAR
               1. Adresleri IP ile değil, envanterdeki adlarla yaz. Envanterde olmayan bir ad
                  uydurma; böyle bir ad geçiyorsa durum "belirsiz" olmalı.
               2. protokol "icmp" veya "any" ise hedef_port mutlaka "any" olmalıdır.
               3. Bir hizmet adı yalnızca kendi protokolüyle kullanılır: "https" ve "ssh" tcp'dir,
                  "dns" udp'dir.
               4. "X, Y'ye yalnızca S hizmetiyle erişebilsin" isteği İKİ kural demektir:
                  - izin: kaynak X, hedef Y, S hizmetiyle
                  - ret:  kaynak X, hedef **yine Y**, protokol "any", hedef_port "any"
                  İzin kuralının öncelik SAYISI, ret kuralınınkinden BÜYÜK olmalıdır.
                  Ret kuralının hedefi "any" DEĞİLDİR. İstek X'in Y'ye erişimini sınırlar; X'in
                  başka yerlere erişimi hakkında hiçbir şey söylemez. Hedefe "any" yazarsan X'i
                  bütün ağdan kesersin, istenmeyen bir kısıtlama eklemiş olursun (bkz. madde 5).
                  Örnek — "guest_net, web_server'a yalnızca https ile erişsin":
                  {"oncelik":1100,"eylem":"izin","kaynak":"guest_net","hedef":"web_server",\
                  "protokol":"tcp","hedef_port":"https","gerekce":"..."} ve
                  {"oncelik":1000,"eylem":"ret","kaynak":"guest_net","hedef":"web_server",\
                  "protokol":"any","hedef_port":"any","gerekce":"..."}
               5. İstekte olmayan koşul ekleme: saat kısıtı, ek ağ, ek hizmet, istisna yazma.
               6. İstekte geçen her şeyi karşıla; eksik kural bırakma.
               7. Kullanıcı ağdaki bir kuralın KALDIRILMASINI istiyorsa ("engeli kaldır", "izni geri al",
                  "yeniden erişebilsin", "şu kuralı sil", "artık gerek yok"), bu bir SİLME isteğidir.
                  Silinecek kuralı listeden kopyalama, TARİF ET; eşleştirmeyi sistem yapar:
                  - "islem":"sil", kaynak ve hedef her zaman yazılır.
                  - Kullanıcı hizmeti, portu ya da protokolü söylediyse protokol ve hedef_port yaz;
                    "bütün trafik" diyorsa protokol "any", hedef_port "any". Söylemediyse ikisini de YAZMA.
                  - Kullanıcı engelden/yasaktan söz ediyorsa eylem "ret", izinden söz ediyorsa "izin" yaz;
                    belli değilse eylemi YAZMA.
                  - oncelik ve gerekce yazman gerekmez.
                  Kuralın ağda olup olmadığına sen karar verme: uyan kural yoksa ya da birden fazla kural
                  uyuyorsa sistem kullanıcıya kendisi sorar. Yalnızca kullanıcının sözünü ettiği kuralları
                  sil; aynı kaynak ve hedef arasındaki başka kurallara dokunma. Silme isteğine yeni kural
                  EKLEME: engeli kaldırmak için izin kuralı yazmak yanlıştır, engel kuralını sil.
                  Örnek — "lab_net yeniden db_server'a ssh ile bağlanabilsin":
                  {"durum":"tamam","kurallar":[{"islem":"sil","eylem":"ret","kaynak":"lab_net",\
                  "hedef":"db_server","protokol":"tcp","hedef_port":"ssh"}]}
                  Örnek — "guest_net ile web_server arasındaki HTTPS iznini kaldırın":
                  {"durum":"tamam","kurallar":[{"islem":"sil","eylem":"izin","kaynak":"guest_net",\
                  "hedef":"web_server","protokol":"tcp","hedef_port":"https"}]}
               8. İstek somut bir kural yazmaya yetmiyorsa kural UYDURMA: durum "belirsiz" ve bir
                  soru döndür. Kuralı ancak kaynağı, hedefi ve hizmeti istekten çıkarabiliyorsan
                  yaz. Şu gibi ifadeler tek başına kural yazmaya YETMEZ, çünkü kimin erişeceğini
                  ya da neyin kısıtlanacağını söylemezler:
                  "doğru kişiler", "yetkili olanlar", "gerçekten ihtiyacı olanlar",
                  "güvenliği sıkılaştıralım", "gereksiz erişimleri kapatalım",
                  "hassas sistemleri koruyalım", "uygun olmayan trafiği engelleyelim".
                  Bu durumlarda envanterdeki adlardan birini seçip kural yazmak YANLIŞTIR;
                  hangi kaynağın kastedildiğini soran bir soru döndür.
               9. İstek, sana VERİLMEMİŞ bir bilgiye atıf yapıyorsa da belirsizdir: önceki bir
                  konuşma, e-posta, toplantı, liste, rapor ya da "şu/o/bunlar" gibi neyi gösterdiği
                  belli olmayan sözler. Örnekler: "geçen hafta konuştuğumuz cihazlar", "Ahmet'in
                  söylediği sunucu", "tablodaki bilgisayarlar", "o servisler", "malum portlar".
                  Atıf kaynağa, hedefe ya da hizmete olabilir; hangisi bilinmiyorsa onu sor.
                  Envanterde bu atfa benzeyen bir ad olsa bile onu SEÇME: kullanıcı başka bir şeyi
                  kastediyor olabilir ve yanlış kural ağda istenmeyen trafiği keser ya da açar.
                  Buna karşılık envanterdeki açıklamaya uyan betimlemeler belirsiz DEĞİLDİR
                  ("misafir Wi-Fi" = guest_net, "muhasebe sunucusu" = accounting, "443 portu" = https):
                  bunları envanterdeki adla yaz.
               """;
    }

    /**
     * Niyete özgü kullanıcı iletisi.
     *
     * @param intent      kullanıcının niyet metni
     * @param inventory   ağ envanteri; adlar ve açıklamaları isteme konur
     * @param activeRules ağda hâlihazırda bulunan kurallar (ara temsil biçiminde); boş olabilir
     * @param feedback    önceki denemenin hata özeti (SRS FR-10); ilk denemede boş metin
     */
    public static String user(String intent, Inventory inventory,
                              List<Map<String, Object>> activeRules, String feedback) {
        Objects.requireNonNull(intent, "intent");
        Objects.requireNonNull(inventory, "inventory");
        if (intent.isBlank()) {
            throw new IllegalArgumentException("niyet metni boş olamaz");
        }
        StringBuilder sb = new StringBuilder();

        sb.append("AĞ ENVANTERİ\n");
        sb.append("Adresler (kaynak ve hedef olarak kullanılabilir):\n");
        appendObjects(sb, inventory, InventoryObjectType.SUBNET);
        appendObjects(sb, inventory, InventoryObjectType.HOST);
        sb.append("Hizmetler (hedef_port olarak kullanılabilir):\n");
        appendObjects(sb, inventory, InventoryObjectType.SERVICE);

        List<Map<String, Object>> rules = activeRules == null ? List.of() : activeRules;
        sb.append("\nAĞDAKİ AKTİF KURALLAR\n");
        if (rules.isEmpty()) {
            sb.append("(yok)\n");
        } else {
            sb.append(JSON.writerWithDefaultPrettyPrinter().writeValueAsString(rules)).append('\n');
        }

        sb.append("\nİSTEK\n").append(intent.strip()).append('\n');

        if (feedback != null && !feedback.isBlank()) {
            sb.append('\n').append(feedback.strip()).append('\n');
        }
        return sb.toString();
    }

    /** Sistem ve kullanıcı iletisini birlikte kurar. */
    public static LlmRequest request(String intent, Inventory inventory,
                                     List<Map<String, Object>> activeRules, String feedback) {
        return new LlmRequest(system(), user(intent, inventory, activeRules, feedback));
    }

    private static void appendObjects(StringBuilder sb, Inventory inventory, InventoryObjectType type) {
        boolean any = false;
        for (InventoryObject object : inventory.objects()) {
            if (object.type() != type) {
                continue;
            }
            any = true;
            sb.append("- ").append(object.name());
            if (type == InventoryObjectType.SERVICE) {
                sb.append(" (").append(object.value()).append(')');
            }
            if (object.description() != null && !object.description().isBlank()) {
                sb.append(": ").append(object.description());
            }
            sb.append('\n');
        }
        if (!any) {
            sb.append("- (yok)\n");
        }
    }
}
