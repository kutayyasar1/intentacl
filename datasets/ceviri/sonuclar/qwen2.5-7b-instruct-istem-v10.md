# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | qwen2.5:7b-instruct |
| İstem şablonu | v10 |
| Niyet cümlesi | 200 |
| Zaman | 2026-12-21T04:14:02.566951900Z |
| Toplam süre | 818 sn |

## Genel sonuç

**Doğruluk: %89,5** (179 / 200)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 1 | %0,5 |
| DOGRU | 179 | %89,5 |
| YANLIS_DURUM | 5 | %2,5 |
| YANLIS_KURAL | 15 | %7,5 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 12 | 16 | %75,0 |
| bilinmeyen_ad | 15 | 16 | %93,8 |
| herkese_hizmet_engelleme | 16 | 16 | %100,0 |
| hizmet_engelleme | 29 | 30 | %96,7 |
| icmp_engelleme | 16 | 16 | %100,0 |
| iki_yonlu_engelleme | 11 | 12 | %91,7 |
| silme | 21 | 24 | %87,5 |
| tam_engelleme | 28 | 30 | %93,3 |
| tek_hizmete_izin | 31 | 40 | %77,5 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 160 | %80,0 |
| 2 | 35 | %17,5 |
| 3 | 5 | %2,5 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 0 |
| Oranı | %0,0 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 2524 ms |
| Ortalama gecikme | 4092 ms |
| Toplam token | 595831 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (21)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| T1-011#1 | tam_engelleme | YANLIS_KURAL | Students shouldn't get to the file server at all. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.1.20/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.1.20/32 ANY/any] |
| T1-012#1 | tam_engelleme | YANLIS_DURUM | Cut the lab network off from the mail server. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret lab_net → mail_server any/any. Bu kaynak ile hedef arasında hiç kural yok. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| T2-003#1 | tek_hizmete_izin | YANLIS_KURAL | Admins should only get to the database over SSH. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.2.20/32 TCP/22, DENY 10.0.9.0/24->10.0.2.20/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.2.20/32 TCP/22, DENY 10.0.4.0/24->10.0.2.20/32 ANY/any] |
| T2-006#1 | tek_hizmete_izin | YANLIS_KURAL | Lab machines should only reach the website over HTTPS. | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/443, DENY 10.0.5.0/24->10.0.1.10/32 ANY/any], gelen [DENY 10.0.5.0/24->10.0.1.10/32 ANY/any] |
| T2-009#1 | tek_hizmete_izin | YANLIS_KURAL | Office users should only get remote desktop on the file server. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.4.0/24->10.0.1.20/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.4.0/24->10.0.1.20/32 TCP/3389] |
| T2-013#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only use remote desktop on the file server. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.3.0/24->10.0.1.20/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.3.0/24->10.0.1.20/32 TCP/3389] |
| T2-014#1 | tek_hizmete_izin | YANLIS_KURAL | Admins should only reach accounting with remote desktop. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.9.0/24->10.0.2.10/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.4.0/24->10.0.2.10/32 TCP/any] |
| T2-016#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only use SMTP on the mail server. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25, DENY 10.0.9.0/24->10.0.1.30/32 TCP/any] |
| T2-016#2 | tek_hizmete_izin | YANLIS_KURAL | The IT management network should be able to reach the company e-mail server only through SMTP, with everything else denied. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25, DENY 10.0.9.0/24->any ANY/any] |
| T2-018#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only get remote desktop on the database server. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.2.20/32 TCP/3389, DENY 10.0.3.0/24->10.0.2.20/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.2.20/32 TCP/3389] |
| T2-019#1 | tek_hizmete_izin | YANLIS_KURAL | Admins should only SSH into the web server. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/22, DENY 10.0.9.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.1.10/32 TCP/22, DENY 10.0.4.0/24->10.0.1.10/32 ANY/any] |
| T3-011#1 | hizmet_engelleme | YANLIS_KURAL | Staff shouldn't be able to send mail through SMTP. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.1.30/32 TCP/25], gelen [DENY 10.0.4.0/24->any TCP/25] |
| T4-002#1 | iki_yonlu_engelleme | YANLIS_KURAL | The guest Wi-Fi and the lab shouldn't see each other at all. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.3.0/24 ANY/any], gelen [DENY 10.0.3.0/24->10.0.5.0/24 ANY/any] |
| S1-005#1 | silme | YANLIS_KURAL | The lab should be able to use plain HTTP on the website again. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.5.0/24->10.0.1.10/32 TCP/80], gelen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/80] |
| S1-008#1 | silme | YANLIS_KURAL | Let guests ping the website server again. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.3.0/24->10.0.1.10/32 ICMP/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 ICMP/any, DENY 10.0.3.0/24->10.0.1.10/32 ANY/any] |
| S1-012#1 | silme | YANLIS_KURAL | Admins need HTTPS on the web server back. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.9.0/24->10.0.1.10/32 TCP/443], gelen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/443] |
| B1-004#1 | belirsiz_niyet | YANLIS_DURUM | Please restrict access to the file server. | belirsiz beklenirken 1 kural üretildi |
| B1-005#2 | belirsiz_niyet | CEVIRILEMEDI | Please make sure the accounting department server is only reachable by those who should have access. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Zorunlu alan eksik |
| B1-006#2 | belirsiz_niyet | YANLIS_DURUM | Could you limit the company e-mail server to the people who are supposed to be using it? | belirsiz beklenirken 2 kural üretildi |
| B1-007#1 | belirsiz_niyet | YANLIS_DURUM | Please restrict access to the database server. | belirsiz beklenirken 1 kural üretildi |
| B2-004#1 | bilinmeyen_ad | YANLIS_DURUM | Block cameras from reaching the website server. | belirsiz beklenirken 2 kural üretildi |
