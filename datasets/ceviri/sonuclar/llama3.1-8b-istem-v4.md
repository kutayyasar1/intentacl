# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | llama3.1:8b |
| İstem şablonu | v4 |
| Niyet cümlesi | 200 |
| Zaman | 2026-12-20T18:06:28.586737100Z |
| Toplam süre | 964 sn |

## Genel sonuç

**Doğruluk: %70,0** (140 / 200)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 1 | %0,5 |
| DOGRU | 140 | %70,0 |
| YANLIS_DURUM | 6 | %3,0 |
| YANLIS_KURAL | 53 | %26,5 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 13 | 16 | %81,3 |
| bilinmeyen_ad | 14 | 16 | %87,5 |
| herkese_hizmet_engelleme | 15 | 16 | %93,8 |
| hizmet_engelleme | 28 | 30 | %93,3 |
| icmp_engelleme | 16 | 16 | %100,0 |
| iki_yonlu_engelleme | 9 | 12 | %75,0 |
| silme | 14 | 24 | %58,3 |
| tam_engelleme | 29 | 30 | %96,7 |
| tek_hizmete_izin | 2 | 40 | %5,0 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 195 | %97,5 |
| 2 | 3 | %1,5 |
| 3 | 2 | %1,0 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 0 |
| Oranı | %0,0 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 3228 ms |
| Ortalama gecikme | 4820 ms |
| Toplam token | 363397 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (60)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| T1-009#1 | tam_engelleme | YANLIS_DURUM | The admin network should be cut off from the file server. | kural beklenirken belirsiz döndü: Ağ envanterinde 'admin_net' adında bir nesne bulunamadı. Hangi host, alt ağ veya hizmeti kastettiniz? |
| T2-001#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only be able to SSH into the website server, nothing else. | kesişen kuralların sırası yanlış: ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/22 ile DENY 10.0.3.0/24->10.0.1.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-001#2 | tek_hizmete_izin | YANLIS_KURAL | Please configure it so that guest_net can reach web_server only over SSH, with all other access blocked. | kesişen kuralların sırası yanlış: ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/22 ile DENY 10.0.3.0/24->10.0.1.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-002#1 | tek_hizmete_izin | YANLIS_KURAL | Let guests reach the website over HTTPS only. | kesişen kuralların sırası yanlış: ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/443 ile DENY 10.0.3.0/24->10.0.1.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-002#2 | tek_hizmete_izin | YANLIS_KURAL | The guest Wi-Fi should be able to access web_server only through the secure web service, and everything else should be denied. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/443, DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/443, DENY 10.0.3.0/24->any ANY/any] |
| T2-003#1 | tek_hizmete_izin | YANLIS_KURAL | Admins should only get to the database over SSH. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.2.20/32 TCP/22 ile DENY 10.0.9.0/24->10.0.2.20/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-003#2 | tek_hizmete_izin | YANLIS_KURAL | Please allow mgmt_net to reach db_server only via SSH and block all other traffic between them. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.2.20/32 TCP/22 ile DENY 10.0.9.0/24->10.0.2.20/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-004#1 | tek_hizmete_izin | YANLIS_KURAL | Staff should only reach accounting through SSH. | kesişen kuralların sırası yanlış: ALLOW 10.0.4.0/24->10.0.2.10/32 TCP/22 ile DENY 10.0.4.0/24->10.0.2.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-005#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only use SSH on the mail server. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/22, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/22] |
| T2-005#2 | tek_hizmete_izin | YANLIS_KURAL | I would like the IT management network to reach mail_server only over SSH, with all other access denied. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/22 ile DENY 10.0.9.0/24->10.0.1.30/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-006#1 | tek_hizmete_izin | YANLIS_KURAL | Lab machines should only reach the website over HTTPS. | kesişen kuralların sırası yanlış: ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/443 ile DENY 10.0.5.0/24->10.0.1.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-006#2 | tek_hizmete_izin | YANLIS_KURAL | Please allow lab_net to access web_server only through HTTPS and deny all other connections. | kesişen kuralların sırası yanlış: ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/443 ile DENY 10.0.5.0/24->10.0.1.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-007#1 | tek_hizmete_izin | YANLIS_KURAL | Only SSH from the lab to the web server, please. | kesişen kuralların sırası yanlış: ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/22 ile DENY 10.0.5.0/24->10.0.1.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-008#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only reach the mail server over HTTPS. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/443, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/443] |
| T2-008#2 | tek_hizmete_izin | YANLIS_KURAL | Please permit the IT management network to connect to mail_server only through the secure web service and block the rest. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/443 ile DENY 10.0.9.0/24->10.0.1.30/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-009#1 | tek_hizmete_izin | YANLIS_KURAL | Office users should only get remote desktop on the file server. | kesişen kuralların sırası yanlış: ALLOW 10.0.4.0/24->10.0.1.20/32 TCP/3389 ile DENY 10.0.4.0/24->10.0.1.20/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-009#2 | tek_hizmete_izin | YANLIS_KURAL | Please allow staff_net to reach file_server only via RDP and deny every other kind of access. | kesişen kuralların sırası yanlış: ALLOW 10.0.4.0/24->10.0.1.20/32 TCP/3389 ile DENY 10.0.4.0/24->10.0.1.20/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-010#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only reach accounting over HTTPS. | kesişen kuralların sırası yanlış: ALLOW 10.0.3.0/24->10.0.2.10/32 TCP/443 ile DENY 10.0.3.0/24->10.0.2.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-010#2 | tek_hizmete_izin | YANLIS_KURAL | The visitor Wi-Fi network should be able to access the accounting server only through HTTPS, with all other traffic blocked. | kesişen kuralların sırası yanlış: ALLOW 10.0.3.0/24->10.0.2.10/32 TCP/443 ile DENY 10.0.3.0/24->10.0.2.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-011#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only reach the website server over HTTPS. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/443, DENY 10.0.9.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/443] |
| T2-011#2 | tek_hizmete_izin | YANLIS_KURAL | Please allow the IT management network to access web_server only through HTTPS and block every other connection to it. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/443 ile DENY 10.0.9.0/24->10.0.1.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-012#1 | tek_hizmete_izin | YANLIS_KURAL | The lab should only get to the database through SSH. | kesişen kuralların sırası yanlış: ALLOW 10.0.5.0/24->10.0.2.20/32 TCP/22 ile DENY 10.0.5.0/24->10.0.2.20/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-012#2 | tek_hizmete_izin | YANLIS_KURAL | Access from lab_net to db_server should be limited to SSH, with all other traffic denied. | kesişen kuralların sırası yanlış: ALLOW 10.0.5.0/24->10.0.2.20/32 TCP/22 ile DENY 10.0.5.0/24->10.0.2.20/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-013#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only use remote desktop on the file server. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.3.0/24->10.0.1.20/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.1.20/32 TCP/3389] |
| T2-013#2 | tek_hizmete_izin | YANLIS_KURAL | Please permit guest_net to reach file_server only via RDP and deny everything else. | kesişen kuralların sırası yanlış: ALLOW 10.0.3.0/24->10.0.1.20/32 TCP/3389 ile DENY 10.0.3.0/24->10.0.1.20/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-014#1 | tek_hizmete_izin | YANLIS_KURAL | Admins should only reach accounting with remote desktop. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.9.0/24->10.0.2.10/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.9.0/24->10.0.2.10/32 TCP/3389] |
| T2-014#2 | tek_hizmete_izin | YANLIS_KURAL | I would like mgmt_net to connect to the accounting department server only through RDP, with all other access blocked. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.2.10/32 TCP/3389 ile DENY 10.0.9.0/24->10.0.2.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-015#1 | tek_hizmete_izin | YANLIS_KURAL | The lab should only send mail through SMTP, nothing else on that server. | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.1.30/32 TCP/25, DENY 10.0.5.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.1.30/32 TCP/25, DENY 10.0.5.0/24->10.0.1.30/32 TCP/25] |
| T2-015#2 | tek_hizmete_izin | YANLIS_KURAL | Please allow lab_net to reach mail_server only via SMTP and block all other connections to it. | kesişen kuralların sırası yanlış: ALLOW 10.0.5.0/24->10.0.1.30/32 TCP/25 ile DENY 10.0.5.0/24->10.0.1.30/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-016#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only use SMTP on the mail server. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25 ile DENY 10.0.9.0/24->10.0.1.30/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-016#2 | tek_hizmete_izin | YANLIS_KURAL | The IT management network should be able to reach the company e-mail server only through SMTP, with everything else denied. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25 ile DENY 10.0.9.0/24->10.0.1.30/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-017#1 | tek_hizmete_izin | YANLIS_KURAL | Lab machines should only reach the mail server over HTTPS. | kesişen kuralların sırası yanlış: ALLOW 10.0.5.0/24->10.0.1.30/32 TCP/443 ile DENY 10.0.5.0/24->10.0.1.30/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-017#2 | tek_hizmete_izin | YANLIS_KURAL | Please restrict lab_net's access to mail_server to HTTPS only and block the rest. | kesişen kuralların sırası yanlış: ALLOW 10.0.5.0/24->10.0.1.30/32 TCP/443 ile DENY 10.0.5.0/24->10.0.1.30/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-018#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only get remote desktop on the database server. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.2.20/32 TCP/3389, DENY 10.0.3.0/24->10.0.2.20/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.2.20/32 TCP/any, DENY 10.0.3.0/24->10.0.2.20/32 TCP/3389] |
| T2-018#2 | tek_hizmete_izin | YANLIS_KURAL | Please allow the visitor Wi-Fi network to reach db_server only through RDP, denying all other access. | kesişen kuralların sırası yanlış: ALLOW 10.0.3.0/24->10.0.2.20/32 TCP/3389 ile DENY 10.0.3.0/24->10.0.2.20/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-019#1 | tek_hizmete_izin | YANLIS_KURAL | Admins should only SSH into the web server. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/22 ile DENY 10.0.9.0/24->10.0.1.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-019#2 | tek_hizmete_izin | YANLIS_KURAL | Please permit mgmt_net to reach the public website server only over SSH and block every other kind of traffic. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/22 ile DENY 10.0.9.0/24->10.0.1.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-020#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only reach the website over plain HTTP. | kesişen kuralların sırası yanlış: ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/80 ile DENY 10.0.3.0/24->10.0.1.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-020#2 | tek_hizmete_izin | YANLIS_KURAL | Please allow guest_net to access web_server only through the unencrypted web service, with all other access blocked. | kesişen kuralların sırası yanlış: ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/80 ile DENY 10.0.3.0/24->10.0.1.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T3-008#1 | hizmet_engelleme | YANLIS_KURAL | No remote desktop from the lab to accounting. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.2.10/32 TCP/3389], gelen [DENY 10.0.5.0/24->10.0.2.10/32 ANY/any] |
| T3-010#1 | hizmet_engelleme | YANLIS_KURAL | The lab shouldn't reach the website over HTTPS. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.1.10/32 TCP/443], gelen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/any, DENY 10.0.5.0/24->10.0.1.10/32 TCP/443] |
| T4-001#1 | iki_yonlu_engelleme | YANLIS_KURAL | Keep the lab and the office network completely separate from each other. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.4.0/24 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.5.0/24 ANY/any, DENY 10.0.4.0/24->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.4.0/24 ANY/any] |
| T4-003#1 | iki_yonlu_engelleme | YANLIS_DURUM | Isolate the admin network and the office network from one another. | kural beklenirken belirsiz döndü: Hangi ağın diğerinin erişimi kısıtlanacak? (admin network veya office network) |
| T4-006#1 | iki_yonlu_engelleme | YANLIS_KURAL | Keep the lab and the IT management network apart in both directions. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.9.0/24 ANY/any, DENY 10.0.9.0/24->10.0.5.0/24 ANY/any], gelen [DENY 10.0.5.0/24->10.0.9.0/24 ANY/any] |
| T5-007#2 | herkese_hizmet_engelleme | YANLIS_KURAL | Please deny RDP access to the internal file sharing server from all sources. | kurallar farklı: beklenen [DENY any->10.0.1.20/32 TCP/3389], gelen [DENY any->10.0.1.20/32 ANY/any] |
| S1-001#2 | silme | YANLIS_KURAL | Please remove the rule that blocks SSH access from lab_net to db_server; that restriction is no longer needed. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.20/32 TCP/22], gelen [SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.20/32 TCP/22, SIL[aktif 3] DENY 10.0.3.0/24->10.0.2.10/32 TCP/3389] |
| S1-002#1 | silme | YANLIS_KURAL | Please lift the block that stops guests from reaching the website server. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 ANY/any, DENY 10.0.3.0/24->10.0.1.10/32 ANY/any] |
| S1-003#1 | silme | YANLIS_KURAL | Guests should be able to ping the mail server again. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.3.0/24->10.0.1.30/32 ICMP/any], gelen [ALLOW 10.0.3.0/24->10.0.1.30/32 ICMP/any, DENY 10.0.3.0/24->10.0.1.30/32 ANY/any] |
| S1-005#1 | silme | YANLIS_KURAL | The lab should be able to use plain HTTP on the website again. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.5.0/24->10.0.1.10/32 TCP/80], gelen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/80, SIL[aktif 3] DENY 10.0.5.0/24->10.0.1.10/32 TCP/80] |
| S1-006#1 | silme | YANLIS_KURAL | Drop the HTTP block between the office network and the website server. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.4.0/24->10.0.1.10/32 TCP/80], gelen [ALLOW 10.0.4.0/24->10.0.1.10/32 TCP/80, SIL[aktif 1] DENY 10.0.4.0/24->10.0.1.10/32 TCP/80] |
| S1-006#2 | silme | YANLIS_KURAL | Please delete the restriction that denies HTTP traffic from staff_net to web_server. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.4.0/24->10.0.1.10/32 TCP/80], gelen [SIL[aktif 3] DENY 10.0.3.0/24->10.0.2.10/32 ICMP/any] |
| S1-007#1 | silme | YANLIS_KURAL | The lab should be able to ping accounting again. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.10/32 ICMP/any], gelen [ALLOW 10.0.5.0/24->10.0.2.10/32 ICMP/any, SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.10/32 ICMP/any] |
| S1-008#1 | silme | YANLIS_KURAL | Let guests ping the website server again. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.3.0/24->10.0.1.10/32 ICMP/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 ICMP/any, SIL[aktif 3] DENY 10.0.3.0/24->10.0.1.10/32 ICMP/any] |
| S1-010#1 | silme | YANLIS_KURAL | Guests should be able to ping the database server again. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.3.0/24->10.0.2.20/32 ICMP/any], gelen [ALLOW 10.0.3.0/24->10.0.2.20/32 ICMP/any, DENY 10.0.3.0/24->10.0.2.20/32 ANY/any] |
| S1-012#1 | silme | YANLIS_KURAL | Admins need HTTPS on the web server back. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.9.0/24->10.0.1.10/32 TCP/443], gelen [ALLOW any->10.0.1.10/32 TCP/443, DENY any->10.0.1.10/32 ANY/any] |
| B1-004#1 | belirsiz_niyet | YANLIS_DURUM | Please restrict access to the file server. | belirsiz beklenirken 1 kural üretildi |
| B1-004#2 | belirsiz_niyet | YANLIS_DURUM | Access to the internal file sharing server should be more limited than it is now. | belirsiz beklenirken 2 kural üretildi |
| B1-008#2 | belirsiz_niyet | CEVIRILEMEDI | The rule set for staff_net has grown messy over time and should be tidied up. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): 'smtp' bir hizmet adı; bu alanda host veya alt ağ adı kullanılmalı (hizmetler hedef_port alanına yazılır); 'mysql' bir hizmet adı; bu alanda host veya alt ağ adı kullanılmalı (hizmetler hedef_port alanına yazılır); 'dns' bir hizmet adı; bu alanda host veya alt ağ adı kullanılmalı (hizmetler hedef_port alanına yazılır); 'http' bir hizmet adı; bu alanda host veya alt ağ adı kullanılmalı (hizmetler hedef_port alanına yazılır); 'https' bir hizmet adı; bu alanda host veya alt ağ adı kullanılmalı (hizmetler hedef_port alanına yazılır); 'ssh' bir hizmet adı; bu alanda host veya alt ağ adı kullanılmalı (hizmetler hedef_port alanına yazılır); 'rdp' bir hizmet adı; bu alanda host veya alt ağ adı kullanılmalı (hizmetler hedef_port alanına yazılır) |
| B2-004#1 | bilinmeyen_ad | YANLIS_DURUM | Block cameras from reaching the website server. | belirsiz beklenirken 1 kural üretildi |
| B2-008#1 | bilinmeyen_ad | YANLIS_DURUM | Block cameras from the accounting server. | belirsiz beklenirken 1 kural üretildi |
