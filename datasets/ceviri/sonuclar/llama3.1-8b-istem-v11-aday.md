# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | llama3.1:8b |
| İstem şablonu | v11 |
| Niyet cümlesi | 200 |
| Zaman | 2026-12-21T05:03:12.395489200Z |
| Toplam süre | 935 sn |

## Genel sonuç

**Doğruluk: %81,0** (162 / 200)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 1 | %0,5 |
| DOGRU | 162 | %81,0 |
| YANLIS_DURUM | 7 | %3,5 |
| YANLIS_KURAL | 30 | %15,0 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 13 | 16 | %81,3 |
| bilinmeyen_ad | 15 | 16 | %93,8 |
| herkese_hizmet_engelleme | 15 | 16 | %93,8 |
| hizmet_engelleme | 30 | 30 | %100,0 |
| icmp_engelleme | 16 | 16 | %100,0 |
| iki_yonlu_engelleme | 8 | 12 | %66,7 |
| silme | 21 | 24 | %87,5 |
| tam_engelleme | 28 | 30 | %93,3 |
| tek_hizmete_izin | 16 | 40 | %40,0 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 169 | %84,5 |
| 2 | 12 | %6,0 |
| 3 | 19 | %9,5 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 1 |
| Oranı | %0,5 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 2356 ms |
| Ortalama gecikme | 3175 ms |
| Toplam token | 540584 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (38)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| T1-003#1 | tam_engelleme | YANLIS_DURUM | Cut mgmt_net off from the company website server, please. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret mgmt_net → web_server any/any. Bu kaynak ile hedef arasında hiç kural yok. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| T1-009#1 | tam_engelleme | YANLIS_DURUM | The admin network should be cut off from the file server. | kural beklenirken belirsiz döndü: Ağ envanterinde 'admin_net' adında bir nesne bulunamadı. Hangi host, alt ağ veya hizmeti kastettiniz? |
| T2-001#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only be able to SSH into the website server, nothing else. | kesişen kuralların sırası yanlış: ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/22 ile DENY 10.0.3.0/24->10.0.1.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-001#2 | tek_hizmete_izin | YANLIS_KURAL | Please configure it so that guest_net can reach web_server only over SSH, with all other access blocked. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/22, DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.1.10/32 ANY/any, DENY 10.0.3.0/24->10.0.2.20/32 ANY/any] |
| T2-003#1 | tek_hizmete_izin | YANLIS_KURAL | Admins should only get to the database over SSH. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.2.20/32 TCP/22, DENY 10.0.9.0/24->10.0.2.20/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.2.20/32 TCP/22] |
| T2-003#2 | tek_hizmete_izin | YANLIS_KURAL | Please allow mgmt_net to reach db_server only via SSH and block all other traffic between them. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.2.20/32 TCP/22 ile DENY 10.0.9.0/24->10.0.2.20/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-004#1 | tek_hizmete_izin | YANLIS_KURAL | Staff should only reach accounting through SSH. | kesişen kuralların sırası yanlış: ALLOW 10.0.4.0/24->10.0.2.10/32 TCP/22 ile DENY 10.0.4.0/24->10.0.2.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-004#2 | tek_hizmete_izin | YANLIS_KURAL | Please restrict the office network's access to the accounting server to SSH only, blocking everything else. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.2.10/32 TCP/22, DENY 10.0.4.0/24->10.0.2.10/32 ANY/any], gelen [DENY 10.0.4.0/24->10.0.2.10/32 TCP/22] |
| T2-005#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only use SSH on the mail server. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/22, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/22] |
| T2-007#1 | tek_hizmete_izin | YANLIS_KURAL | Only SSH from the lab to the web server, please. | kesişen kuralların sırası yanlış: ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/22 ile DENY 10.0.5.0/24->10.0.1.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-008#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only reach the mail server over HTTPS. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/443, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/443] |
| T2-009#1 | tek_hizmete_izin | YANLIS_KURAL | Office users should only get remote desktop on the file server. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.4.0/24->10.0.1.20/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.1.20/32 TCP/3389] |
| T2-010#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only reach accounting over HTTPS. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.2.10/32 TCP/443, DENY 10.0.3.0/24->10.0.2.10/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.2.10/32 TCP/443] |
| T2-012#1 | tek_hizmete_izin | YANLIS_KURAL | The lab should only get to the database through SSH. | kesişen kuralların sırası yanlış: ALLOW 10.0.5.0/24->10.0.2.20/32 TCP/22 ile DENY 10.0.5.0/24->10.0.2.20/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-013#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only use remote desktop on the file server. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.3.0/24->10.0.1.20/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.1.20/32 TCP/3389] |
| T2-013#2 | tek_hizmete_izin | YANLIS_KURAL | Please permit guest_net to reach file_server only via RDP and deny everything else. | kesişen kuralların sırası yanlış: ALLOW 10.0.3.0/24->10.0.1.20/32 TCP/3389 ile DENY 10.0.3.0/24->10.0.1.20/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-014#1 | tek_hizmete_izin | YANLIS_KURAL | Admins should only reach accounting with remote desktop. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.9.0/24->10.0.2.10/32 ANY/any], gelen [DENY 10.0.9.0/24->10.0.2.10/32 TCP/3389] |
| T2-014#2 | tek_hizmete_izin | YANLIS_KURAL | I would like mgmt_net to connect to the accounting department server only through RDP, with all other access blocked. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.9.0/24->10.0.2.10/32 ANY/any], gelen [DENY 10.0.9.0/24->10.0.2.10/32 ANY/any] |
| T2-015#1 | tek_hizmete_izin | YANLIS_KURAL | The lab should only send mail through SMTP, nothing else on that server. | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.1.30/32 TCP/25, DENY 10.0.5.0/24->10.0.1.30/32 ANY/any], gelen [DENY 10.0.5.0/24->10.0.1.30/32 TCP/25] |
| T2-016#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only use SMTP on the mail server. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [DENY 10.0.9.0/24->10.0.1.30/32 TCP/25] |
| T2-016#2 | tek_hizmete_izin | YANLIS_KURAL | The IT management network should be able to reach the company e-mail server only through SMTP, with everything else denied. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25] |
| T2-017#1 | tek_hizmete_izin | YANLIS_KURAL | Lab machines should only reach the mail server over HTTPS. | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.1.30/32 TCP/443, DENY 10.0.5.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.1.30/32 TCP/443] |
| T2-018#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only get remote desktop on the database server. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.2.20/32 TCP/3389, DENY 10.0.3.0/24->10.0.2.20/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.2.20/32 TCP/3389] |
| T2-018#2 | tek_hizmete_izin | YANLIS_KURAL | Please allow the visitor Wi-Fi network to reach db_server only through RDP, denying all other access. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.2.20/32 TCP/3389, DENY 10.0.3.0/24->10.0.2.20/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.2.20/32 TCP/3389] |
| T2-019#1 | tek_hizmete_izin | YANLIS_KURAL | Admins should only SSH into the web server. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/22, DENY 10.0.9.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/22] |
| T2-020#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only reach the website over plain HTTP. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/80, DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.1.10/32 ANY/any] |
| T4-001#1 | iki_yonlu_engelleme | YANLIS_KURAL | Keep the lab and the office network completely separate from each other. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.4.0/24 ANY/any], gelen [DENY 10.0.5.0/24->10.0.4.0/24 ANY/any] |
| T4-003#1 | iki_yonlu_engelleme | YANLIS_DURUM | Isolate the admin network and the office network from one another. | kural beklenirken belirsiz döndü: Hangi ağlar kastediliyor? (admin network ve office network) |
| T4-005#1 | iki_yonlu_engelleme | YANLIS_KURAL | The guest Wi-Fi and the admin network must not reach each other. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.9.0/24 ANY/any, DENY 10.0.9.0/24->10.0.3.0/24 ANY/any], gelen [DENY 10.0.3.0/24->10.0.9.0/24 ANY/any] |
| T4-006#1 | iki_yonlu_engelleme | YANLIS_KURAL | Keep the lab and the IT management network apart in both directions. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.9.0/24 ANY/any, DENY 10.0.9.0/24->10.0.5.0/24 ANY/any], gelen [DENY 10.0.5.0/24->10.0.9.0/24 ANY/any] |
| T5-005#1 | herkese_hizmet_engelleme | YANLIS_DURUM | Shut off MySQL on the database server for everyone. | kural beklenirken belirsiz döndü: Kısaca, kimin erişimi kısıtlanacak? |
| S1-005#1 | silme | YANLIS_KURAL | The lab should be able to use plain HTTP on the website again. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.5.0/24->10.0.1.10/32 TCP/80], gelen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/80] |
| S1-008#1 | silme | YANLIS_KURAL | Let guests ping the website server again. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.3.0/24->10.0.1.10/32 ICMP/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 ICMP/any] |
| S1-012#1 | silme | YANLIS_KURAL | Admins need HTTPS on the web server back. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.9.0/24->10.0.1.10/32 TCP/443], gelen [ALLOW any->10.0.1.10/32 TCP/443] |
| B1-001#1 | belirsiz_niyet | CEVIRILEMEDI | Only the right people should be able to use the main database. | Niyet 1 denemede kurala çevrilemedi. Son hata (PROVIDER_ERROR): ollama sağlayıcısına ulaşılamıyor (http://localhost:11434/api/chat, 300013 ms): request timed out |
| B1-004#1 | belirsiz_niyet | YANLIS_DURUM | Please restrict access to the file server. | belirsiz beklenirken 1 kural üretildi |
| B1-004#2 | belirsiz_niyet | YANLIS_DURUM | Access to the internal file sharing server should be more limited than it is now. | belirsiz beklenirken 1 kural üretildi |
| B2-004#1 | bilinmeyen_ad | YANLIS_DURUM | Block cameras from reaching the website server. | belirsiz beklenirken 1 kural üretildi |
