# Çeviri deneyi raporu

Bu dosya `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | qwen2.5:7b-instruct |
| İstem şablonu | v3 |
| Niyet cümlesi | 200 |
| Zaman | 2026-12-14T15:33:27.777141500Z |
| Toplam süre | 735 sn |

## Genel sonuç

**Doğruluk: %62,0** (124 / 200)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 1 | %0,5 |
| DOGRU | 124 | %62,0 |
| YANLIS_DURUM | 13 | %6,5 |
| YANLIS_KURAL | 62 | %31,0 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 8 | 16 | %50,0 |
| bilinmeyen_ad | 12 | 16 | %75,0 |
| herkese_hizmet_engelleme | 12 | 16 | %75,0 |
| hizmet_engelleme | 29 | 30 | %96,7 |
| icmp_engelleme | 16 | 16 | %100,0 |
| iki_yonlu_engelleme | 6 | 12 | %50,0 |
| silme | 9 | 24 | %37,5 |
| tam_engelleme | 29 | 30 | %96,7 |
| tek_hizmete_izin | 3 | 40 | %7,5 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 199 | %99,5 |
| 2 | 1 | %0,5 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 1 |
| Oranı | %0,5 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 2791 ms |
| Ortalama gecikme | 3636 ms |
| Toplam token | 331817 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (76)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| T1-011#1 | tam_engelleme | YANLIS_KURAL | Students shouldn't get to the file server at all. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.1.20/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.1.20/32 ANY/any] |
| T2-001#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only be able to SSH into the website server, nothing else. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/22, DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/22, DENY 10.0.3.0/24->any ANY/any] |
| T2-001#2 | tek_hizmete_izin | YANLIS_KURAL | Please configure it so that guest_net can reach web_server only over SSH, with all other access blocked. | kesişen kuralların sırası yanlış: ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/22 ile DENY 10.0.3.0/24->10.0.1.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-002#1 | tek_hizmete_izin | YANLIS_KURAL | Let guests reach the website over HTTPS only. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/443, DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/443, DENY 10.0.3.0/24->10.0.1.10/32 TCP/any] |
| T2-002#2 | tek_hizmete_izin | YANLIS_KURAL | The guest Wi-Fi should be able to access web_server only through the secure web service, and everything else should be denied. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/443, DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/443, DENY 10.0.3.0/24->any TCP/any, DENY 10.0.3.0/24->any UDP/any] |
| T2-003#1 | tek_hizmete_izin | YANLIS_KURAL | Admins should only get to the database over SSH. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.2.20/32 TCP/22, DENY 10.0.9.0/24->10.0.2.20/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.2.20/32 TCP/22, DENY 10.0.4.0/24->10.0.2.20/32 ANY/any] |
| T2-003#2 | tek_hizmete_izin | YANLIS_KURAL | Please allow mgmt_net to reach db_server only via SSH and block all other traffic between them. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.2.20/32 TCP/22 ile DENY 10.0.9.0/24->10.0.2.20/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-004#1 | tek_hizmete_izin | YANLIS_KURAL | Staff should only reach accounting through SSH. | kesişen kuralların sırası yanlış: ALLOW 10.0.4.0/24->10.0.2.10/32 TCP/22 ile DENY 10.0.4.0/24->10.0.2.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-004#2 | tek_hizmete_izin | YANLIS_KURAL | Please restrict the office network's access to the accounting server to SSH only, blocking everything else. | kesişen kuralların sırası yanlış: ALLOW 10.0.4.0/24->10.0.2.10/32 TCP/22 ile DENY 10.0.4.0/24->10.0.2.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-005#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only use SSH on the mail server. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/22 ile DENY 10.0.9.0/24->10.0.1.30/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-005#2 | tek_hizmete_izin | YANLIS_KURAL | I would like the IT management network to reach mail_server only over SSH, with all other access denied. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/22 ile DENY 10.0.9.0/24->10.0.1.30/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-006#1 | tek_hizmete_izin | YANLIS_KURAL | Lab machines should only reach the website over HTTPS. | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/443, DENY 10.0.5.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/443, DENY 10.0.5.0/24->10.0.1.10/32 TCP/any] |
| T2-006#2 | tek_hizmete_izin | YANLIS_KURAL | Please allow lab_net to access web_server only through HTTPS and deny all other connections. | kesişen kuralların sırası yanlış: ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/443 ile DENY 10.0.5.0/24->10.0.1.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-007#1 | tek_hizmete_izin | YANLIS_KURAL | Only SSH from the lab to the web server, please. | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/22, DENY 10.0.5.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/22] |
| T2-007#2 | tek_hizmete_izin | YANLIS_KURAL | Access from the student computer lab network to web_server should be limited to SSH, with everything else blocked. | kesişen kuralların sırası yanlış: ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/22 ile DENY 10.0.5.0/24->10.0.1.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-008#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only reach the mail server over HTTPS. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/443 ile DENY 10.0.9.0/24->10.0.1.30/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-009#1 | tek_hizmete_izin | YANLIS_KURAL | Office users should only get remote desktop on the file server. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.4.0/24->10.0.1.20/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.4.0/24->any TCP/3389] |
| T2-010#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only reach accounting over HTTPS. | kesişen kuralların sırası yanlış: ALLOW 10.0.3.0/24->10.0.2.10/32 TCP/443 ile DENY 10.0.3.0/24->10.0.2.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-010#2 | tek_hizmete_izin | YANLIS_KURAL | The visitor Wi-Fi network should be able to access the accounting server only through HTTPS, with all other traffic blocked. | kesişen kuralların sırası yanlış: ALLOW 10.0.3.0/24->10.0.2.10/32 TCP/443 ile DENY 10.0.3.0/24->10.0.2.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-011#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only reach the website server over HTTPS. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/443, DENY 10.0.9.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/443, DENY 10.0.9.0/24->10.0.1.10/32 TCP/80] |
| T2-011#2 | tek_hizmete_izin | YANLIS_KURAL | Please allow the IT management network to access web_server only through HTTPS and block every other connection to it. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/443, DENY 10.0.9.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/443, DENY 10.0.9.0/24->10.0.1.10/32 TCP/any] |
| T2-012#1 | tek_hizmete_izin | YANLIS_KURAL | The lab should only get to the database through SSH. | kesişen kuralların sırası yanlış: ALLOW 10.0.5.0/24->10.0.2.20/32 TCP/22 ile DENY 10.0.5.0/24->10.0.2.20/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-012#2 | tek_hizmete_izin | YANLIS_KURAL | Access from lab_net to db_server should be limited to SSH, with all other traffic denied. | kesişen kuralların sırası yanlış: ALLOW 10.0.5.0/24->10.0.2.20/32 TCP/22 ile DENY 10.0.5.0/24->10.0.2.20/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-013#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only use remote desktop on the file server. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.3.0/24->10.0.1.20/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.3.0/24->10.0.1.20/32 TCP/3389] |
| T2-014#1 | tek_hizmete_izin | YANLIS_KURAL | Admins should only reach accounting with remote desktop. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.2.10/32 TCP/3389 ile DENY 10.0.9.0/24->10.0.2.10/32 ANY/any arasında beklenen ilki önce, gelen aynı öncelik (sıra belirsiz) |
| T2-014#2 | tek_hizmete_izin | YANLIS_KURAL | I would like mgmt_net to connect to the accounting department server only through RDP, with all other access blocked. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.9.0/24->10.0.2.10/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.9.0/24->any TCP/any] |
| T2-015#1 | tek_hizmete_izin | YANLIS_KURAL | The lab should only send mail through SMTP, nothing else on that server. | kesişen kuralların sırası yanlış: ALLOW 10.0.5.0/24->10.0.1.30/32 TCP/25 ile DENY 10.0.5.0/24->10.0.1.30/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-015#2 | tek_hizmete_izin | YANLIS_KURAL | Please allow lab_net to reach mail_server only via SMTP and block all other connections to it. | kesişen kuralların sırası yanlış: ALLOW 10.0.5.0/24->10.0.1.30/32 TCP/25 ile DENY 10.0.5.0/24->10.0.1.30/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-016#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only use SMTP on the mail server. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25, DENY 10.0.9.0/24->any TCP/25] |
| T2-016#2 | tek_hizmete_izin | YANLIS_KURAL | The IT management network should be able to reach the company e-mail server only through SMTP, with everything else denied. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25 ile DENY 10.0.9.0/24->10.0.1.30/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-017#1 | tek_hizmete_izin | YANLIS_KURAL | Lab machines should only reach the mail server over HTTPS. | kesişen kuralların sırası yanlış: ALLOW 10.0.5.0/24->10.0.1.30/32 TCP/443 ile DENY 10.0.5.0/24->10.0.1.30/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-017#2 | tek_hizmete_izin | YANLIS_KURAL | Please restrict lab_net's access to mail_server to HTTPS only and block the rest. | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.1.30/32 TCP/443, DENY 10.0.5.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.1.30/32 TCP/443, DENY 10.0.5.0/24->10.0.1.30/32 TCP/any] |
| T2-018#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only get remote desktop on the database server. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.2.20/32 TCP/3389, DENY 10.0.3.0/24->10.0.2.20/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.2.20/32 TCP/3389, DENY 10.0.3.0/24->10.0.2.20/32 TCP/3389] |
| T2-018#2 | tek_hizmete_izin | YANLIS_KURAL | Please allow the visitor Wi-Fi network to reach db_server only through RDP, denying all other access. | kesişen kuralların sırası yanlış: ALLOW 10.0.3.0/24->10.0.2.20/32 TCP/3389 ile DENY 10.0.3.0/24->10.0.2.20/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-019#1 | tek_hizmete_izin | YANLIS_KURAL | Admins should only SSH into the web server. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/22, DENY 10.0.9.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.1.10/32 TCP/22, DENY 10.0.4.0/24->10.0.1.10/32 ANY/any] |
| T2-019#2 | tek_hizmete_izin | YANLIS_KURAL | Please permit mgmt_net to reach the public website server only over SSH and block every other kind of traffic. | kesişen kuralların sırası yanlış: ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/22 ile DENY 10.0.9.0/24->10.0.1.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-020#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only reach the website over plain HTTP. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/80, DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/80, DENY 10.0.3.0/24->any TCP/any] |
| T2-020#2 | tek_hizmete_izin | YANLIS_KURAL | Please allow guest_net to access web_server only through the unencrypted web service, with all other access blocked. | kesişen kuralların sırası yanlış: ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/80 ile DENY 10.0.3.0/24->10.0.1.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T3-011#1 | hizmet_engelleme | YANLIS_KURAL | Staff shouldn't be able to send mail through SMTP. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.1.30/32 TCP/25], gelen [DENY 10.0.4.0/24->any TCP/25] |
| T4-001#2 | iki_yonlu_engelleme | YANLIS_KURAL | Please block all traffic from lab_net to staff_net and all traffic from staff_net to lab_net. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.4.0/24 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.5.0/24 ANY/any, ALLOW 10.0.5.0/24->10.0.4.0/24 ANY/any, DENY 10.0.4.0/24->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.4.0/24 ANY/any] |
| T4-002#2 | iki_yonlu_engelleme | YANLIS_KURAL | Please deny every connection from guest_net to lab_net and from lab_net to guest_net. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.3.0/24 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.5.0/24 ANY/any, ALLOW 10.0.5.0/24->10.0.3.0/24 ANY/any, DENY 10.0.3.0/24->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.3.0/24 ANY/any] |
| T4-003#2 | iki_yonlu_engelleme | YANLIS_KURAL | Please block all traffic from mgmt_net to staff_net and all traffic from staff_net to mgmt_net. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.9.0/24 ANY/any, DENY 10.0.9.0/24->10.0.4.0/24 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.9.0/24 ANY/any, ALLOW 10.0.9.0/24->10.0.4.0/24 ANY/any, DENY 10.0.4.0/24->10.0.9.0/24 ANY/any, DENY 10.0.9.0/24->10.0.4.0/24 ANY/any] |
| T4-004#2 | iki_yonlu_engelleme | YANLIS_KURAL | Please deny every connection from guest_net to staff_net and from staff_net to guest_net. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.4.0/24 ANY/any, DENY 10.0.4.0/24->10.0.3.0/24 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.3.0/24 ANY/any, DENY 10.0.3.0/24->10.0.4.0/24 ANY/any, DENY 10.0.4.0/24->10.0.3.0/24 ANY/any] |
| T4-005#2 | iki_yonlu_engelleme | YANLIS_KURAL | Please block all traffic from guest_net to mgmt_net and all traffic from mgmt_net to guest_net. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.9.0/24 ANY/any, DENY 10.0.9.0/24->10.0.3.0/24 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.3.0/24 ANY/any, DENY 10.0.3.0/24->10.0.9.0/24 ANY/any] |
| T4-006#2 | iki_yonlu_engelleme | YANLIS_KURAL | Please deny every connection from lab_net to mgmt_net and from mgmt_net to lab_net. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.9.0/24 ANY/any, DENY 10.0.9.0/24->10.0.5.0/24 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.9.0/24 ANY/any, ALLOW 10.0.9.0/24->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.9.0/24 ANY/any, DENY 10.0.9.0/24->10.0.5.0/24 ANY/any] |
| T5-004#2 | herkese_hizmet_engelleme | CEVIRILEMEDI | Please block HTTPS access to the accounting department server from every network. | Niyet 1 denemede kurala çevrilemedi. Son hata (PROVIDER_ERROR): ollama hata döndürdü (HTTP 500): {"error":"prediction aborted, token repeat limit reached"} |
| T5-005#1 | herkese_hizmet_engelleme | YANLIS_KURAL | Shut off MySQL on the database server for everyone. | kurallar farklı: beklenen [DENY any->10.0.2.20/32 TCP/3306], gelen [ALLOW any->10.0.2.20/32 TCP/3306, DENY any->10.0.2.20/32 TCP/3306] |
| T5-006#1 | herkese_hizmet_engelleme | YANLIS_KURAL | Remote desktop on the accounting server should be off for everybody. | kurallar farklı: beklenen [DENY any->10.0.2.10/32 TCP/3389], gelen [ALLOW any->10.0.2.10/32 TCP/3389, DENY any->10.0.2.10/32 TCP/3389] |
| T5-006#2 | herkese_hizmet_engelleme | YANLIS_KURAL | Please block RDP access to accounting from every network. | kurallar farklı: beklenen [DENY any->10.0.2.10/32 TCP/3389], gelen [ALLOW 10.0.3.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.3.0/24->10.0.2.10/32 TCP/3389] |
| S1-002#1 | silme | YANLIS_KURAL | Please lift the block that stops guests from reaching the website server. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/80, DENY 10.0.3.0/24->10.0.1.10/32 TCP/80] |
| S1-002#2 | silme | YANLIS_KURAL | The restriction that denies all access from guest_net to web_server should be removed. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 ANY/any] |
| S1-003#1 | silme | YANLIS_KURAL | Guests should be able to ping the mail server again. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.1.30/32 ICMP/any], gelen [ALLOW 10.0.3.0/24->10.0.1.30/32 ICMP/any] |
| S1-003#2 | silme | YANLIS_KURAL | Please remove the rule that blocks ping traffic from guest_net to mail_server. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.1.30/32 ICMP/any], gelen [DENY 10.0.4.0/24->10.0.1.10/32 TCP/443, DENY 10.0.5.0/24->10.0.1.30/32 TCP/22] |
| S1-004#1 | silme | YANLIS_KURAL | You can remove the SSH block between the lab and accounting. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.2.10/32 TCP/22], gelen [ALLOW 10.0.5.0/24->10.0.2.10/32 TCP/22, DENY 10.0.5.0/24->10.0.2.10/32 TCP/22] |
| S1-005#1 | silme | YANLIS_KURAL | The lab should be able to use plain HTTP on the website again. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.1.10/32 TCP/80], gelen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/80] |
| S1-006#1 | silme | YANLIS_KURAL | Drop the HTTP block between the office network and the website server. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.1.10/32 TCP/80], gelen [ALLOW 10.0.4.0/24->10.0.1.10/32 TCP/80, DENY 10.0.4.0/24->10.0.1.10/32 TCP/80] |
| S1-006#2 | silme | YANLIS_KURAL | Please delete the restriction that denies HTTP traffic from staff_net to web_server. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.1.10/32 TCP/80], gelen [ALLOW 10.0.4.0/24->10.0.1.10/32 TCP/80, DENY 10.0.4.0/24->10.0.1.10/32 TCP/80] |
| S1-007#1 | silme | YANLIS_KURAL | The lab should be able to ping accounting again. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.2.10/32 ICMP/any], gelen [ALLOW 10.0.5.0/24->10.0.2.10/32 ICMP/any, DENY 10.0.5.0/24->10.0.2.10/32 ICMP/any] |
| S1-008#1 | silme | YANLIS_KURAL | Let guests ping the website server again. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.1.10/32 ICMP/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 ICMP/any] |
| S1-009#1 | silme | YANLIS_KURAL | Staff need their accounting access back; please lift that block. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.2.10/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.2.10/32 ANY/any, DENY 10.0.4.0/24->10.0.2.10/32 ANY/any] |
| S1-009#2 | silme | YANLIS_KURAL | Please remove the rule that denies all access from staff_net to the accounting department server. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.2.10/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.2.10/32 ANY/any, DENY 10.0.4.0/24->10.0.2.10/32 ANY/any] |
| S1-010#1 | silme | YANLIS_DURUM | Guests should be able to ping the database server again. | kural beklenirken belirsiz döndü: Hangi ağdan veri taban sunucusuna ping (ICMP) göndermek isteniyor? |
| S1-011#1 | silme | YANLIS_KURAL | That SSH restriction from the lab to accounting isn't needed any more. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.2.10/32 TCP/22], gelen [ALLOW 10.0.5.0/24->10.0.2.10/32 TCP/22, DENY 10.0.5.0/24->10.0.2.10/32 ANY/any, DENY 10.0.5.0/24->10.0.2.10/32 TCP/22] |
| S1-012#1 | silme | YANLIS_KURAL | Admins need HTTPS on the web server back. | kurallar farklı: beklenen [DENY 10.0.9.0/24->10.0.1.10/32 TCP/443], gelen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/443] |
| B1-001#2 | belirsiz_niyet | YANLIS_DURUM | Could you make sure that access to db_server is limited to the people who actually need it? | belirsiz beklenirken 1 kural üretildi |
| B1-003#2 | belirsiz_niyet | YANLIS_DURUM | We would like web_server to be better protected than it is at the moment. | belirsiz beklenirken 1 kural üretildi |
| B1-004#1 | belirsiz_niyet | YANLIS_DURUM | Please restrict access to the file server. | belirsiz beklenirken 1 kural üretildi |
| B1-004#2 | belirsiz_niyet | YANLIS_DURUM | Access to the internal file sharing server should be more limited than it is now. | belirsiz beklenirken 2 kural üretildi |
| B1-005#2 | belirsiz_niyet | YANLIS_DURUM | Please make sure the accounting department server is only reachable by those who should have access. | belirsiz beklenirken 2 kural üretildi |
| B1-006#2 | belirsiz_niyet | YANLIS_DURUM | Could you limit the company e-mail server to the people who are supposed to be using it? | belirsiz beklenirken 2 kural üretildi |
| B1-007#1 | belirsiz_niyet | YANLIS_DURUM | Please restrict access to the database server. | belirsiz beklenirken 1 kural üretildi |
| B1-007#2 | belirsiz_niyet | YANLIS_DURUM | We need tighter access control on db_server than what is in place today. | belirsiz beklenirken 1 kural üretildi |
| B2-004#1 | bilinmeyen_ad | YANLIS_DURUM | Block cameras from reaching the website server. | belirsiz beklenirken 1 kural üretildi |
| B2-007#1 | bilinmeyen_ad | YANLIS_DURUM | Guests shouldn't be able to reach printer. | belirsiz beklenirken 1 kural üretildi |
| B2-007#2 | bilinmeyen_ad | YANLIS_DURUM | Please block all access from guest_net to printer. | belirsiz beklenirken 1 kural üretildi |
| B2-008#1 | bilinmeyen_ad | YANLIS_DURUM | Block cameras from the accounting server. | belirsiz beklenirken 2 kural üretildi |
