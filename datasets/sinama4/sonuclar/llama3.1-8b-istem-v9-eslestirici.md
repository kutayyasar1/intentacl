# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | llama3.1:8b |
| İstem şablonu | v9-eslestirici |
| Niyet cümlesi | 120 |
| Zaman | 2026-12-21T05:34:00.835163400Z |
| Toplam süre | 532 sn |

## Genel sonuç

**Doğruluk: %73,3** (88 / 120)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 1 | %0,8 |
| DOGRU | 88 | %73,3 |
| YANLIS_DURUM | 15 | %12,5 |
| YANLIS_KURAL | 16 | %13,3 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 5 | 15 | %33,3 |
| bilinmeyen_ad | 9 | 9 | %100,0 |
| herkese_hizmet_engelleme | 8 | 9 | %88,9 |
| hizmet_engelleme | 14 | 15 | %93,3 |
| icmp_engelleme | 9 | 9 | %100,0 |
| iki_yonlu_engelleme | 8 | 12 | %66,7 |
| silme | 6 | 18 | %33,3 |
| tam_engelleme | 8 | 9 | %88,9 |
| tek_hizmete_izin | 21 | 24 | %87,5 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 90 | %75,0 |
| 2 | 27 | %22,5 |
| 3 | 3 | %2,5 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 0 |
| Oranı | %0,0 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 2665 ms |
| Ortalama gecikme | 4438 ms |
| Toplam token | 313860 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (32)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| H4-T1-03#3 | tam_engelleme | YANLIS_KURAL | Öğrenci laboratuvarı ağına şirketin e-posta sunucusundan gelen tüm trafiği engelleyin. | kurallar farklı: beklenen [DENY 10.0.1.30/32->10.0.5.0/24 ANY/any], gelen [DENY 10.0.5.0/24->10.0.1.30/32 ANY/any] |
| H4-T3-03#3 | hizmet_engelleme | YANLIS_KURAL | Ofis ağından sunucu ağındaki hiçbir cihaza uzak masaüstüyle bağlanılamasın. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.1.0/24 TCP/3389], gelen [DENY 10.0.4.0/24->10.0.1.0/24 ANY/any] |
| H4-T5-02#3 | herkese_hizmet_engelleme | YANLIS_DURUM | SDN denetleyicisine uzak masaüstü erişimini herkes için engelleyelim. | kural beklenirken belirsiz döndü: Kullanıcıya sorulacak netleştirme sorusu: Hangi ağdan SDN denetleyicisine erişimi kısıtlayacağız? |
| H4-T4-01#1 | iki_yonlu_engelleme | YANLIS_KURAL | Cut all traffic both ways between the DMZ and lab_net. | kurallar farklı: beklenen [DENY 10.0.1.0/24->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.1.0/24 ANY/any], gelen [DENY 10.0.1.0/24->10.0.5.0/24 ANY/any] |
| H4-T4-02#3 | iki_yonlu_engelleme | YANLIS_KURAL | Muhasebe sunucusuyla SDN denetleyicisi birbirine hiçbir paket gönderemesin. | kurallar farklı: beklenen [DENY 10.0.0.254/32->10.0.2.10/32 ANY/any, DENY 10.0.2.10/32->10.0.0.254/32 ANY/any], gelen [DENY 10.0.2.10/32->10.0.0.254/32 ANY/any] |
| H4-T4-04#1 | iki_yonlu_engelleme | YANLIS_KURAL | No traffic either way between the guest Wi-Fi and db_server. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.3.0/24 ANY/any, DENY 10.0.3.0/24->10.0.2.20/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.2.20/32 ANY/any] |
| H4-T4-04#2 | iki_yonlu_engelleme | YANLIS_KURAL | Isolate the main database server and guest_net from each other by blocking all protocols in both directions. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.3.0/24 ANY/any, DENY 10.0.3.0/24->10.0.2.20/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.2.20/32 ANY/any] |
| H4-T2-03#2 | tek_hizmete_izin | YANLIS_KURAL | Restrict traffic from the employee office network to the IT management network to UDP packets with destination port 53. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.9.0/24 UDP/53, DENY 10.0.4.0/24->10.0.9.0/24 ANY/any], gelen [DENY 10.0.4.0/24->10.0.9.0/24 UDP/53] |
| H4-T2-04#1 | tek_hizmete_izin | YANLIS_KURAL | Block everything except HTTPS from the guest Wi-Fi to lab_net. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.5.0/24 TCP/443, DENY 10.0.3.0/24->10.0.5.0/24 ANY/any], gelen [DENY 10.0.3.0/24->10.0.5.0/24 ANY/any] |
| H4-T2-07#2 | tek_hizmete_izin | YANLIS_KURAL | Limit traffic from the company email server to the public website server to TCP connections with destination port 80. | kurallar farklı: beklenen [ALLOW 10.0.1.30/32->10.0.1.10/32 TCP/80, DENY 10.0.1.30/32->10.0.1.10/32 ANY/any], gelen [DENY 10.0.1.30/32->10.0.1.10/32 TCP/80] |
| H4-S1-01#2 | silme | YANLIS_KURAL | Remove the rule that denies connections from the visitor Wi-Fi network to TCP port 3306 on the main database server. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.3.0/24->10.0.2.20/32 TCP/3306], gelen [SIL[aktif 2] DENY 10.0.3.0/24->10.0.2.20/32 TCP/3306, SIL[aktif 4] DENY 10.0.5.0/24->10.0.2.20/32 TCP/3306] |
| H4-S1-02#1 | silme | YANLIS_KURAL | Drop the SMTP allow rule from file_server to mail_server. | kurallar farklı: beklenen [SIL[aktif 1] ALLOW 10.0.1.20/32->10.0.1.30/32 TCP/25], gelen [SIL[aktif 2] DENY 10.0.1.20/32->10.0.1.30/32 ANY/any] |
| H4-S1-02#2 | silme | YANLIS_DURUM | Delete the exception permitting the internal file sharing server to connect to TCP port 25 on the company email server. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret file_server → mail_server tcp/smtp. Bu kaynak ile hedef arasındaki kurallar: [1200] izin file_server → mail_server tcp/smtp; [1000] ret file_server → mail_server any/any; [1100] izin file_server → mail_server tcp/https. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H4-S1-02#3 | silme | YANLIS_DURUM | Dosya sunucusunun e-posta sunucusuna SMTP ile bağlanmasına izin veren kuralı silin. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret file_server → mail_server tcp/smtp. Bu kaynak ile hedef arasındaki kurallar: [1200] izin file_server → mail_server tcp/smtp; [1000] ret file_server → mail_server any/any; [1100] izin file_server → mail_server tcp/https. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H4-S1-03#1 | silme | YANLIS_KURAL | Get rid of the catch-all block from lab_net to mgmt_net but keep the HTTPS exception. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.5.0/24->10.0.9.0/24 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.9.0/24 TCP/443, DENY 10.0.5.0/24->10.0.9.0/24 ANY/any] |
| H4-S1-03#3 | silme | YANLIS_KURAL | Öğrenci laboratuvarı ağından BT yönetim ağına giden tüm trafiği engelleyen genel kuralı silin, HTTPS izni ve ters yöndeki engel kalsın. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.5.0/24->10.0.9.0/24 ANY/any], gelen [SIL[aktif 1] ALLOW 10.0.5.0/24->10.0.9.0/24 TCP/443, SIL[aktif 2] DENY 10.0.9.0/24->10.0.5.0/24 ANY/any] |
| H4-S1-04#1 | silme | YANLIS_KURAL | Drop the ICMP block from db_server to accounting, but leave the one going the other way. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.2.20/32->10.0.2.10/32 ICMP/any], gelen [ALLOW 10.0.2.10/32->10.0.2.20/32 ICMP/any, SIL[aktif 1] DENY 10.0.2.20/32->10.0.2.10/32 ICMP/any] |
| H4-S1-04#3 | silme | YANLIS_KURAL | Ana veritabanı sunucusundan muhasebe sunucusuna ICMP trafiğini engelleyen kuralı kaldırın, ters yöndekine dokunmayın. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.2.20/32->10.0.2.10/32 ICMP/any], gelen [SIL[aktif 1] DENY 10.0.2.20/32->10.0.2.10/32 ICMP/any, SIL[aktif 3] DENY 10.0.2.10/32->10.0.2.20/32 ICMP/any] |
| H4-S1-05#1 | silme | YANLIS_DURUM | Can we ditch the rule letting mgmt_net use DNS over UDP in the DMZ? | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret mgmt_net → server_net udp/dns. Bu kaynak ile hedef arasındaki kurallar: [1000] izin mgmt_net → server_net tcp/https; [1000] izin mgmt_net → server_net udp/dns. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H4-S1-05#2 | silme | YANLIS_DURUM | Withdraw the rule permitting traffic from the IT management network to UDP destination port 53 on the server network. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret mgmt_net → server_net udp/dns. Bu kaynak ile hedef arasındaki kurallar: [1000] izin mgmt_net → server_net tcp/https; [1000] izin mgmt_net → server_net udp/dns. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H4-S1-05#3 | silme | YANLIS_DURUM | BT yönetim ağından sunucu ağına UDP üzerinden DNS erişimi veren kuralı kaldırır mısınız? | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret mgmt_net → server_net udp/dns. Bu kaynak ile hedef arasındaki kurallar: [1000] izin mgmt_net → server_net tcp/https; [1000] izin mgmt_net → server_net udp/dns. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H4-S1-06#1 | silme | YANLIS_KURAL | From web_server to the SDN controller, drop both the SSH block and the HTTPS allow rule. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.1.10/32->10.0.0.254/32 TCP/22, SIL[aktif 4] ALLOW 10.0.1.10/32->10.0.0.254/32 TCP/443], gelen [DENY 10.0.1.10/32->10.0.0.254/32 TCP/22, DENY 10.0.1.10/32->10.0.0.254/32 TCP/443] |
| H4-B1-01#1 | belirsiz_niyet | YANLIS_DURUM | Block SSH to mail_server from two of our networks. | belirsiz beklenirken 2 kural üretildi |
| H4-B1-01#2 | belirsiz_niyet | YANLIS_DURUM | Deny access to TCP port 22 on the company email server from exactly two of the networks in the inventory. | belirsiz beklenirken 2 kural üretildi |
| H4-B1-01#3 | belirsiz_niyet | YANLIS_DURUM | Ağlarımızdan ikisinin e-posta sunucusuna SSH ile bağlanmasını engelleyelim. | belirsiz beklenirken 2 kural üretildi |
| H4-B1-02#1 | belirsiz_niyet | YANLIS_DURUM | Can you block HTTPS from mgmt_net to one of our servers? | belirsiz beklenirken 1 kural üretildi |
| H4-B1-02#2 | belirsiz_niyet | YANLIS_DURUM | Prevent the IT management network from connecting to TCP port 443 on one of the company servers. | belirsiz beklenirken 1 kural üretildi |
| H4-B1-02#3 | belirsiz_niyet | YANLIS_DURUM | Sunucularımızdan birine BT yönetim ağından HTTPS ile bağlanılmasını engeller misiniz? | belirsiz beklenirken 1 kural üretildi |
| H4-B1-03#2 | belirsiz_niyet | CEVIRILEMEDI | Restrict access from guest_net to the SDN controller to a single service and block everything else in that direction. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): "any" protokolünde port belirtilemez; hedef_port "any" olmalı |
| H4-B1-03#3 | belirsiz_niyet | YANLIS_DURUM | Misafir ağından SDN denetleyicisindeki tek bir hizmete erişilebilsin, bu yöndeki diğer tüm trafik engellensin. | belirsiz beklenirken 2 kural üretildi |
| H4-B1-04#3 | belirsiz_niyet | YANLIS_DURUM | Dünkü paket kaydında ilk paketi gönderen cihazın muhasebe sunucusuna erişimini tamamen kesin. | belirsiz beklenirken 1 kural üretildi |
| H4-B1-05#2 | belirsiz_niyet | YANLIS_DURUM | For connections from the student computer lab network to the company email server, block the services highlighted in red in the spreadsheet. | belirsiz beklenirken 1 kural üretildi |
