# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | llama3.1:8b |
| İstem şablonu | v9 |
| Niyet cümlesi | 60 |
| Zaman | 2026-12-21T03:11:18.661311800Z |
| Toplam süre | 682 sn |

## Genel sonuç

**Doğruluk: %23,3** (14 / 60)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 21 | %35,0 |
| DOGRU | 14 | %23,3 |
| YANLIS_DURUM | 9 | %15,0 |
| YANLIS_KURAL | 16 | %26,7 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| silme_belirsiz | 1 | 9 | %11,1 |
| silme_cift | 4 | 9 | %44,4 |
| silme_tek | 8 | 30 | %26,7 |
| silme_yok | 1 | 12 | %8,3 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 24 | %40,0 |
| 2 | 13 | %21,7 |
| 3 | 23 | %38,3 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 0 |
| Oranı | %0,0 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 8098 ms |
| Ortalama gecikme | 11365 ms |
| Toplam token | 283687 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (46)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| H3-T-01#1 | silme_tek | CEVIRILEMEDI | Can you drop the rule that lets guest_net use HTTPS on web_server? | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H3-T-01#2 | silme_tek | CEVIRILEMEDI | Please revoke the permission granted to the guest Wi-Fi network for connections to TCP port 443 on the company’s public web server. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H3-T-03#1 | silme_tek | CEVIRILEMEDI | Get rid of the rule letting lab_net send DNS queries over UDP to the DMZ. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H3-T-03#2 | silme_tek | CEVIRILEMEDI | Delete the entry that permits traffic from the student computer lab network to UDP destination port 53 on the server subnet. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H3-T-03#3 | silme_tek | CEVIRILEMEDI | Öğrenci laboratuvarı ağından sunucu ağına UDP üzerinden DNS sorgusu göndermeye izin veren kurala artık gerek yok. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H3-T-04#1 | silme_tek | YANLIS_KURAL | Undo the ICMP allow rule from mgmt_net to the controller. | kurallar farklı: beklenen [SIL[aktif 3] ALLOW 10.0.9.0/24->10.0.0.254/32 ICMP/any], gelen [SIL[aktif 4] DENY 10.0.4.0/24->10.0.0.254/32 ICMP/any] |
| H3-T-04#2 | silme_tek | CEVIRILEMEDI | The rule permitting ICMP traffic to the SDN controller from the IT management network is no longer needed and should be deleted. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H3-T-04#3 | silme_tek | CEVIRILEMEDI | BT yönetim ağından SDN denetleyicisine giden ICMP trafiğine verdiğimiz izni geri alır mısın? | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H3-T-05#1 | silme_tek | YANLIS_KURAL | Lose the catch-all block from lab_net to accounting, but keep both exceptions. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.10/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.2.10/32 ICMP/any, ALLOW 10.0.5.0/24->10.0.2.10/32 TCP/443, DENY 10.0.3.0/24->10.0.2.10/32 ANY/any, DENY 10.0.5.0/24->10.0.2.10/32 ANY/any] |
| H3-T-05#2 | silme_tek | YANLIS_KURAL | For traffic from the student lab network to the accounting server, remove only the deny rule that matches every protocol and port, leaving the individual permits in place. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.10/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.2.10/32 ICMP/any, ALLOW 10.0.5.0/24->10.0.2.10/32 TCP/443, DENY 10.0.3.0/24->10.0.2.10/32 ANY/any, DENY 10.0.5.0/24->10.0.2.10/32 ANY/any] |
| H3-T-05#3 | silme_tek | YANLIS_KURAL | Laboratuvar ağından muhasebe sunucusuna giden trafik için konan genel engeli kaldırın, iki izin kuralı da kalsın. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.10/32 ANY/any], gelen [SIL[aktif 1] ALLOW 10.0.5.0/24->10.0.2.10/32 TCP/443, SIL[aktif 3] ALLOW 10.0.5.0/24->10.0.2.10/32 ICMP/any] |
| H3-T-06#1 | silme_tek | YANLIS_KURAL | Take out the MySQL exception for web_server on db_server. | kurallar farklı: beklenen [SIL[aktif 1] ALLOW 10.0.1.10/32->10.0.2.20/32 TCP/3306], gelen [ALLOW 10.0.1.10/32->10.0.2.20/32 TCP/3306, DENY 10.0.1.10/32->10.0.2.20/32 ANY/any] |
| H3-T-06#2 | silme_tek | YANLIS_KURAL | Withdraw the rule permitting the public website server to connect to TCP port 3306 on the main database server, retaining the general deny rule. | kurallar farklı: beklenen [SIL[aktif 1] ALLOW 10.0.1.10/32->10.0.2.20/32 TCP/3306], gelen [SIL[aktif 3] DENY 10.0.1.10/32->10.0.2.20/32 ANY/any, SIL[aktif 4] ALLOW 10.0.2.10/32->10.0.2.20/32 TCP/3306] |
| H3-T-06#3 | silme_tek | YANLIS_KURAL | Web sunucusunun ana veritabanı sunucusuna MySQL üzerinden bağlanmasına izin veren kuralı silelim, genel engel kalsın. | kurallar farklı: beklenen [SIL[aktif 1] ALLOW 10.0.1.10/32->10.0.2.20/32 TCP/3306], gelen [SIL[aktif 1] ALLOW 10.0.1.10/32->10.0.2.20/32 TCP/3306, SIL[aktif 3] DENY 10.0.1.10/32->10.0.2.20/32 ANY/any] |
| H3-T-08#1 | silme_tek | YANLIS_KURAL | Can we ditch the blanket allow from mgmt_net to accounting and keep the blocks? | kurallar farklı: beklenen [SIL[aktif 3] ALLOW 10.0.9.0/24->10.0.2.10/32 ANY/any], gelen [DENY 10.0.9.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.9.0/24->10.0.2.10/32 TCP/80] |
| H3-T-08#2 | silme_tek | YANLIS_KURAL | Revoke the rule permitting all protocols and ports from the IT management network to the accounting server without altering the service-specific denials. | kurallar farklı: beklenen [SIL[aktif 3] ALLOW 10.0.9.0/24->10.0.2.10/32 ANY/any], gelen [DENY 10.0.9.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.9.0/24->10.0.2.10/32 TCP/80] |
| H3-T-08#3 | silme_tek | YANLIS_KURAL | BT yönetim ağından muhasebe sunucusuna tüm protokoller için erişim sağlayan genel izin kuralını silin, engeller kalsın. | kurallar farklı: beklenen [SIL[aktif 3] ALLOW 10.0.9.0/24->10.0.2.10/32 ANY/any], gelen [SIL[aktif 1] DENY 10.0.9.0/24->10.0.2.10/32 TCP/80, SIL[aktif 2] DENY 10.0.9.0/24->10.0.2.10/32 TCP/3389] |
| H3-T-09#1 | silme_tek | YANLIS_KURAL | Can we lift the block and let accounting reach mail_server over SMTP again? | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.2.10/32->10.0.1.30/32 TCP/25], gelen [SIL[aktif 2] DENY 10.0.2.10/32->10.0.1.30/32 TCP/25, SIL[aktif 4] DENY 10.0.2.20/32->10.0.1.30/32 TCP/25] |
| H3-T-09#2 | silme_tek | YANLIS_KURAL | Remove the entry denying connections to TCP port 25 on the company email server when the source is the accounting department server. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.2.10/32->10.0.1.30/32 TCP/25], gelen [ALLOW 10.0.2.10/32->10.0.1.30/32 ICMP/any, ALLOW 10.0.2.10/32->10.0.1.30/32 TCP/443, DENY 10.0.2.10/32->10.0.1.30/32 TCP/25] |
| H3-T-10#1 | silme_tek | CEVIRILEMEDI | Drop the only allow rule from staff_net to accounting. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H3-T-10#2 | silme_tek | CEVIRILEMEDI | The rule granting the employee office network remote desktop access to the accounting department server is obsolete and should be withdrawn. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H3-T-10#3 | silme_tek | YANLIS_DURUM | Ofis ağından muhasebe sunucusunun 3389 numaralı TCP portuna bağlantı izni veren kuralı kaldırır mısınız? | kural beklenirken belirsiz döndü: Ofis ağından muhasebe sunucusunun 3389 numaralı TCP portuna bağlantı izni veren kural ağda aktif mi? |
| H3-C-01#1 | silme_cift | YANLIS_KURAL | Get rid of both blocks between guest_net and lab_net. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.3.0/24->10.0.5.0/24 ANY/any, SIL[aktif 3] DENY 10.0.5.0/24->10.0.3.0/24 ANY/any], gelen [DENY 10.0.3.0/24->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.4.0/24 TCP/3389] |
| H3-C-02#1 | silme_cift | CEVIRILEMEDI | Can we scrap both rules that make it HTTPS only from staff_net to file_server? | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): kurallar[0] ile aynı kural; tekrar eden kurallar kaldırılmalı |
| H3-C-02#2 | silme_cift | YANLIS_KURAL | Please retire the two entries governing access from the employee office network to the internal file sharing server, including both the TCP port 443 permit and the general deny. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.4.0/24->10.0.1.20/32 ANY/any, SIL[aktif 3] ALLOW 10.0.4.0/24->10.0.1.20/32 TCP/443], gelen [DENY 10.0.4.0/24->10.0.1.20/32 ANY/any, DENY 10.0.5.0/24->10.0.1.20/32 ANY/any] |
| H3-C-02#3 | silme_cift | YANLIS_KURAL | Ofis ağından dosya sunucusuna erişimi yalnızca HTTPS ile sınırlayan iki kuralı da silin, hem HTTPS izni hem de genel engel kalksın. | kesişen kuralların sırası yanlış: DENY 10.0.4.0/24->10.0.1.20/32 ANY/any ile ALLOW 10.0.4.0/24->10.0.1.20/32 TCP/443 arasında beklenen ikincisi önce, gelen aynı öncelik (sıra belirsiz) |
| H3-C-03#2 | silme_cift | YANLIS_KURAL | Please remove the two rules denying the IT management network access to TCP ports 80 and 3389 on the public website server, leaving the ICMP restriction in place. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.9.0/24->10.0.1.10/32 TCP/3389, SIL[aktif 4] DENY 10.0.9.0/24->10.0.1.10/32 TCP/80], gelen [SIL[aktif 1] DENY 10.0.9.0/24->10.0.1.10/32 ICMP/any, SIL[aktif 2] DENY 10.0.9.0/24->10.0.1.10/32 TCP/3389] |
| H3-Y-01#1 | silme_yok | CEVIRILEMEDI | Can you lift the SSH block from guest_net to file_server? | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H3-Y-01#2 | silme_yok | CEVIRILEMEDI | Delete the rule that denies visitors on the guest Wi-Fi access to TCP port 22 on the internal file sharing server. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H3-Y-02#1 | silme_yok | YANLIS_DURUM | Drop the rule blocking RDP from staff_net to lab_net. | belirsiz beklenirken 1 kural üretildi |
| H3-Y-02#2 | silme_yok | CEVIRILEMEDI | With the employee office network as the source and the student computer lab network as the destination, remove the deny entry for TCP destination port 3389. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H3-Y-02#3 | silme_yok | CEVIRILEMEDI | Ofis ağından öğrenci laboratuvarı ağına giden RDP trafiğine konan engeli geri alın. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H3-Y-03#1 | silme_yok | YANLIS_DURUM | Get rid of the rule that lets lab_net use MySQL on db_server. | belirsiz beklenirken 1 kural üretildi |
| H3-Y-03#2 | silme_yok | YANLIS_DURUM | Please revoke the explicit permission for the student lab network to connect to TCP port 3306 on the main database server. | belirsiz beklenirken 1 kural üretildi |
| H3-Y-03#3 | silme_yok | YANLIS_DURUM | Öğrenci laboratuvarı ağındaki bilgisayarların ana veritabanı sunucusuna MySQL üzerinden bağlanmasına izin veren kuralı siler misiniz? | belirsiz beklenirken 1 kural üretildi |
| H3-Y-04#1 | silme_yok | CEVIRILEMEDI | Undo the ICMP block from the guest Wi-Fi to mgmt_net. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H3-Y-04#2 | silme_yok | CEVIRILEMEDI | Please delete the entry that rejects incoming ICMP traffic on the IT management network when the source is guest_net. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): "izin" veya "ret" olmalı |
| H3-Y-04#3 | silme_yok | YANLIS_DURUM | Misafir ağından BT yönetim ağına giden ICMP trafiğini engelleyen kurala artık gerek yok, kaldıralım. | belirsiz beklenirken 1 kural üretildi |
| H3-B-01#1 | silme_belirsiz | CEVIRILEMEDI | Can you take out the rule from web_server to file_server? | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H3-B-01#2 | silme_belirsiz | CEVIRILEMEDI | Please delete the access control entry whose source is the public company website server and whose destination is the internal file sharing server. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H3-B-01#3 | silme_belirsiz | YANLIS_DURUM | Şirketin web sunucusundan dosya sunucusuna giden trafikle ilgili kuralı kaldırır mısın? | belirsiz beklenirken 3 kural üretildi |
| H3-B-02#1 | silme_belirsiz | YANLIS_DURUM | Pull the allow rule from mgmt_net to db_server. | belirsiz beklenirken 1 kural üretildi |
| H3-B-02#2 | silme_belirsiz | CEVIRILEMEDI | Withdraw the entry granting the IT management network access to the main database server. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H3-B-03#1 | silme_belirsiz | CEVIRILEMEDI | Can you drop the rule that blocks guest_net from using a TCP service on mail_server? | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H3-B-03#2 | silme_belirsiz | YANLIS_DURUM | Remove the deny rule for a TCP service on the company email server that applies to connections from the visitor Wi-Fi network. | belirsiz beklenirken 2 kural üretildi |
| H3-B-03#3 | silme_belirsiz | CEVIRILEMEDI | Misafir Wi-Fi ağından e-posta sunucusundaki bir TCP hizmetine erişimi engelleyen kuralı kaldırın. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
