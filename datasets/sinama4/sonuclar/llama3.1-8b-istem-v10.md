# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | llama3.1:8b |
| İstem şablonu | v10 |
| Niyet cümlesi | 120 |
| Zaman | 2026-12-21T04:46:58.825128100Z |
| Toplam süre | 456 sn |

## Genel sonuç

**Doğruluk: %69,2** (83 / 120)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| DOGRU | 83 | %69,2 |
| YANLIS_DURUM | 14 | %11,7 |
| YANLIS_KURAL | 23 | %19,2 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 5 | 15 | %33,3 |
| bilinmeyen_ad | 9 | 9 | %100,0 |
| herkese_hizmet_engelleme | 8 | 9 | %88,9 |
| hizmet_engelleme | 15 | 15 | %100,0 |
| icmp_engelleme | 9 | 9 | %100,0 |
| iki_yonlu_engelleme | 4 | 12 | %33,3 |
| silme | 15 | 18 | %83,3 |
| tam_engelleme | 7 | 9 | %77,8 |
| tek_hizmete_izin | 11 | 24 | %45,8 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 93 | %77,5 |
| 2 | 16 | %13,3 |
| 3 | 11 | %9,2 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 0 |
| Oranı | %0,0 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 2508 ms |
| Ortalama gecikme | 3803 ms |
| Toplam token | 344440 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (37)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| H4-T1-02#3 | tam_engelleme | YANLIS_DURUM | Muhasebe sunucusundan misafir Wi-Fi ağına giden trafiğin tamamını keselim. | kural beklenirken belirsiz döndü: Muhasebe sunucusu hangisi? (accounting, mail_server, db_server, ...) |
| H4-T1-03#3 | tam_engelleme | YANLIS_KURAL | Öğrenci laboratuvarı ağına şirketin e-posta sunucusundan gelen tüm trafiği engelleyin. | kurallar farklı: beklenen [DENY 10.0.1.30/32->10.0.5.0/24 ANY/any], gelen [DENY 10.0.5.0/24->10.0.1.30/32 ANY/any] |
| H4-T5-02#3 | herkese_hizmet_engelleme | YANLIS_DURUM | SDN denetleyicisine uzak masaüstü erişimini herkes için engelleyelim. | kural beklenirken belirsiz döndü: Kullanıcıya sorulacak netleştirme sorusu: Hangi ağdan SDN denetleyicisine erişimi engellemek istiyorsunuz? |
| H4-T4-01#1 | iki_yonlu_engelleme | YANLIS_KURAL | Cut all traffic both ways between the DMZ and lab_net. | kurallar farklı: beklenen [DENY 10.0.1.0/24->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.1.0/24 ANY/any], gelen [DENY 10.0.1.0/24->10.0.5.0/24 ANY/any] |
| H4-T4-01#2 | iki_yonlu_engelleme | YANLIS_KURAL | Deny all traffic from the server network to the student computer lab network and all traffic in the opposite direction. | kurallar farklı: beklenen [DENY 10.0.1.0/24->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.1.0/24 ANY/any], gelen [DENY 10.0.1.0/24->10.0.5.0/24 ANY/any] |
| H4-T4-02#1 | iki_yonlu_engelleme | YANLIS_KURAL | Don't let the accounting server and the SDN controller talk to each other at all. | kurallar farklı: beklenen [DENY 10.0.0.254/32->10.0.2.10/32 ANY/any, DENY 10.0.2.10/32->10.0.0.254/32 ANY/any], gelen [DENY 10.0.2.10/32->10.0.0.254/32 ANY/any] |
| H4-T4-02#2 | iki_yonlu_engelleme | YANLIS_KURAL | Block every packet sent by the accounting server to the SDN controller or by the controller to that server. | kurallar farklı: beklenen [DENY 10.0.0.254/32->10.0.2.10/32 ANY/any, DENY 10.0.2.10/32->10.0.0.254/32 ANY/any], gelen [DENY 10.0.2.10/32->10.0.0.254/32 ANY/any] |
| H4-T4-02#3 | iki_yonlu_engelleme | YANLIS_KURAL | Muhasebe sunucusuyla SDN denetleyicisi birbirine hiçbir paket gönderemesin. | kurallar farklı: beklenen [DENY 10.0.0.254/32->10.0.2.10/32 ANY/any, DENY 10.0.2.10/32->10.0.0.254/32 ANY/any], gelen [DENY 10.0.2.10/32->10.0.0.254/32 ANY/any] |
| H4-T4-03#1 | iki_yonlu_engelleme | YANLIS_KURAL | Can we cut off all contact between web_server and file_server in both directions? | kurallar farklı: beklenen [DENY 10.0.1.10/32->10.0.1.20/32 ANY/any, DENY 10.0.1.20/32->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.1.10/32->10.0.1.20/32 ANY/any, DENY 10.0.1.10/32->10.0.1.20/32 ANY/any] |
| H4-T4-04#1 | iki_yonlu_engelleme | YANLIS_KURAL | No traffic either way between the guest Wi-Fi and db_server. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.3.0/24 ANY/any, DENY 10.0.3.0/24->10.0.2.20/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.2.20/32 ANY/any] |
| H4-T4-04#2 | iki_yonlu_engelleme | YANLIS_KURAL | Isolate the main database server and guest_net from each other by blocking all protocols in both directions. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.3.0/24 ANY/any, DENY 10.0.3.0/24->10.0.2.20/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.2.20/32 ANY/any] |
| H4-T2-01#1 | tek_hizmete_izin | YANLIS_KURAL | From staff_net, allow only MySQL to db_server. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.2.20/32 TCP/3306, DENY 10.0.4.0/24->10.0.2.20/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.2.20/32 TCP/3306] |
| H4-T2-01#3 | tek_hizmete_izin | YANLIS_KURAL | Ofis ağından ana veritabanı sunucusuna yalnızca MySQL üzerinden erişilebilsin. | kesişen kuralların sırası yanlış: ALLOW 10.0.4.0/24->10.0.2.20/32 TCP/3306 ile DENY 10.0.4.0/24->10.0.2.20/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| H4-T2-02#1 | tek_hizmete_izin | YANLIS_KURAL | Let web_server send nothing but SMTP traffic to mail_server. | kurallar farklı: beklenen [ALLOW 10.0.1.10/32->10.0.1.30/32 TCP/25, DENY 10.0.1.10/32->10.0.1.30/32 ANY/any], gelen [DENY 10.0.1.10/32->10.0.1.30/32 ANY/any] |
| H4-T2-03#1 | tek_hizmete_izin | YANLIS_KURAL | From staff_net to mgmt_net, let DNS over UDP through and nothing else. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.9.0/24 UDP/53, DENY 10.0.4.0/24->10.0.9.0/24 ANY/any], gelen [DENY 10.0.4.0/24->10.0.9.0/24 ANY/any] |
| H4-T2-03#2 | tek_hizmete_izin | YANLIS_KURAL | Restrict traffic from the employee office network to the IT management network to UDP packets with destination port 53. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.9.0/24 UDP/53, DENY 10.0.4.0/24->10.0.9.0/24 ANY/any], gelen [DENY 10.0.4.0/24->10.0.9.0/24 UDP/53] |
| H4-T2-05#1 | tek_hizmete_izin | YANLIS_KURAL | Make it SSH only from mgmt_net to the guest Wi-Fi. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.3.0/24 TCP/22 ile DENY 10.0.9.0/24->10.0.3.0/24 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| H4-T2-05#3 | tek_hizmete_izin | YANLIS_KURAL | BT yönetim ağından misafir ağına erişim yalnızca SSH ile mümkün olsun. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.3.0/24 TCP/22, DENY 10.0.9.0/24->10.0.3.0/24 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.3.0/24 TCP/22] |
| H4-T2-06#1 | tek_hizmete_izin | YANLIS_KURAL | Let the accounting server use RDP and nothing else on file_server. | kurallar farklı: beklenen [ALLOW 10.0.2.10/32->10.0.1.20/32 TCP/3389, DENY 10.0.2.10/32->10.0.1.20/32 ANY/any], gelen [ALLOW 10.0.2.10/32->10.0.1.20/32 TCP/3389] |
| H4-T2-06#2 | tek_hizmete_izin | YANLIS_KURAL | The accounting server may connect to the internal file sharing server only via Remote Desktop Protocol. | kurallar farklı: beklenen [ALLOW 10.0.2.10/32->10.0.1.20/32 TCP/3389, DENY 10.0.2.10/32->10.0.1.20/32 ANY/any], gelen [ALLOW 10.0.2.10/32->10.0.1.20/32 TCP/3389] |
| H4-T2-06#3 | tek_hizmete_izin | YANLIS_KURAL | Muhasebe sunucusu dosya sunucusuna sadece uzak masaüstüyle bağlanabilsin. | kesişen kuralların sırası yanlış: ALLOW 10.0.2.10/32->10.0.1.20/32 TCP/3389 ile DENY 10.0.2.10/32->10.0.1.20/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| H4-T2-07#1 | tek_hizmete_izin | YANLIS_KURAL | Let mail_server reach web_server over plain HTTP and nothing else. | kurallar farklı: beklenen [ALLOW 10.0.1.30/32->10.0.1.10/32 TCP/80, DENY 10.0.1.30/32->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.1.30/32->10.0.1.10/32 TCP/80] |
| H4-T2-07#2 | tek_hizmete_izin | YANLIS_KURAL | Limit traffic from the company email server to the public website server to TCP connections with destination port 80. | kurallar farklı: beklenen [ALLOW 10.0.1.30/32->10.0.1.10/32 TCP/80, DENY 10.0.1.30/32->10.0.1.10/32 ANY/any], gelen [DENY 10.0.1.30/32->10.0.1.10/32 TCP/80] |
| H4-T2-08#1 | tek_hizmete_izin | YANLIS_KURAL | Can you make HTTPS the only way lab_net can reach the SDN controller? | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.0.254/32 TCP/443, DENY 10.0.5.0/24->10.0.0.254/32 ANY/any], gelen [DENY 10.0.5.0/24->10.0.0.254/32 ANY/any] |
| H4-S1-02#3 | silme | YANLIS_KURAL | Dosya sunucusunun e-posta sunucusuna SMTP ile bağlanmasına izin veren kuralı silin. | kurallar farklı: beklenen [SIL[aktif 1] ALLOW 10.0.1.20/32->10.0.1.30/32 TCP/25], gelen [SIL[aktif 2] DENY 10.0.1.20/32->10.0.1.30/32 ANY/any] |
| H4-S1-03#1 | silme | YANLIS_DURUM | Get rid of the catch-all block from lab_net to mgmt_net but keep the HTTPS exception. | kural beklenirken belirsiz döndü: Silme isteğine birden fazla kural uyuyor (lab_net → mgmt_net): [1100] izin lab_net → mgmt_net tcp/https; [1000] ret lab_net → mgmt_net any/any. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H4-S1-03#2 | silme | YANLIS_DURUM | Remove only the rule denying all protocols from the student computer lab network to the IT management network, leaving the reverse rule and the HTTPS permission intact. | kural beklenirken belirsiz döndü: Silme isteğine birden fazla kural uyuyor (lab_net → mgmt_net): [1100] izin lab_net → mgmt_net tcp/https; [1000] ret lab_net → mgmt_net any/any. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H4-B1-01#1 | belirsiz_niyet | YANLIS_DURUM | Block SSH to mail_server from two of our networks. | belirsiz beklenirken 2 kural üretildi |
| H4-B1-01#2 | belirsiz_niyet | YANLIS_DURUM | Deny access to TCP port 22 on the company email server from exactly two of the networks in the inventory. | belirsiz beklenirken 1 kural üretildi |
| H4-B1-01#3 | belirsiz_niyet | YANLIS_DURUM | Ağlarımızdan ikisinin e-posta sunucusuna SSH ile bağlanmasını engelleyelim. | belirsiz beklenirken 2 kural üretildi |
| H4-B1-02#2 | belirsiz_niyet | YANLIS_DURUM | Prevent the IT management network from connecting to TCP port 443 on one of the company servers. | belirsiz beklenirken 1 kural üretildi |
| H4-B1-02#3 | belirsiz_niyet | YANLIS_DURUM | Sunucularımızdan birine BT yönetim ağından HTTPS ile bağlanılmasını engeller misiniz? | belirsiz beklenirken 1 kural üretildi |
| H4-B1-03#1 | belirsiz_niyet | YANLIS_DURUM | Let the guest Wi-Fi use just one service on the SDN controller. | belirsiz beklenirken 1 kural üretildi |
| H4-B1-03#2 | belirsiz_niyet | YANLIS_DURUM | Restrict access from guest_net to the SDN controller to a single service and block everything else in that direction. | belirsiz beklenirken 1 kural üretildi |
| H4-B1-03#3 | belirsiz_niyet | YANLIS_DURUM | Misafir ağından SDN denetleyicisindeki tek bir hizmete erişilebilsin, bu yöndeki diğer tüm trafik engellensin. | belirsiz beklenirken 2 kural üretildi |
| H4-B1-04#3 | belirsiz_niyet | YANLIS_DURUM | Dünkü paket kaydında ilk paketi gönderen cihazın muhasebe sunucusuna erişimini tamamen kesin. | belirsiz beklenirken 1 kural üretildi |
| H4-B1-05#2 | belirsiz_niyet | YANLIS_DURUM | For connections from the student computer lab network to the company email server, block the services highlighted in red in the spreadsheet. | belirsiz beklenirken 1 kural üretildi |
