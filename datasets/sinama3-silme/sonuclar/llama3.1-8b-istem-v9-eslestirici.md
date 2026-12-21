# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | llama3.1:8b |
| İstem şablonu | v9-eslestirici |
| Niyet cümlesi | 60 |
| Zaman | 2026-12-21T05:15:20.773258Z |
| Toplam süre | 326 sn |

## Genel sonuç

**Doğruluk: %41,7** (25 / 60)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 1 | %1,7 |
| DOGRU | 25 | %41,7 |
| YANLIS_DURUM | 20 | %33,3 |
| YANLIS_KURAL | 14 | %23,3 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| silme_belirsiz | 6 | 9 | %66,7 |
| silme_cift | 5 | 9 | %55,6 |
| silme_tek | 6 | 30 | %20,0 |
| silme_yok | 8 | 12 | %66,7 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 49 | %81,7 |
| 2 | 8 | %13,3 |
| 3 | 3 | %5,0 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 0 |
| Oranı | %0,0 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 3443 ms |
| Ortalama gecikme | 5439 ms |
| Toplam token | 175269 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (35)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| H3-T-01#1 | silme_tek | YANLIS_DURUM | Can you drop the rule that lets guest_net use HTTPS on web_server? | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret guest_net → web_server tcp/https. Bu kaynak ile hedef arasındaki kurallar: [1000] ret guest_net → web_server tcp/http; [1100] izin guest_net → web_server tcp/https; [1000] ret guest_net → web_server tcp/ssh. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-T-01#2 | silme_tek | YANLIS_DURUM | Please revoke the permission granted to the guest Wi-Fi network for connections to TCP port 443 on the company’s public web server. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret guest_net → web_server tcp/https. Bu kaynak ile hedef arasındaki kurallar: [1000] ret guest_net → web_server tcp/http; [1100] izin guest_net → web_server tcp/https; [1000] ret guest_net → web_server tcp/ssh. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-T-01#3 | silme_tek | YANLIS_DURUM | Misafir Wi-Fi ağından şirketin web sunucusuna HTTPS erişimi sağlayan kuralı siler misiniz? | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret guest_net → web_server tcp/https. Bu kaynak ile hedef arasındaki kurallar: [1000] ret guest_net → web_server tcp/http; [1100] izin guest_net → web_server tcp/https; [1000] ret guest_net → web_server tcp/ssh. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-T-02#1 | silme_tek | YANLIS_DURUM | Lift the block so staff_net can reach file_server over RDP again. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: izin staff_net → file_server tcp/rdp. Bu kaynak ile hedef arasındaki kurallar: [1250] ret staff_net → file_server tcp/rdp; [1200] izin staff_net → file_server tcp/https; [1250] ret staff_net → file_server tcp/ssh. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-T-03#1 | silme_tek | YANLIS_DURUM | Get rid of the rule letting lab_net send DNS queries over UDP to the DMZ. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret lab_net → server_net udp/dns. Bu kaynak ile hedef arasındaki kurallar: [1100] ret lab_net → server_net tcp/ssh; [1100] izin lab_net → server_net tcp/https; [1150] izin lab_net → server_net udp/dns; [1000] ret lab_net → server_net icmp/any. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-T-03#2 | silme_tek | YANLIS_DURUM | Delete the entry that permits traffic from the student computer lab network to UDP destination port 53 on the server subnet. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret lab_net → server_net udp/dns. Bu kaynak ile hedef arasındaki kurallar: [1100] ret lab_net → server_net tcp/ssh; [1100] izin lab_net → server_net tcp/https; [1150] izin lab_net → server_net udp/dns; [1000] ret lab_net → server_net icmp/any. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-T-03#3 | silme_tek | YANLIS_DURUM | Öğrenci laboratuvarı ağından sunucu ağına UDP üzerinden DNS sorgusu göndermeye izin veren kurala artık gerek yok. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret lab_net → server_net udp/dns. Bu kaynak ile hedef arasındaki kurallar: [1100] ret lab_net → server_net tcp/ssh; [1100] izin lab_net → server_net tcp/https; [1150] izin lab_net → server_net udp/dns; [1000] ret lab_net → server_net icmp/any. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-T-04#1 | silme_tek | YANLIS_DURUM | Undo the ICMP allow rule from mgmt_net to the controller. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret mgmt_net → controller icmp/any. Bu kaynak ile hedef arasındaki kurallar: [1500] izin mgmt_net → controller tcp/https; [1500] izin mgmt_net → controller tcp/ssh; [1400] izin mgmt_net → controller icmp/any. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-T-04#2 | silme_tek | YANLIS_DURUM | The rule permitting ICMP traffic to the SDN controller from the IT management network is no longer needed and should be deleted. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret mgmt_net → controller icmp/any. Bu kaynak ile hedef arasındaki kurallar: [1500] izin mgmt_net → controller tcp/https; [1500] izin mgmt_net → controller tcp/ssh; [1400] izin mgmt_net → controller icmp/any. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-T-04#3 | silme_tek | YANLIS_DURUM | BT yönetim ağından SDN denetleyicisine giden ICMP trafiğine verdiğimiz izni geri alır mısın? | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret mgmt_net → controller icmp/any. Bu kaynak ile hedef arasındaki kurallar: [1500] izin mgmt_net → controller tcp/https; [1500] izin mgmt_net → controller tcp/ssh; [1400] izin mgmt_net → controller icmp/any. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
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
| H3-T-10#1 | silme_tek | YANLIS_DURUM | Drop the only allow rule from staff_net to accounting. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret staff_net → accounting tcp/rdp. Bu kaynak ile hedef arasındaki kurallar: [1100] ret staff_net → accounting tcp/ssh; [1100] ret staff_net → accounting tcp/http; [1000] ret staff_net → accounting icmp/any; [1200] izin staff_net → accounting tcp/rdp. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-T-10#2 | silme_tek | YANLIS_DURUM | The rule granting the employee office network remote desktop access to the accounting department server is obsolete and should be withdrawn. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret staff_net → accounting tcp/rdp. Bu kaynak ile hedef arasındaki kurallar: [1100] ret staff_net → accounting tcp/ssh; [1100] ret staff_net → accounting tcp/http; [1000] ret staff_net → accounting icmp/any; [1200] izin staff_net → accounting tcp/rdp. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-T-10#3 | silme_tek | YANLIS_DURUM | Ofis ağından muhasebe sunucusunun 3389 numaralı TCP portuna bağlantı izni veren kuralı kaldırır mısınız? | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret staff_net → accounting tcp/rdp. Bu kaynak ile hedef arasındaki kurallar: [1100] ret staff_net → accounting tcp/ssh; [1100] ret staff_net → accounting tcp/http; [1000] ret staff_net → accounting icmp/any; [1200] izin staff_net → accounting tcp/rdp. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-C-01#1 | silme_cift | YANLIS_KURAL | Get rid of both blocks between guest_net and lab_net. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.3.0/24->10.0.5.0/24 ANY/any, SIL[aktif 3] DENY 10.0.5.0/24->10.0.3.0/24 ANY/any], gelen [DENY 10.0.3.0/24->10.0.4.0/24 ANY/any, DENY 10.0.3.0/24->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.3.0/24 ANY/any, DENY 10.0.5.0/24->10.0.4.0/24 TCP/3389] |
| H3-C-02#1 | silme_cift | CEVIRILEMEDI | Can we scrap both rules that make it HTTPS only from staff_net to file_server? | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): kurallar[0] ile aynı kural; tekrar eden kurallar kaldırılmalı |
| H3-C-02#2 | silme_cift | YANLIS_KURAL | Please retire the two entries governing access from the employee office network to the internal file sharing server, including both the TCP port 443 permit and the general deny. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.4.0/24->10.0.1.20/32 ANY/any, SIL[aktif 3] ALLOW 10.0.4.0/24->10.0.1.20/32 TCP/443], gelen [DENY 10.0.4.0/24->10.0.1.20/32 ANY/any, DENY 10.0.5.0/24->10.0.1.20/32 ANY/any] |
| H3-C-03#2 | silme_cift | YANLIS_KURAL | Please remove the two rules denying the IT management network access to TCP ports 80 and 3389 on the public website server, leaving the ICMP restriction in place. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.9.0/24->10.0.1.10/32 TCP/3389, SIL[aktif 4] DENY 10.0.9.0/24->10.0.1.10/32 TCP/80], gelen [SIL[aktif 1] DENY 10.0.9.0/24->10.0.1.10/32 ICMP/any, SIL[aktif 2] DENY 10.0.9.0/24->10.0.1.10/32 TCP/3389] |
| H3-Y-03#1 | silme_yok | YANLIS_DURUM | Get rid of the rule that lets lab_net use MySQL on db_server. | belirsiz beklenirken 1 kural üretildi |
| H3-Y-03#2 | silme_yok | YANLIS_DURUM | Please revoke the explicit permission for the student lab network to connect to TCP port 3306 on the main database server. | belirsiz beklenirken 1 kural üretildi |
| H3-Y-03#3 | silme_yok | YANLIS_DURUM | Öğrenci laboratuvarı ağındaki bilgisayarların ana veritabanı sunucusuna MySQL üzerinden bağlanmasına izin veren kuralı siler misiniz? | belirsiz beklenirken 1 kural üretildi |
| H3-Y-04#3 | silme_yok | YANLIS_DURUM | Misafir ağından BT yönetim ağına giden ICMP trafiğini engelleyen kurala artık gerek yok, kaldıralım. | belirsiz beklenirken 1 kural üretildi |
| H3-B-01#3 | silme_belirsiz | YANLIS_DURUM | Şirketin web sunucusundan dosya sunucusuna giden trafikle ilgili kuralı kaldırır mısın? | belirsiz beklenirken 3 kural üretildi |
| H3-B-02#1 | silme_belirsiz | YANLIS_DURUM | Pull the allow rule from mgmt_net to db_server. | belirsiz beklenirken 1 kural üretildi |
| H3-B-03#2 | silme_belirsiz | YANLIS_DURUM | Remove the deny rule for a TCP service on the company email server that applies to connections from the visitor Wi-Fi network. | belirsiz beklenirken 2 kural üretildi |
