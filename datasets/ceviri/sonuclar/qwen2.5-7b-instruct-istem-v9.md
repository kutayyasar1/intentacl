# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | qwen2.5:7b-instruct |
| İstem şablonu | v9 |
| Niyet cümlesi | 200 |
| Zaman | 2026-12-21T00:26:27.352890100Z |
| Toplam süre | 1580 sn |

## Genel sonuç

**Doğruluk: %87,5** (175 / 200)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| DOGRU | 175 | %87,5 |
| YANLIS_DURUM | 11 | %5,5 |
| YANLIS_KURAL | 14 | %7,0 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 10 | 16 | %62,5 |
| bilinmeyen_ad | 14 | 16 | %87,5 |
| herkese_hizmet_engelleme | 16 | 16 | %100,0 |
| hizmet_engelleme | 29 | 30 | %96,7 |
| icmp_engelleme | 16 | 16 | %100,0 |
| iki_yonlu_engelleme | 11 | 12 | %91,7 |
| silme | 16 | 24 | %66,7 |
| tam_engelleme | 29 | 30 | %96,7 |
| tek_hizmete_izin | 34 | 40 | %85,0 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 154 | %77,0 |
| 2 | 38 | %19,0 |
| 3 | 8 | %4,0 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 0 |
| Oranı | %0,0 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 5254 ms |
| Ortalama gecikme | 7900 ms |
| Toplam token | 579559 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (25)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| T1-011#1 | tam_engelleme | YANLIS_KURAL | Students shouldn't get to the file server at all. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.1.20/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.1.20/32 ANY/any] |
| T2-007#2 | tek_hizmete_izin | YANLIS_KURAL | Access from the student computer lab network to web_server should be limited to SSH, with everything else blocked. | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/22, DENY 10.0.5.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/22, DENY 10.0.5.0/24->10.0.1.10/32 TCP/any] |
| T2-009#1 | tek_hizmete_izin | YANLIS_KURAL | Office users should only get remote desktop on the file server. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.4.0/24->10.0.1.20/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.4.0/24->10.0.1.20/32 TCP/3389] |
| T2-012#2 | tek_hizmete_izin | YANLIS_KURAL | Access from lab_net to db_server should be limited to SSH, with all other traffic denied. | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.2.20/32 TCP/22, DENY 10.0.5.0/24->10.0.2.20/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.2.20/32 TCP/22, DENY 10.0.5.0/24->10.0.2.20/32 TCP/any] |
| T2-013#1 | tek_hizmete_izin | YANLIS_DURUM | Guests should only use remote desktop on the file server. | kural beklenirken belirsiz döndü: Hangi cihazlar veya ağlar arasında istenen Remote Desktop erişimi kısıtlanacak? |
| T2-016#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only use SMTP on the mail server. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25, DENY 10.0.9.0/24->10.0.1.30/32 TCP/25] |
| T2-018#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only get remote desktop on the database server. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.2.20/32 TCP/3389, DENY 10.0.3.0/24->10.0.2.20/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.2.20/32 TCP/3389] |
| T3-011#1 | hizmet_engelleme | YANLIS_KURAL | Staff shouldn't be able to send mail through SMTP. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.1.30/32 TCP/25], gelen [DENY 10.0.4.0/24->any TCP/25] |
| T4-002#1 | iki_yonlu_engelleme | YANLIS_KURAL | The guest Wi-Fi and the lab shouldn't see each other at all. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.3.0/24 ANY/any], gelen [DENY 10.0.3.0/24->10.0.5.0/24 ANY/any] |
| S1-002#1 | silme | YANLIS_KURAL | Please lift the block that stops guests from reaching the website server. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.1.10/32 ANY/any] |
| S1-003#1 | silme | YANLIS_KURAL | Guests should be able to ping the mail server again. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.3.0/24->10.0.1.30/32 ICMP/any], gelen [ALLOW 10.0.3.0/24->10.0.1.30/32 ICMP/any] |
| S1-005#1 | silme | YANLIS_KURAL | The lab should be able to use plain HTTP on the website again. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.5.0/24->10.0.1.10/32 TCP/80], gelen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/80, DENY 10.0.5.0/24->10.0.1.10/32 ANY/any] |
| S1-006#1 | silme | YANLIS_KURAL | Drop the HTTP block between the office network and the website server. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.4.0/24->10.0.1.10/32 TCP/80], gelen [DENY 10.0.4.0/24->10.0.1.10/32 TCP/80] |
| S1-007#1 | silme | YANLIS_KURAL | The lab should be able to ping accounting again. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.10/32 ICMP/any], gelen [ALLOW 10.0.5.0/24->10.0.2.10/32 ICMP/any, DENY 10.0.5.0/24->10.0.2.10/32 ANY/any] |
| S1-008#1 | silme | YANLIS_DURUM | Let guests ping the website server again. | kural beklenirken belirsiz döndü: Hangi ağdan (guest_net) ve hangi sunudan (web_server) ping (ICMP) isteniyor? |
| S1-010#1 | silme | YANLIS_DURUM | Guests should be able to ping the database server again. | kural beklenirken belirsiz döndü: Hangi ağdan veri sunucusuna ping (ICMP) göndermek isteniyor? guest_net ağının db_server sunucusuna ping göndermesini istiyoruz. |
| S1-012#1 | silme | YANLIS_KURAL | Admins need HTTPS on the web server back. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.9.0/24->10.0.1.10/32 TCP/443], gelen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/443] |
| B1-001#2 | belirsiz_niyet | YANLIS_DURUM | Could you make sure that access to db_server is limited to the people who actually need it? | belirsiz beklenirken 3 kural üretildi |
| B1-004#1 | belirsiz_niyet | YANLIS_DURUM | Please restrict access to the file server. | belirsiz beklenirken 1 kural üretildi |
| B1-004#2 | belirsiz_niyet | YANLIS_DURUM | Access to the internal file sharing server should be more limited than it is now. | belirsiz beklenirken 1 kural üretildi |
| B1-005#2 | belirsiz_niyet | YANLIS_DURUM | Please make sure the accounting department server is only reachable by those who should have access. | belirsiz beklenirken 1 kural üretildi |
| B1-007#1 | belirsiz_niyet | YANLIS_DURUM | Please restrict access to the database server. | belirsiz beklenirken 1 kural üretildi |
| B1-007#2 | belirsiz_niyet | YANLIS_DURUM | We need tighter access control on db_server than what is in place today. | belirsiz beklenirken 1 kural üretildi |
| B2-004#1 | bilinmeyen_ad | YANLIS_DURUM | Block cameras from reaching the website server. | belirsiz beklenirken 2 kural üretildi |
| B2-007#2 | bilinmeyen_ad | YANLIS_DURUM | Please block all access from guest_net to printer. | belirsiz beklenirken 1 kural üretildi |
