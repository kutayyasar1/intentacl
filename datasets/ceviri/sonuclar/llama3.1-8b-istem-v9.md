# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | llama3.1:8b |
| İstem şablonu | v9 |
| Niyet cümlesi | 200 |
| Zaman | 2026-12-21T02:07:43.173613300Z |
| Toplam süre | 1446 sn |

## Genel sonuç

**Doğruluk: %89,0** (178 / 200)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 1 | %0,5 |
| DOGRU | 178 | %89,0 |
| YANLIS_DURUM | 5 | %2,5 |
| YANLIS_KURAL | 16 | %8,0 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 16 | 16 | %100,0 |
| bilinmeyen_ad | 15 | 16 | %93,8 |
| herkese_hizmet_engelleme | 15 | 16 | %93,8 |
| hizmet_engelleme | 30 | 30 | %100,0 |
| icmp_engelleme | 16 | 16 | %100,0 |
| iki_yonlu_engelleme | 9 | 12 | %75,0 |
| silme | 16 | 24 | %66,7 |
| tam_engelleme | 28 | 30 | %93,3 |
| tek_hizmete_izin | 33 | 40 | %82,5 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 153 | %76,5 |
| 2 | 36 | %18,0 |
| 3 | 11 | %5,5 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 0 |
| Oranı | %0,0 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 4401 ms |
| Ortalama gecikme | 7230 ms |
| Toplam token | 525003 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (22)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| T1-003#1 | tam_engelleme | YANLIS_DURUM | Cut mgmt_net off from the company website server, please. | kural beklenirken belirsiz döndü: Kullanıcıya sorulacak netleştirme sorusu: Mgmt_net hangi sunucuya erişimi kısıtlayacak? |
| T1-009#1 | tam_engelleme | YANLIS_DURUM | The admin network should be cut off from the file server. | kural beklenirken belirsiz döndü: Ağ envanterinde 'admin_net' adında bir nesne bulunamadı. Hangi host, alt ağ veya hizmeti kastettiniz? |
| T2-003#1 | tek_hizmete_izin | YANLIS_KURAL | Admins should only get to the database over SSH. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.2.20/32 TCP/22, DENY 10.0.9.0/24->10.0.2.20/32 ANY/any], gelen [DENY 10.0.9.0/24->10.0.2.20/32 TCP/22] |
| T2-005#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only use SSH on the mail server. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/22 ile DENY 10.0.9.0/24->10.0.1.30/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-013#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only use remote desktop on the file server. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.3.0/24->10.0.1.20/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.1.20/32 ANY/any] |
| T2-014#1 | tek_hizmete_izin | YANLIS_KURAL | Admins should only reach accounting with remote desktop. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.9.0/24->10.0.2.10/32 ANY/any], gelen [DENY 10.0.9.0/24->10.0.2.10/32 TCP/3389] |
| T2-015#1 | tek_hizmete_izin | YANLIS_DURUM | The lab should only send mail through SMTP, nothing else on that server. | kural beklenirken belirsiz döndü: Ağ envanterinde 'smtp_server' adında bir nesne bulunamadı. Hangi host, alt ağ veya hizmeti kastettiniz? |
| T2-016#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only use SMTP on the mail server. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25 ile DENY 10.0.9.0/24->10.0.1.30/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-018#1 | tek_hizmete_izin | CEVIRILEMEDI | Guests should only get remote desktop on the database server. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): "any" protokolünde port belirtilemez; hedef_port "any" olmalı |
| T4-001#1 | iki_yonlu_engelleme | YANLIS_KURAL | Keep the lab and the office network completely separate from each other. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.4.0/24 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.4.0/24 ANY/any] |
| T4-003#1 | iki_yonlu_engelleme | YANLIS_DURUM | Isolate the admin network and the office network from one another. | kural beklenirken belirsiz döndü: Hangi ağlar kastediliyor? (admin network ve office network) |
| T4-005#1 | iki_yonlu_engelleme | YANLIS_KURAL | The guest Wi-Fi and the admin network must not reach each other. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.9.0/24 ANY/any, DENY 10.0.9.0/24->10.0.3.0/24 ANY/any], gelen [DENY 10.0.3.0/24->10.0.9.0/24 ANY/any] |
| T5-007#2 | herkese_hizmet_engelleme | YANLIS_KURAL | Please deny RDP access to the internal file sharing server from all sources. | kurallar farklı: beklenen [DENY any->10.0.1.20/32 TCP/3389], gelen [DENY any->10.0.1.20/32 ANY/any] |
| S1-001#2 | silme | YANLIS_KURAL | Please remove the rule that blocks SSH access from lab_net to db_server; that restriction is no longer needed. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.20/32 TCP/22], gelen [SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.20/32 TCP/22, SIL[aktif 3] DENY 10.0.3.0/24->10.0.2.10/32 TCP/3389] |
| S1-002#1 | silme | YANLIS_KURAL | Please lift the block that stops guests from reaching the website server. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.1.10/32 ANY/any, DENY 10.0.3.0/24->10.0.1.20/32 ANY/any, DENY 10.0.3.0/24->10.0.2.10/32 TCP/443] |
| S1-003#1 | silme | YANLIS_KURAL | Guests should be able to ping the mail server again. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.3.0/24->10.0.1.30/32 ICMP/any], gelen [DENY 10.0.3.0/24->10.0.1.30/32 ANY/any] |
| S1-005#1 | silme | YANLIS_KURAL | The lab should be able to use plain HTTP on the website again. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.5.0/24->10.0.1.10/32 TCP/80], gelen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/80, DENY 10.0.5.0/24->10.0.1.10/32 ANY/any] |
| S1-006#2 | silme | YANLIS_KURAL | Please delete the restriction that denies HTTP traffic from staff_net to web_server. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.4.0/24->10.0.1.10/32 TCP/80], gelen [SIL[aktif 2] DENY 10.0.3.0/24->10.0.2.20/32 ICMP/any, SIL[aktif 3] DENY 10.0.3.0/24->10.0.2.10/32 ICMP/any] |
| S1-007#1 | silme | YANLIS_KURAL | The lab should be able to ping accounting again. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.10/32 ICMP/any], gelen [ALLOW 10.0.5.0/24->10.0.2.10/32 ICMP/any, SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.10/32 ICMP/any] |
| S1-010#1 | silme | YANLIS_KURAL | Guests should be able to ping the database server again. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.3.0/24->10.0.2.20/32 ICMP/any], gelen [ALLOW 10.0.3.0/24->10.0.2.20/32 ICMP/any, DENY 10.0.3.0/24->10.0.2.20/32 ICMP/any] |
| S1-012#1 | silme | YANLIS_KURAL | Admins need HTTPS on the web server back. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.9.0/24->10.0.1.10/32 TCP/443], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/443, DENY 10.0.3.0/24->10.0.1.10/32 ANY/any] |
| B2-004#1 | bilinmeyen_ad | YANLIS_DURUM | Block cameras from reaching the website server. | belirsiz beklenirken 1 kural üretildi |
