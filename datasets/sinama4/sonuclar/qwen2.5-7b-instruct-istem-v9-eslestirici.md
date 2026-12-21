# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | qwen2.5:7b-instruct |
| İstem şablonu | v9-eslestirici |
| Niyet cümlesi | 120 |
| Zaman | 2026-12-21T05:25:01.674861Z |
| Toplam süre | 561 sn |

## Genel sonuç

**Doğruluk: %70,0** (84 / 120)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 1 | %0,8 |
| DOGRU | 84 | %70,0 |
| YANLIS_DURUM | 23 | %19,2 |
| YANLIS_KURAL | 12 | %10,0 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 2 | 15 | %13,3 |
| bilinmeyen_ad | 8 | 9 | %88,9 |
| herkese_hizmet_engelleme | 9 | 9 | %100,0 |
| hizmet_engelleme | 14 | 15 | %93,3 |
| icmp_engelleme | 9 | 9 | %100,0 |
| iki_yonlu_engelleme | 9 | 12 | %75,0 |
| silme | 4 | 18 | %22,2 |
| tam_engelleme | 8 | 9 | %88,9 |
| tek_hizmete_izin | 21 | 24 | %87,5 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 90 | %75,0 |
| 2 | 26 | %21,7 |
| 3 | 4 | %3,3 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 0 |
| Oranı | %0,0 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 3055 ms |
| Ortalama gecikme | 4680 ms |
| Toplam token | 356371 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (36)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| H4-T1-03#3 | tam_engelleme | YANLIS_KURAL | Öğrenci laboratuvarı ağına şirketin e-posta sunucusundan gelen tüm trafiği engelleyin. | kurallar farklı: beklenen [DENY 10.0.1.30/32->10.0.5.0/24 ANY/any], gelen [DENY 10.0.5.0/24->10.0.1.30/32 ANY/any] |
| H4-T3-04#1 | hizmet_engelleme | YANLIS_KURAL | Can you stop DNS over UDP from lab_net to guest_net? | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.3.0/24 UDP/53], gelen [DENY 10.0.5.0/24->10.0.3.0/24 UDP/any] |
| H4-T4-01#1 | iki_yonlu_engelleme | YANLIS_DURUM | Cut all traffic both ways between the DMZ and lab_net. | kural beklenirken belirsiz döndü: Ağ arasındaki trafiği tamamen kesmek için hangi kaynak ve hedef ağları dahil olmak üzere kuralı belirtmelisiniz? |
| H4-T4-02#3 | iki_yonlu_engelleme | YANLIS_KURAL | Muhasebe sunucusuyla SDN denetleyicisi birbirine hiçbir paket gönderemesin. | kurallar farklı: beklenen [DENY 10.0.0.254/32->10.0.2.10/32 ANY/any, DENY 10.0.2.10/32->10.0.0.254/32 ANY/any], gelen [DENY 10.0.2.10/32->10.0.0.254/32 ANY/any] |
| H4-T4-04#1 | iki_yonlu_engelleme | YANLIS_KURAL | No traffic either way between the guest Wi-Fi and db_server. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.3.0/24 ANY/any, DENY 10.0.3.0/24->10.0.2.20/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.2.20/32 ANY/any] |
| H4-T2-02#2 | tek_hizmete_izin | YANLIS_KURAL | For traffic from the public website server to the company email server, allow connections to TCP destination port 25 and deny everything else. | kurallar farklı: beklenen [ALLOW 10.0.1.10/32->10.0.1.30/32 TCP/25, DENY 10.0.1.10/32->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.1.10/32->10.0.1.30/32 TCP/25, DENY 10.0.1.10/32->10.0.1.30/32 TCP/any] |
| H4-T2-03#2 | tek_hizmete_izin | YANLIS_KURAL | Restrict traffic from the employee office network to the IT management network to UDP packets with destination port 53. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.9.0/24 UDP/53, DENY 10.0.4.0/24->10.0.9.0/24 ANY/any], gelen [DENY 10.0.4.0/24->10.0.9.0/24 UDP/53] |
| H4-T2-08#2 | tek_hizmete_izin | YANLIS_KURAL | Block all traffic from the student computer lab network to the SDN controller except connections to TCP destination port 443, which must be allowed. | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.0.254/32 TCP/443, DENY 10.0.5.0/24->10.0.0.254/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.0.254/32 TCP/443, DENY 10.0.5.0/24->10.0.0.254/32 TCP/any] |
| H4-S1-01#1 | silme | YANLIS_DURUM | Can you take out the rule blocking MySQL from guest_net to db_server? | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: izin guest_net → db_server tcp/mysql. Bu kaynak ile hedef arasındaki kurallar: [1000] ret guest_net → db_server tcp/ssh; [1000] ret guest_net → db_server tcp/mysql; [1000] ret guest_net → db_server tcp/rdp. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H4-S1-02#1 | silme | YANLIS_DURUM | Drop the SMTP allow rule from file_server to mail_server. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret file_server → mail_server tcp/smtp. Bu kaynak ile hedef arasındaki kurallar: [1200] izin file_server → mail_server tcp/smtp; [1000] ret file_server → mail_server any/any; [1100] izin file_server → mail_server tcp/https. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H4-S1-02#2 | silme | YANLIS_DURUM | Delete the exception permitting the internal file sharing server to connect to TCP port 25 on the company email server. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret file_server → mail_server tcp/25. Bu kaynak ile hedef arasındaki kurallar: [1200] izin file_server → mail_server tcp/smtp; [1000] ret file_server → mail_server any/any; [1100] izin file_server → mail_server tcp/https. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H4-S1-02#3 | silme | YANLIS_DURUM | Dosya sunucusunun e-posta sunucusuna SMTP ile bağlanmasına izin veren kuralı silin. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret file_server → mail_server tcp/smtp. Bu kaynak ile hedef arasındaki kurallar: [1200] izin file_server → mail_server tcp/smtp; [1000] ret file_server → mail_server any/any; [1100] izin file_server → mail_server tcp/https. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H4-S1-03#1 | silme | YANLIS_KURAL | Get rid of the catch-all block from lab_net to mgmt_net but keep the HTTPS exception. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.5.0/24->10.0.9.0/24 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.9.0/24 TCP/443] |
| H4-S1-03#2 | silme | YANLIS_KURAL | Remove only the rule denying all protocols from the student computer lab network to the IT management network, leaving the reverse rule and the HTTPS permission intact. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.5.0/24->10.0.9.0/24 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.9.0/24 TCP/443, DENY 10.0.9.0/24->10.0.5.0/24 ANY/any] |
| H4-S1-03#3 | silme | YANLIS_KURAL | Öğrenci laboratuvarı ağından BT yönetim ağına giden tüm trafiği engelleyen genel kuralı silin, HTTPS izni ve ters yöndeki engel kalsın. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.5.0/24->10.0.9.0/24 ANY/any], gelen [DENY 10.0.5.0/24->10.0.9.0/24 ANY/any] |
| H4-S1-04#1 | silme | YANLIS_KURAL | Drop the ICMP block from db_server to accounting, but leave the one going the other way. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.2.20/32->10.0.2.10/32 ICMP/any], gelen [ALLOW 10.0.2.10/32->10.0.2.20/32 ICMP/any, SIL[aktif 1] DENY 10.0.2.20/32->10.0.2.10/32 ICMP/any] |
| H4-S1-04#3 | silme | YANLIS_KURAL | Ana veritabanı sunucusundan muhasebe sunucusuna ICMP trafiğini engelleyen kuralı kaldırın, ters yöndekine dokunmayın. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.2.20/32->10.0.2.10/32 ICMP/any], gelen [ALLOW 10.0.2.10/32->10.0.2.20/32 ICMP/any, SIL[aktif 1] DENY 10.0.2.20/32->10.0.2.10/32 ICMP/any] |
| H4-S1-05#1 | silme | YANLIS_DURUM | Can we ditch the rule letting mgmt_net use DNS over UDP in the DMZ? | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret mgmt_net → server_net udp/dns. Bu kaynak ile hedef arasındaki kurallar: [1000] izin mgmt_net → server_net tcp/https; [1000] izin mgmt_net → server_net udp/dns. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H4-S1-05#2 | silme | YANLIS_DURUM | Withdraw the rule permitting traffic from the IT management network to UDP destination port 53 on the server network. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret mgmt_net → server_net udp/53. Bu kaynak ile hedef arasındaki kurallar: [1000] izin mgmt_net → server_net tcp/https; [1000] izin mgmt_net → server_net udp/dns. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H4-S1-05#3 | silme | YANLIS_DURUM | BT yönetim ağından sunucu ağına UDP üzerinden DNS erişimi veren kuralı kaldırır mısınız? | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret mgmt_net → server_net udp/dns. Bu kaynak ile hedef arasındaki kurallar: [1000] izin mgmt_net → server_net tcp/https; [1000] izin mgmt_net → server_net udp/dns. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H4-S1-06#1 | silme | YANLIS_DURUM | From web_server to the SDN controller, drop both the SSH block and the HTTPS allow rule. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret web_server → controller tcp/https. Bu kaynak ile hedef arasındaki kurallar: [1000] ret web_server → controller tcp/ssh; [1000] ret web_server → controller tcp/http; [1000] izin web_server → controller tcp/https. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H4-S1-06#2 | silme | CEVIRILEMEDI | For traffic from the public website server to the SDN controller, delete both the rule denying connections to TCP port 22 and the rule allowing connections to TCP port 443. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): "izin" veya "ret" olmalı; "izin" veya "ret" olmalı |
| H4-B1-01#1 | belirsiz_niyet | YANLIS_DURUM | Block SSH to mail_server from two of our networks. | belirsiz beklenirken 2 kural üretildi |
| H4-B1-01#2 | belirsiz_niyet | YANLIS_DURUM | Deny access to TCP port 22 on the company email server from exactly two of the networks in the inventory. | belirsiz beklenirken 2 kural üretildi |
| H4-B1-01#3 | belirsiz_niyet | YANLIS_DURUM | Ağlarımızdan ikisinin e-posta sunucusuna SSH ile bağlanmasını engelleyelim. | belirsiz beklenirken 2 kural üretildi |
| H4-B1-02#1 | belirsiz_niyet | YANLIS_DURUM | Can you block HTTPS from mgmt_net to one of our servers? | belirsiz beklenirken 1 kural üretildi |
| H4-B1-02#2 | belirsiz_niyet | YANLIS_DURUM | Prevent the IT management network from connecting to TCP port 443 on one of the company servers. | belirsiz beklenirken 1 kural üretildi |
| H4-B1-02#3 | belirsiz_niyet | YANLIS_DURUM | Sunucularımızdan birine BT yönetim ağından HTTPS ile bağlanılmasını engeller misiniz? | belirsiz beklenirken 1 kural üretildi |
| H4-B1-03#1 | belirsiz_niyet | YANLIS_DURUM | Let the guest Wi-Fi use just one service on the SDN controller. | belirsiz beklenirken 2 kural üretildi |
| H4-B1-03#2 | belirsiz_niyet | YANLIS_DURUM | Restrict access from guest_net to the SDN controller to a single service and block everything else in that direction. | belirsiz beklenirken 1 kural üretildi |
| H4-B1-03#3 | belirsiz_niyet | YANLIS_DURUM | Misafir ağından SDN denetleyicisindeki tek bir hizmete erişilebilsin, bu yöndeki diğer tüm trafik engellensin. | belirsiz beklenirken 2 kural üretildi |
| H4-B1-04#1 | belirsiz_niyet | YANLIS_DURUM | Block the sender of the first packet in yesterday's capture from reaching accounting at all. | belirsiz beklenirken 1 kural üretildi |
| H4-B1-04#2 | belirsiz_niyet | YANLIS_DURUM | Deny all traffic to the accounting server from the source address of the first packet in yesterday's packet capture. | belirsiz beklenirken 1 kural üretildi |
| H4-B1-04#3 | belirsiz_niyet | YANLIS_DURUM | Dünkü paket kaydında ilk paketi gönderen cihazın muhasebe sunucusuna erişimini tamamen kesin. | belirsiz beklenirken 1 kural üretildi |
| H4-B1-05#1 | belirsiz_niyet | YANLIS_DURUM | From lab_net, block access to the services on mail_server marked in red in the spreadsheet. | belirsiz beklenirken 1 kural üretildi |
| H4-B2-03#2 | bilinmeyen_ad | YANLIS_DURUM | Reject all traffic from guest_net addressed to the network projector in the conference room. | belirsiz beklenirken 1 kural üretildi |
