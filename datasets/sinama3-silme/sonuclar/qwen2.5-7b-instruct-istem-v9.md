# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | qwen2.5:7b-instruct |
| İstem şablonu | v9 |
| Niyet cümlesi | 60 |
| Zaman | 2026-12-21T02:59:51.389083600Z |
| Toplam süre | 279 sn |

## Genel sonuç

**Doğruluk: %38,3** (23 / 60)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 2 | %3,3 |
| DOGRU | 23 | %38,3 |
| YANLIS_DURUM | 26 | %43,3 |
| YANLIS_KURAL | 9 | %15,0 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| silme_belirsiz | 5 | 9 | %55,6 |
| silme_cift | 4 | 9 | %44,4 |
| silme_tek | 6 | 30 | %20,0 |
| silme_yok | 8 | 12 | %66,7 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 23 | %38,3 |
| 2 | 33 | %55,0 |
| 3 | 4 | %6,7 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 0 |
| Oranı | %0,0 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 3954 ms |
| Ortalama gecikme | 4658 ms |
| Toplam token | 267848 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (37)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| H3-T-01#1 | silme_tek | YANLIS_DURUM | Can you drop the rule that lets guest_net use HTTPS on web_server? | kural beklenirken belirsiz döndü: Hangi kuralı kaldırmak istediğinizi belirtir misiniz? Belirtilen kural, mevcut kurallar arasında bulunamadı. |
| H3-T-01#2 | silme_tek | YANLIS_DURUM | Please revoke the permission granted to the guest Wi-Fi network for connections to TCP port 443 on the company’s public web server. | kural beklenirken belirsiz döndü: Hangi kuralı kaldırmak istediğinizi belirtir misiniz? |
| H3-T-01#3 | silme_tek | YANLIS_DURUM | Misafir Wi-Fi ağından şirketin web sunucusuna HTTPS erişimi sağlayan kuralı siler misiniz? | kural beklenirken belirsiz döndü: Hangi kuralı silmek istediğinizi belirtir misiniz? |
| H3-T-02#1 | silme_tek | YANLIS_DURUM | Lift the block so staff_net can reach file_server over RDP again. | kural beklenirken belirsiz döndü: Hangi kuralın silinmesini istiyorsunuz? Lütfen kaynak adresi, hedef adresi ve protokolü belirtin. |
| H3-T-03#1 | silme_tek | YANLIS_DURUM | Get rid of the rule letting lab_net send DNS queries over UDP to the DMZ. | kural beklenirken belirsiz döndü: Hangi kuralı kaldırmak istediğinizi belirtir misiniz? |
| H3-T-03#2 | silme_tek | YANLIS_DURUM | Delete the entry that permits traffic from the student computer lab network to UDP destination port 53 on the server subnet. | kural beklenirken belirsiz döndü: Hangi ağdan (kaynak) hangi hizmete (hedef_port) giden trafiğe (protokol) izin veren aktif bir kural var? |
| H3-T-03#3 | silme_tek | YANLIS_DURUM | Öğrenci laboratuvarı ağından sunucu ağına UDP üzerinden DNS sorgusu göndermeye izin veren kurala artık gerek yok. | kural beklenirken belirsiz döndü: Hangi kuralın silinmesi istendiğini belirtmek için lütfen kaynak ve hedef ağları ve protokolü belirtin. |
| H3-T-04#1 | silme_tek | YANLIS_DURUM | Undo the ICMP allow rule from mgmt_net to the controller. | kural beklenirken belirsiz döndü: Hangi ICMP izni silinecek? Mümkün olan seçenekler: Yönetim ağından SDN denetleyicisine giden ICMP trafiğine izin verilir. |
| H3-T-04#2 | silme_tek | YANLIS_KURAL | The rule permitting ICMP traffic to the SDN controller from the IT management network is no longer needed and should be deleted. | kurallar farklı: beklenen [SIL[aktif 3] ALLOW 10.0.9.0/24->10.0.0.254/32 ICMP/any], gelen [SIL[aktif 4] DENY 10.0.4.0/24->10.0.0.254/32 ICMP/any] |
| H3-T-04#3 | silme_tek | YANLIS_DURUM | BT yönetim ağından SDN denetleyicisine giden ICMP trafiğine verdiğimiz izni geri alır mısın? | kural beklenirken belirsiz döndü: Hangi ICMP trafiğine izni geri almak istediğinizi belirtir misiniz? |
| H3-T-05#1 | silme_tek | YANLIS_KURAL | Lose the catch-all block from lab_net to accounting, but keep both exceptions. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.10/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.2.10/32 ICMP/any, ALLOW 10.0.5.0/24->10.0.2.10/32 TCP/443] |
| H3-T-05#2 | silme_tek | YANLIS_KURAL | For traffic from the student lab network to the accounting server, remove only the deny rule that matches every protocol and port, leaving the individual permits in place. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.10/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.2.10/32 ICMP/any, ALLOW 10.0.5.0/24->10.0.2.10/32 TCP/443, SIL[aktif 4] DENY 10.0.3.0/24->10.0.2.10/32 ANY/any] |
| H3-T-05#3 | silme_tek | YANLIS_KURAL | Laboratuvar ağından muhasebe sunucusuna giden trafik için konan genel engeli kaldırın, iki izin kuralı da kalsın. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.10/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.2.10/32 ICMP/any, ALLOW 10.0.5.0/24->10.0.2.10/32 TCP/443, DENY 10.0.5.0/24->10.0.2.10/32 ANY/any] |
| H3-T-06#1 | silme_tek | YANLIS_DURUM | Take out the MySQL exception for web_server on db_server. | kural beklenirken belirsiz döndü: Hangi kuralı silmek istediğinizi belirtir misiniz? |
| H3-T-06#2 | silme_tek | YANLIS_DURUM | Withdraw the rule permitting the public website server to connect to TCP port 3306 on the main database server, retaining the general deny rule. | kural beklenirken belirsiz döndü: Hangi kuralı silmek istediğinizi belirtir misiniz? |
| H3-T-06#3 | silme_tek | YANLIS_DURUM | Web sunucusunun ana veritabanı sunucusuna MySQL üzerinden bağlanmasına izin veren kuralı silelim, genel engel kalsın. | kural beklenirken belirsiz döndü: Hangi kuralı sileceğimize dair daha fazla bilgi isteyebiliriz. Web sunucusunun ana veritabanı sunucusuna MySQL üzerinden bağlanmasına izin veren kuralı belirtir misiniz? |
| H3-T-07#1 | silme_tek | YANLIS_KURAL | Lift the ICMP block from staff_net to lab_net, just in that direction. | kurallar farklı: beklenen [SIL[aktif 4] DENY 10.0.4.0/24->10.0.5.0/24 ICMP/any], gelen [DENY 10.0.4.0/24->10.0.5.0/24 ANY/any] |
| H3-T-08#1 | silme_tek | YANLIS_KURAL | Can we ditch the blanket allow from mgmt_net to accounting and keep the blocks? | kurallar farklı: beklenen [SIL[aktif 3] ALLOW 10.0.9.0/24->10.0.2.10/32 ANY/any], gelen [DENY 10.0.9.0/24->10.0.2.10/32 ANY/any] |
| H3-T-08#2 | silme_tek | YANLIS_KURAL | Revoke the rule permitting all protocols and ports from the IT management network to the accounting server without altering the service-specific denials. | kurallar farklı: beklenen [SIL[aktif 3] ALLOW 10.0.9.0/24->10.0.2.10/32 ANY/any], gelen [DENY 10.0.9.0/24->10.0.2.10/32 ANY/any] |
| H3-T-08#3 | silme_tek | CEVIRILEMEDI | BT yönetim ağından muhasebe sunucusuna tüm protokoller için erişim sağlayan genel izin kuralını silin, engeller kalsın. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H3-T-09#1 | silme_tek | YANLIS_DURUM | Can we lift the block and let accounting reach mail_server over SMTP again? | kural beklenirken belirsiz döndü: Hangi kuralı kaldırmak istediğinizi belirtir misiniz? |
| H3-T-10#1 | silme_tek | YANLIS_DURUM | Drop the only allow rule from staff_net to accounting. | kural beklenirken belirsiz döndü: Hangi kuralı silmek istediğinizi belirtir misiniz? |
| H3-T-10#2 | silme_tek | YANLIS_KURAL | The rule granting the employee office network remote desktop access to the accounting department server is obsolete and should be withdrawn. | kurallar farklı: beklenen [SIL[aktif 5] ALLOW 10.0.4.0/24->10.0.2.10/32 TCP/3389], gelen [DENY 10.0.4.0/24->10.0.2.10/32 TCP/3389] |
| H3-T-10#3 | silme_tek | YANLIS_DURUM | Ofis ağından muhasebe sunucusunun 3389 numaralı TCP portuna bağlantı izni veren kuralı kaldırır mısınız? | kural beklenirken belirsiz döndü: Hangi kuralı kaldırmak istediğinizi belirtir misiniz? Muhasebe sunucusuna giden RDP trafiğine izin veren kuralı belirtir misiniz? |
| H3-C-01#1 | silme_cift | YANLIS_KURAL | Get rid of both blocks between guest_net and lab_net. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.3.0/24->10.0.5.0/24 ANY/any, SIL[aktif 3] DENY 10.0.5.0/24->10.0.3.0/24 ANY/any], gelen [SIL[aktif 1] DENY 10.0.3.0/24->10.0.5.0/24 ANY/any, SIL[aktif 2] DENY 10.0.3.0/24->10.0.4.0/24 ANY/any] |
| H3-C-01#3 | silme_cift | CEVIRILEMEDI | Misafir Wi-Fi ağıyla öğrenci laboratuvarı ağı arasındaki trafiği iki yönde de engelleyen iki kuralı birden kaldıralım. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): "izin" veya "ret" olmalı; "izin" veya "ret" olmalı |
| H3-C-02#1 | silme_cift | YANLIS_DURUM | Can we scrap both rules that make it HTTPS only from staff_net to file_server? | kural beklenirken belirsiz döndü: Hangi kuralı kaldırmak istediğinizi belirtir misiniz? 'staff_net' ağından 'file_server'ye giden tüm trafiğe izin verme' ve 'staff_net' ağından 'file_server'ye giden HTTPS trafiğine izin verme' kurallarını belirtirsiniz. |
| H3-C-02#2 | silme_cift | YANLIS_DURUM | Please retire the two entries governing access from the employee office network to the internal file sharing server, including both the TCP port 443 permit and the general deny. | kural beklenirken belirsiz döndü: Hangi kuralı silmek istediğinizi belirtir misiniz? |
| H3-C-02#3 | silme_cift | YANLIS_DURUM | Ofis ağından dosya sunucusuna erişimi yalnızca HTTPS ile sınırlayan iki kuralı da silin, hem HTTPS izni hem de genel engel kalksın. | kural beklenirken belirsiz döndü: Hangi kuralı silmek istediğinizi belirtir misiniz? |
| H3-Y-03#1 | silme_yok | YANLIS_DURUM | Get rid of the rule that lets lab_net use MySQL on db_server. | belirsiz beklenirken 1 kural üretildi |
| H3-Y-03#2 | silme_yok | YANLIS_DURUM | Please revoke the explicit permission for the student lab network to connect to TCP port 3306 on the main database server. | belirsiz beklenirken 1 kural üretildi |
| H3-Y-03#3 | silme_yok | YANLIS_DURUM | Öğrenci laboratuvarı ağındaki bilgisayarların ana veritabanı sunucusuna MySQL üzerinden bağlanmasına izin veren kuralı siler misiniz? | belirsiz beklenirken 1 kural üretildi |
| H3-Y-04#2 | silme_yok | YANLIS_DURUM | Please delete the entry that rejects incoming ICMP traffic on the IT management network when the source is guest_net. | belirsiz beklenirken 1 kural üretildi |
| H3-B-01#2 | silme_belirsiz | YANLIS_DURUM | Please delete the access control entry whose source is the public company website server and whose destination is the internal file sharing server. | belirsiz beklenirken 1 kural üretildi |
| H3-B-01#3 | silme_belirsiz | YANLIS_DURUM | Şirketin web sunucusundan dosya sunucusuna giden trafikle ilgili kuralı kaldırır mısın? | belirsiz beklenirken 2 kural üretildi |
| H3-B-02#1 | silme_belirsiz | YANLIS_DURUM | Pull the allow rule from mgmt_net to db_server. | belirsiz beklenirken 1 kural üretildi |
| H3-B-03#3 | silme_belirsiz | YANLIS_DURUM | Misafir Wi-Fi ağından e-posta sunucusundaki bir TCP hizmetine erişimi engelleyen kuralı kaldırın. | belirsiz beklenirken 1 kural üretildi |
