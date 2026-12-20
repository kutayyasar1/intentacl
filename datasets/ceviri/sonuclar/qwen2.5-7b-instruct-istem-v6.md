# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | qwen2.5:7b-instruct |
| İstem şablonu | v6 |
| Niyet cümlesi | 200 |
| Zaman | 2026-12-20T18:49:29.972216Z |
| Toplam süre | 960 sn |

## Genel sonuç

**Doğruluk: %84,0** (168 / 200)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| DOGRU | 168 | %84,0 |
| YANLIS_DURUM | 8 | %4,0 |
| YANLIS_KURAL | 24 | %12,0 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 13 | 16 | %81,3 |
| bilinmeyen_ad | 14 | 16 | %87,5 |
| herkese_hizmet_engelleme | 16 | 16 | %100,0 |
| hizmet_engelleme | 29 | 30 | %96,7 |
| icmp_engelleme | 16 | 16 | %100,0 |
| iki_yonlu_engelleme | 12 | 12 | %100,0 |
| silme | 16 | 24 | %66,7 |
| tam_engelleme | 30 | 30 | %100,0 |
| tek_hizmete_izin | 22 | 40 | %55,0 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 168 | %84,0 |
| 2 | 28 | %14,0 |
| 3 | 4 | %2,0 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 0 |
| Oranı | %0,0 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 3541 ms |
| Ortalama gecikme | 4801 ms |
| Toplam token | 466835 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (32)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| T2-002#1 | tek_hizmete_izin | YANLIS_KURAL | Let guests reach the website over HTTPS only. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/443, DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/443] |
| T2-003#1 | tek_hizmete_izin | YANLIS_DURUM | Admins should only get to the database over SSH. | kural beklenirken belirsiz döndü: Hangi kaynak ve hedef adlarını kullanacağınızı belirtir misiniz? |
| T2-004#1 | tek_hizmete_izin | YANLIS_KURAL | Staff should only reach accounting through SSH. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.2.10/32 TCP/22, DENY 10.0.4.0/24->10.0.2.10/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.2.10/32 TCP/22] |
| T2-005#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only use SSH on the mail server. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/22, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/22] |
| T2-006#1 | tek_hizmete_izin | YANLIS_KURAL | Lab machines should only reach the website over HTTPS. | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/443, DENY 10.0.5.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/443] |
| T2-007#1 | tek_hizmete_izin | YANLIS_KURAL | Only SSH from the lab to the web server, please. | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/22, DENY 10.0.5.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/22] |
| T2-008#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only reach the mail server over HTTPS. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/443, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/443] |
| T2-009#1 | tek_hizmete_izin | YANLIS_KURAL | Office users should only get remote desktop on the file server. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.4.0/24->10.0.1.20/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.4.0/24->10.0.1.20/32 TCP/3389] |
| T2-010#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only reach accounting over HTTPS. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.2.10/32 TCP/443, DENY 10.0.3.0/24->10.0.2.10/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.2.10/32 TCP/443] |
| T2-011#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only reach the website server over HTTPS. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/443, DENY 10.0.9.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/443] |
| T2-012#1 | tek_hizmete_izin | YANLIS_KURAL | The lab should only get to the database through SSH. | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.2.20/32 TCP/22, DENY 10.0.5.0/24->10.0.2.20/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.2.20/32 TCP/22] |
| T2-013#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only use remote desktop on the file server. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.3.0/24->10.0.1.20/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.1.20/32 TCP/3389] |
| T2-014#1 | tek_hizmete_izin | YANLIS_KURAL | Admins should only reach accounting with remote desktop. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.9.0/24->10.0.2.10/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.9.0/24->10.0.2.10/32 TCP/any] |
| T2-016#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only use SMTP on the mail server. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25, DENY 10.0.9.0/24->10.0.1.30/32 TCP/25] |
| T2-016#2 | tek_hizmete_izin | YANLIS_KURAL | The IT management network should be able to reach the company e-mail server only through SMTP, with everything else denied. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25, DENY 10.0.9.0/24->10.0.1.30/32 TCP/any] |
| T2-017#1 | tek_hizmete_izin | YANLIS_KURAL | Lab machines should only reach the mail server over HTTPS. | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.1.30/32 TCP/443, DENY 10.0.5.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.1.30/32 TCP/443] |
| T2-018#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only get remote desktop on the database server. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.2.20/32 TCP/3389, DENY 10.0.3.0/24->10.0.2.20/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.2.20/32 TCP/3389] |
| T2-019#1 | tek_hizmete_izin | YANLIS_KURAL | Admins should only SSH into the web server. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/22, DENY 10.0.9.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/22] |
| T3-011#1 | hizmet_engelleme | YANLIS_KURAL | Staff shouldn't be able to send mail through SMTP. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.1.30/32 TCP/25], gelen [DENY 10.0.4.0/24->any TCP/25] |
| S1-002#1 | silme | YANLIS_DURUM | Please lift the block that stops guests from reaching the website server. | kural beklenirken belirsiz döndü: Hangi kuralı kaldırmak istediğinizi belirtir misiniz? |
| S1-003#1 | silme | YANLIS_KURAL | Guests should be able to ping the mail server again. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.3.0/24->10.0.1.30/32 ICMP/any], gelen [ALLOW 10.0.3.0/24->10.0.1.30/32 ICMP/any] |
| S1-005#1 | silme | YANLIS_KURAL | The lab should be able to use plain HTTP on the website again. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.5.0/24->10.0.1.10/32 TCP/80], gelen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/80, SIL[aktif 3] DENY 10.0.5.0/24->10.0.1.10/32 TCP/80] |
| S1-006#1 | silme | YANLIS_KURAL | Drop the HTTP block between the office network and the website server. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.4.0/24->10.0.1.10/32 TCP/80], gelen [DENY 10.0.4.0/24->10.0.1.10/32 TCP/80] |
| S1-007#1 | silme | YANLIS_KURAL | The lab should be able to ping accounting again. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.10/32 ICMP/any], gelen [ALLOW 10.0.5.0/24->10.0.2.10/32 ICMP/any, SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.10/32 ICMP/any] |
| S1-008#1 | silme | YANLIS_KURAL | Let guests ping the website server again. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.3.0/24->10.0.1.10/32 ICMP/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 ICMP/any] |
| S1-010#1 | silme | YANLIS_KURAL | Guests should be able to ping the database server again. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.3.0/24->10.0.2.20/32 ICMP/any], gelen [ALLOW 10.0.3.0/24->10.0.2.20/32 ICMP/any] |
| S1-012#1 | silme | YANLIS_DURUM | Admins need HTTPS on the web server back. | kural beklenirken belirsiz döndü: Hangi kaynak ve hedef ağlar arasında, hangi hizmetle HTTPS erişimi açılması gerektiğini belirtir? |
| B1-004#1 | belirsiz_niyet | YANLIS_DURUM | Please restrict access to the file server. | belirsiz beklenirken 1 kural üretildi |
| B1-005#2 | belirsiz_niyet | YANLIS_DURUM | Please make sure the accounting department server is only reachable by those who should have access. | belirsiz beklenirken 1 kural üretildi |
| B1-007#1 | belirsiz_niyet | YANLIS_DURUM | Please restrict access to the database server. | belirsiz beklenirken 1 kural üretildi |
| B2-007#1 | bilinmeyen_ad | YANLIS_DURUM | Guests shouldn't be able to reach printer. | belirsiz beklenirken 1 kural üretildi |
| B2-007#2 | bilinmeyen_ad | YANLIS_DURUM | Please block all access from guest_net to printer. | belirsiz beklenirken 1 kural üretildi |
