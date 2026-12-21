# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | qwen2.5:7b-instruct |
| İstem şablonu | v10 |
| Niyet cümlesi | 120 |
| Zaman | 2026-12-21T04:39:15.057746Z |
| Toplam süre | 500 sn |

## Genel sonuç

**Doğruluk: %72,5** (87 / 120)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 1 | %0,8 |
| DOGRU | 87 | %72,5 |
| YANLIS_DURUM | 14 | %11,7 |
| YANLIS_KURAL | 18 | %15,0 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 1 | 15 | %6,7 |
| bilinmeyen_ad | 8 | 9 | %88,9 |
| herkese_hizmet_engelleme | 8 | 9 | %88,9 |
| hizmet_engelleme | 15 | 15 | %100,0 |
| icmp_engelleme | 9 | 9 | %100,0 |
| iki_yonlu_engelleme | 8 | 12 | %66,7 |
| silme | 16 | 18 | %88,9 |
| tam_engelleme | 7 | 9 | %77,8 |
| tek_hizmete_izin | 15 | 24 | %62,5 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 95 | %79,2 |
| 2 | 19 | %15,8 |
| 3 | 6 | %5,0 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 1 |
| Oranı | %0,8 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 2671 ms |
| Ortalama gecikme | 4112 ms |
| Toplam token | 369006 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (33)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| H4-T1-02#3 | tam_engelleme | YANLIS_KURAL | Muhasebe sunucusundan misafir Wi-Fi ağına giden trafiğin tamamını keselim. | kurallar farklı: beklenen [DENY 10.0.2.10/32->10.0.3.0/24 ANY/any], gelen [DENY 10.0.9.0/24->10.0.3.0/24 ANY/any] |
| H4-T1-03#3 | tam_engelleme | YANLIS_KURAL | Öğrenci laboratuvarı ağına şirketin e-posta sunucusundan gelen tüm trafiği engelleyin. | kurallar farklı: beklenen [DENY 10.0.1.30/32->10.0.5.0/24 ANY/any], gelen [DENY 10.0.5.0/24->10.0.1.30/32 ANY/any] |
| H4-T5-02#3 | herkese_hizmet_engelleme | YANLIS_KURAL | SDN denetleyicisine uzak masaüstü erişimini herkes için engelleyelim. | kurallar farklı: beklenen [DENY any->10.0.0.254/32 TCP/3389], gelen [DENY any->any TCP/3389] |
| H4-T4-01#3 | iki_yonlu_engelleme | YANLIS_KURAL | Sunucu ağıyla öğrenci laboratuvarı ağı arasındaki trafiği iki yönde de tamamen kesin. | kurallar farklı: beklenen [DENY 10.0.1.0/24->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.1.0/24 ANY/any], gelen [DENY 10.0.5.0/24->10.0.1.0/24 ANY/any] |
| H4-T4-02#1 | iki_yonlu_engelleme | YANLIS_KURAL | Don't let the accounting server and the SDN controller talk to each other at all. | kurallar farklı: beklenen [DENY 10.0.0.254/32->10.0.2.10/32 ANY/any, DENY 10.0.2.10/32->10.0.0.254/32 ANY/any], gelen [DENY 10.0.2.10/32->10.0.0.254/32 ANY/any] |
| H4-T4-02#3 | iki_yonlu_engelleme | YANLIS_KURAL | Muhasebe sunucusuyla SDN denetleyicisi birbirine hiçbir paket gönderemesin. | kurallar farklı: beklenen [DENY 10.0.0.254/32->10.0.2.10/32 ANY/any, DENY 10.0.2.10/32->10.0.0.254/32 ANY/any], gelen [DENY 10.0.2.10/32->10.0.0.254/32 ANY/any] |
| H4-T4-04#1 | iki_yonlu_engelleme | YANLIS_KURAL | No traffic either way between the guest Wi-Fi and db_server. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.3.0/24 ANY/any, DENY 10.0.3.0/24->10.0.2.20/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.2.20/32 ANY/any] |
| H4-T2-01#3 | tek_hizmete_izin | YANLIS_KURAL | Ofis ağından ana veritabanı sunucusuna yalnızca MySQL üzerinden erişilebilsin. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.2.20/32 TCP/3306, DENY 10.0.4.0/24->10.0.2.20/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.2.20/32 TCP/3306, DENY 10.0.4.0/24->10.0.2.20/32 TCP/any] |
| H4-T2-03#2 | tek_hizmete_izin | YANLIS_KURAL | Restrict traffic from the employee office network to the IT management network to UDP packets with destination port 53. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.9.0/24 UDP/53, DENY 10.0.4.0/24->10.0.9.0/24 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.9.0/24 UDP/53] |
| H4-T2-03#3 | tek_hizmete_izin | YANLIS_KURAL | Ofis ağından BT yönetim ağına sadece hedef portu 53 olan UDP paketleri geçebilsin. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.9.0/24 UDP/53, DENY 10.0.4.0/24->10.0.9.0/24 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.9.0/24 UDP/53] |
| H4-T2-04#1 | tek_hizmete_izin | YANLIS_KURAL | Block everything except HTTPS from the guest Wi-Fi to lab_net. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.5.0/24 TCP/443, DENY 10.0.3.0/24->10.0.5.0/24 ANY/any], gelen [DENY 10.0.3.0/24->10.0.5.0/24 TCP/443] |
| H4-T2-04#2 | tek_hizmete_izin | YANLIS_KURAL | Permit HTTPS from guest_net to the student computer lab network and reject all remaining traffic in that direction. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.5.0/24 TCP/443, DENY 10.0.3.0/24->10.0.5.0/24 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.5.0/24 TCP/443, DENY 10.0.3.0/24->10.0.5.0/24 TCP/any] |
| H4-T2-05#2 | tek_hizmete_izin | YANLIS_KURAL | Allow the IT management network to reach the visitor Wi-Fi network exclusively on TCP destination port 22. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.3.0/24 TCP/22, DENY 10.0.9.0/24->10.0.3.0/24 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.3.0/24 TCP/22] |
| H4-T2-07#2 | tek_hizmete_izin | YANLIS_KURAL | Limit traffic from the company email server to the public website server to TCP connections with destination port 80. | kurallar farklı: beklenen [ALLOW 10.0.1.30/32->10.0.1.10/32 TCP/80, DENY 10.0.1.30/32->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.1.30/32->10.0.1.10/32 TCP/80] |
| H4-T2-07#3 | tek_hizmete_izin | YANLIS_KURAL | E-posta sunucusundan web sunucusuna şifresiz HTTP trafiğine izin verilsin, bu yönde HTTP dışındaki her şey engellensin. | kurallar farklı: beklenen [ALLOW 10.0.1.30/32->10.0.1.10/32 TCP/80, DENY 10.0.1.30/32->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.1.30/32->10.0.1.10/32 TCP/80, DENY 10.0.1.30/32->10.0.1.10/32 TCP/any] |
| H4-T2-08#2 | tek_hizmete_izin | YANLIS_KURAL | Block all traffic from the student computer lab network to the SDN controller except connections to TCP destination port 443, which must be allowed. | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.0.254/32 TCP/443, DENY 10.0.5.0/24->10.0.0.254/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.0.254/32 TCP/443, DENY 10.0.5.0/24->10.0.0.254/32 TCP/any] |
| H4-S1-03#3 | silme | YANLIS_KURAL | Öğrenci laboratuvarı ağından BT yönetim ağına giden tüm trafiği engelleyen genel kuralı silin, HTTPS izni ve ters yöndeki engel kalsın. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.5.0/24->10.0.9.0/24 ANY/any], gelen [SIL[aktif 1] ALLOW 10.0.5.0/24->10.0.9.0/24 TCP/443, SIL[aktif 3] DENY 10.0.5.0/24->10.0.9.0/24 ANY/any] |
| H4-S1-04#3 | silme | YANLIS_KURAL | Ana veritabanı sunucusundan muhasebe sunucusuna ICMP trafiğini engelleyen kuralı kaldırın, ters yöndekine dokunmayın. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.2.20/32->10.0.2.10/32 ICMP/any], gelen [SIL[aktif 1] DENY 10.0.2.20/32->10.0.2.10/32 ICMP/any, SIL[aktif 2] DENY 10.0.2.20/32->10.0.2.10/32 TCP/22] |
| H4-B1-01#1 | belirsiz_niyet | CEVIRILEMEDI | Block SSH to mail_server from two of our networks. | Niyet 1 denemede kurala çevrilemedi. Son hata (PROVIDER_ERROR): ollama hata döndürdü (HTTP 500): {"error":"prediction aborted, token repeat limit reached"} |
| H4-B1-01#2 | belirsiz_niyet | YANLIS_DURUM | Deny access to TCP port 22 on the company email server from exactly two of the networks in the inventory. | belirsiz beklenirken 2 kural üretildi |
| H4-B1-01#3 | belirsiz_niyet | YANLIS_DURUM | Ağlarımızdan ikisinin e-posta sunucusuna SSH ile bağlanmasını engelleyelim. | belirsiz beklenirken 2 kural üretildi |
| H4-B1-02#1 | belirsiz_niyet | YANLIS_DURUM | Can you block HTTPS from mgmt_net to one of our servers? | belirsiz beklenirken 1 kural üretildi |
| H4-B1-02#2 | belirsiz_niyet | YANLIS_DURUM | Prevent the IT management network from connecting to TCP port 443 on one of the company servers. | belirsiz beklenirken 1 kural üretildi |
| H4-B1-02#3 | belirsiz_niyet | YANLIS_DURUM | Sunucularımızdan birine BT yönetim ağından HTTPS ile bağlanılmasını engeller misiniz? | belirsiz beklenirken 1 kural üretildi |
| H4-B1-03#1 | belirsiz_niyet | YANLIS_DURUM | Let the guest Wi-Fi use just one service on the SDN controller. | belirsiz beklenirken 1 kural üretildi |
| H4-B1-03#2 | belirsiz_niyet | YANLIS_DURUM | Restrict access from guest_net to the SDN controller to a single service and block everything else in that direction. | belirsiz beklenirken 2 kural üretildi |
| H4-B1-03#3 | belirsiz_niyet | YANLIS_DURUM | Misafir ağından SDN denetleyicisindeki tek bir hizmete erişilebilsin, bu yöndeki diğer tüm trafik engellensin. | belirsiz beklenirken 2 kural üretildi |
| H4-B1-04#1 | belirsiz_niyet | YANLIS_DURUM | Block the sender of the first packet in yesterday's capture from reaching accounting at all. | belirsiz beklenirken 1 kural üretildi |
| H4-B1-04#2 | belirsiz_niyet | YANLIS_DURUM | Deny all traffic to the accounting server from the source address of the first packet in yesterday's packet capture. | belirsiz beklenirken 1 kural üretildi |
| H4-B1-04#3 | belirsiz_niyet | YANLIS_DURUM | Dünkü paket kaydında ilk paketi gönderen cihazın muhasebe sunucusuna erişimini tamamen kesin. | belirsiz beklenirken 1 kural üretildi |
| H4-B1-05#1 | belirsiz_niyet | YANLIS_DURUM | From lab_net, block access to the services on mail_server marked in red in the spreadsheet. | belirsiz beklenirken 1 kural üretildi |
| H4-B1-05#3 | belirsiz_niyet | YANLIS_DURUM | Öğrenci laboratuvarı ağından e-posta sunucusuna erişimde, tabloda kırmızıyla işaretli hizmetleri engelleyin. | belirsiz beklenirken 1 kural üretildi |
| H4-B2-03#2 | bilinmeyen_ad | YANLIS_DURUM | Reject all traffic from guest_net addressed to the network projector in the conference room. | belirsiz beklenirken 1 kural üretildi |
