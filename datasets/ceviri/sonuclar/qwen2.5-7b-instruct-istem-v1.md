# Çeviri deneyi raporu

Bu dosya `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | qwen2.5:7b-instruct |
| İstem şablonu | v1 |
| Niyet cümlesi | 200 |
| Zaman | 2026-12-14T14:29:06.645345600Z |
| Toplam süre | 583 sn |

## Genel sonuç

**Doğruluk: %65,5** (131 / 200)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 7 | %3,5 |
| DOGRU | 131 | %65,5 |
| YANLIS_DURUM | 19 | %9,5 |
| YANLIS_KURAL | 43 | %21,5 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 3 | 16 | %18,8 |
| bilinmeyen_ad | 13 | 16 | %81,3 |
| herkese_hizmet_engelleme | 14 | 16 | %87,5 |
| hizmet_engelleme | 27 | 30 | %90,0 |
| icmp_engelleme | 16 | 16 | %100,0 |
| iki_yonlu_engelleme | 10 | 12 | %83,3 |
| silme | 12 | 24 | %50,0 |
| tam_engelleme | 29 | 30 | %96,7 |
| tek_hizmete_izin | 7 | 40 | %17,5 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 198 | %99,0 |
| 2 | 2 | %1,0 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 7 |
| Oranı | %3,5 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 2570 ms |
| Ortalama gecikme | 2750 ms |
| Toplam token | 231975 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (69)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| T1-011#1 | tam_engelleme | YANLIS_KURAL | Students shouldn't get to the file server at all. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.1.20/32 ANY/any], gelen [DENY 10.0.1.0/24->10.0.1.20/32 ANY/any, DENY 10.0.3.0/24->10.0.1.20/32 ANY/any, DENY 10.0.4.0/24->10.0.1.20/32 ANY/any, DENY 10.0.5.0/24->10.0.1.20/32 ANY/any, DENY 10.0.9.0/24->10.0.1.20/32 ANY/any] |
| T2-001#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only be able to SSH into the website server, nothing else. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/22, DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/22, DENY 10.0.3.0/24->any ANY/any] |
| T2-001#2 | tek_hizmete_izin | YANLIS_KURAL | Please configure it so that guest_net can reach web_server only over SSH, with all other access blocked. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/22, DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/22, DENY 10.0.3.0/24->any ANY/any] |
| T2-002#1 | tek_hizmete_izin | YANLIS_KURAL | Let guests reach the website over HTTPS only. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/443, DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/443, DENY 10.0.3.0/24->any TCP/any] |
| T2-002#2 | tek_hizmete_izin | YANLIS_KURAL | The guest Wi-Fi should be able to access web_server only through the secure web service, and everything else should be denied. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/443, DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/443, DENY 10.0.3.0/24->any ANY/any] |
| T2-003#1 | tek_hizmete_izin | YANLIS_KURAL | Admins should only get to the database over SSH. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.2.20/32 TCP/22, DENY 10.0.9.0/24->10.0.2.20/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.2.20/32 TCP/22, DENY 10.0.4.0/24->10.0.2.20/32 ANY/any] |
| T2-003#2 | tek_hizmete_izin | CEVIRILEMEDI | Please allow mgmt_net to reach db_server only via SSH and block all other traffic between them. | Niyet 1 denemede kurala çevrilemedi. Son hata (PROVIDER_ERROR): ollama hata döndürdü (HTTP 500): {"error":"prediction aborted, token repeat limit reached"} |
| T2-004#1 | tek_hizmete_izin | YANLIS_KURAL | Staff should only reach accounting through SSH. | kesişen kuralların sırası yanlış: ALLOW 10.0.4.0/24->10.0.2.10/32 TCP/22 ile DENY 10.0.4.0/24->10.0.2.10/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| T2-004#2 | tek_hizmete_izin | CEVIRILEMEDI | Please restrict the office network's access to the accounting server to SSH only, blocking everything else. | Niyet 1 denemede kurala çevrilemedi. Son hata (PROVIDER_ERROR): ollama hata döndürdü (HTTP 500): {"error":"prediction aborted, token repeat limit reached"} |
| T2-005#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only use SSH on the mail server. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/22, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/22, DENY 10.0.9.0/24->any TCP/any] |
| T2-005#2 | tek_hizmete_izin | YANLIS_KURAL | I would like the IT management network to reach mail_server only over SSH, with all other access denied. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/22, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/22, DENY 10.0.9.0/24->any ANY/any] |
| T2-006#1 | tek_hizmete_izin | YANLIS_KURAL | Lab machines should only reach the website over HTTPS. | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/443, DENY 10.0.5.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/443, DENY 10.0.5.0/24->any TCP/443] |
| T2-006#2 | tek_hizmete_izin | CEVIRILEMEDI | Please allow lab_net to access web_server only through HTTPS and deny all other connections. | Niyet 1 denemede kurala çevrilemedi. Son hata (PROVIDER_ERROR): ollama hata döndürdü (HTTP 500): {"error":"prediction aborted, token repeat limit reached"} |
| T2-007#1 | tek_hizmete_izin | YANLIS_KURAL | Only SSH from the lab to the web server, please. | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/22, DENY 10.0.5.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/22] |
| T2-008#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only reach the mail server over HTTPS. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/443, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/443, DENY 10.0.9.0/24->any TCP/any] |
| T2-008#2 | tek_hizmete_izin | CEVIRILEMEDI | Please permit the IT management network to connect to mail_server only through the secure web service and block the rest. | Niyet 1 denemede kurala çevrilemedi. Son hata (PROVIDER_ERROR): ollama hata döndürdü (HTTP 500): {"error":"prediction aborted, token repeat limit reached"} |
| T2-009#1 | tek_hizmete_izin | YANLIS_KURAL | Office users should only get remote desktop on the file server. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.4.0/24->10.0.1.20/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.4.0/24->any TCP/3389] |
| T2-010#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only reach accounting over HTTPS. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.2.10/32 TCP/443, DENY 10.0.3.0/24->10.0.2.10/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.2.10/32 TCP/443, DENY 10.0.3.0/24->any TCP/any] |
| T2-010#2 | tek_hizmete_izin | YANLIS_KURAL | The visitor Wi-Fi network should be able to access the accounting server only through HTTPS, with all other traffic blocked. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.2.10/32 TCP/443, DENY 10.0.3.0/24->10.0.2.10/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.2.10/32 TCP/443, DENY 10.0.3.0/24->any ANY/any] |
| T2-011#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only reach the website server over HTTPS. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/443, DENY 10.0.9.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/443, DENY 10.0.9.0/24->any TCP/443] |
| T2-011#2 | tek_hizmete_izin | YANLIS_KURAL | Please allow the IT management network to access web_server only through HTTPS and block every other connection to it. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/443, DENY 10.0.9.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/443, DENY 10.0.9.0/24->10.0.1.10/32 TCP/any] |
| T2-013#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only use remote desktop on the file server. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.3.0/24->10.0.1.20/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.3.0/24->any TCP/3389] |
| T2-014#1 | tek_hizmete_izin | YANLIS_KURAL | Admins should only reach accounting with remote desktop. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.9.0/24->10.0.2.10/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.4.0/24->10.0.2.10/32 ANY/any] |
| T2-014#2 | tek_hizmete_izin | YANLIS_KURAL | I would like mgmt_net to connect to the accounting department server only through RDP, with all other access blocked. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.9.0/24->10.0.2.10/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.9.0/24->any ANY/any] |
| T2-015#1 | tek_hizmete_izin | YANLIS_KURAL | The lab should only send mail through SMTP, nothing else on that server. | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.1.30/32 TCP/25, DENY 10.0.5.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.1.30/32 TCP/25, DENY 10.0.5.0/24->10.0.1.30/32 TCP/any] |
| T2-015#2 | tek_hizmete_izin | CEVIRILEMEDI | Please allow lab_net to reach mail_server only via SMTP and block all other connections to it. | Niyet 1 denemede kurala çevrilemedi. Son hata (PROVIDER_ERROR): ollama hata döndürdü (HTTP 500): {"error":"prediction aborted, token repeat limit reached"} |
| T2-016#1 | tek_hizmete_izin | YANLIS_KURAL | mgmt_net should only use SMTP on the mail server. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25, DENY 10.0.9.0/24->any TCP/25] |
| T2-016#2 | tek_hizmete_izin | YANLIS_KURAL | The IT management network should be able to reach the company e-mail server only through SMTP, with everything else denied. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25, DENY 10.0.9.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.30/32 TCP/25, DENY 10.0.9.0/24->any ANY/any] |
| T2-018#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only get remote desktop on the database server. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.2.20/32 TCP/3389, DENY 10.0.3.0/24->10.0.2.20/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.2.20/32 TCP/3389, DENY 10.0.3.0/24->any TCP/3389] |
| T2-018#2 | tek_hizmete_izin | CEVIRILEMEDI | Please allow the visitor Wi-Fi network to reach db_server only through RDP, denying all other access. | Niyet 1 denemede kurala çevrilemedi. Son hata (PROVIDER_ERROR): ollama hata döndürdü (HTTP 500): {"error":"prediction aborted, token repeat limit reached"} |
| T2-019#1 | tek_hizmete_izin | YANLIS_KURAL | Admins should only SSH into the web server. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/22, DENY 10.0.9.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.1.10/32 TCP/22, DENY 10.0.4.0/24->10.0.1.10/32 ANY/any] |
| T2-019#2 | tek_hizmete_izin | YANLIS_KURAL | Please permit mgmt_net to reach the public website server only over SSH and block every other kind of traffic. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/22, DENY 10.0.9.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/22, DENY 10.0.9.0/24->any ANY/any] |
| T2-020#1 | tek_hizmete_izin | YANLIS_KURAL | Guests should only reach the website over plain HTTP. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/80, DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/80, DENY 10.0.3.0/24->any TCP/any] |
| T2-020#2 | tek_hizmete_izin | YANLIS_KURAL | Please allow guest_net to access web_server only through the unencrypted web service, with all other access blocked. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/80, DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/80, DENY 10.0.3.0/24->any ANY/any] |
| T3-004#1 | hizmet_engelleme | YANLIS_KURAL | No SSH from the lab network to the web server. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.1.10/32 TCP/22], gelen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/any, DENY 10.0.5.0/24->10.0.1.10/32 TCP/22] |
| T3-008#1 | hizmet_engelleme | YANLIS_KURAL | No remote desktop from the lab to accounting. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.2.10/32 TCP/3389], gelen [ALLOW 10.0.5.0/24->10.0.2.10/32 TCP/any, DENY 10.0.5.0/24->10.0.2.10/32 TCP/3389] |
| T3-011#1 | hizmet_engelleme | YANLIS_KURAL | Staff shouldn't be able to send mail through SMTP. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.1.30/32 TCP/25], gelen [DENY 10.0.4.0/24->any TCP/25] |
| T4-003#1 | iki_yonlu_engelleme | YANLIS_KURAL | Isolate the admin network and the office network from one another. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.9.0/24 ANY/any, DENY 10.0.9.0/24->10.0.4.0/24 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.4.0/24 ANY/any, DENY 10.0.4.0/24->10.0.9.0/24 ANY/any] |
| T4-004#2 | iki_yonlu_engelleme | CEVIRILEMEDI | Please deny every connection from guest_net to staff_net and from staff_net to guest_net. | Niyet 1 denemede kurala çevrilemedi. Son hata (PROVIDER_ERROR): ollama hata döndürdü (HTTP 500): {"error":"prediction aborted, token repeat limit reached"} |
| T5-001#2 | herkese_hizmet_engelleme | YANLIS_KURAL | Please block secure web access to mail_server from every network. | kurallar farklı: beklenen [DENY any->10.0.1.30/32 TCP/443], gelen [DENY 10.0.1.0/24->10.0.1.30/32 TCP/443, DENY 10.0.3.0/24->10.0.1.30/32 TCP/443, DENY 10.0.4.0/24->10.0.1.30/32 TCP/443, DENY 10.0.5.0/24->10.0.1.30/32 TCP/443, DENY 10.0.9.0/24->10.0.1.30/32 TCP/443] |
| T5-006#2 | herkese_hizmet_engelleme | YANLIS_KURAL | Please block RDP access to accounting from every network. | kurallar farklı: beklenen [DENY any->10.0.2.10/32 TCP/3389], gelen [DENY 10.0.1.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.3.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.4.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.5.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.9.0/24->10.0.2.10/32 TCP/3389] |
| S1-002#1 | silme | YANLIS_KURAL | Please lift the block that stops guests from reaching the website server. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 TCP/80] |
| S1-003#1 | silme | YANLIS_KURAL | Guests should be able to ping the mail server again. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.1.30/32 ICMP/any], gelen [ALLOW 10.0.3.0/24->10.0.1.30/32 ICMP/any] |
| S1-003#2 | silme | YANLIS_KURAL | Please remove the rule that blocks ping traffic from guest_net to mail_server. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.1.30/32 ICMP/any], gelen [DENY 10.0.5.0/24->10.0.1.30/32 TCP/22] |
| S1-004#1 | silme | YANLIS_DURUM | You can remove the SSH block between the lab and accounting. | kural beklenirken belirsiz döndü: Lab_net ağının Accounting sunucusuna SSH ile erişimini engelleyen kuralı kaldırabilir misiniz? |
| S1-005#1 | silme | YANLIS_KURAL | The lab should be able to use plain HTTP on the website again. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.1.10/32 TCP/80], gelen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/80] |
| S1-007#1 | silme | YANLIS_KURAL | The lab should be able to ping accounting again. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.2.10/32 ICMP/any], gelen [ALLOW 10.0.5.0/24->10.0.2.10/32 ICMP/any] |
| S1-007#2 | silme | YANLIS_DURUM | Please remove the rule that blocks ping traffic from lab_net to the accounting department server. | kural beklenirken belirsiz döndü: Hangi kuralın kaldırılacağını belirtmek için lab_net ağının ve accounting sunucusuna giden ICMP trafiğine izin veren kuralın önceliği numarasını belirtmelisiniz. |
| S1-008#1 | silme | YANLIS_KURAL | Let guests ping the website server again. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.1.10/32 ICMP/any], gelen [ALLOW 10.0.3.0/24->10.0.1.10/32 ICMP/any] |
| S1-008#2 | silme | YANLIS_KURAL | Please delete the rule that denies ping from guest_net to web_server. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.1.10/32 ICMP/any], gelen [DENY 10.0.4.0/24->10.0.2.20/32 ANY/any] |
| S1-010#1 | silme | YANLIS_KURAL | Guests should be able to ping the database server again. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.2.20/32 ICMP/any], gelen [ALLOW 10.0.3.0/24->10.0.2.20/32 ICMP/any] |
| S1-012#1 | silme | YANLIS_KURAL | Admins need HTTPS on the web server back. | kurallar farklı: beklenen [DENY 10.0.9.0/24->10.0.1.10/32 TCP/443], gelen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/443] |
| S1-012#2 | silme | YANLIS_DURUM | Please remove the rule that blocks HTTPS access from mgmt_net to web_server. | kural beklenirken belirsiz döndü: Hangi kuralı kaldırmak istediğinizi belirtir misiniz? |
| B1-001#1 | belirsiz_niyet | YANLIS_DURUM | Only the right people should be able to use the main database. | belirsiz beklenirken 2 kural üretildi |
| B1-001#2 | belirsiz_niyet | YANLIS_DURUM | Could you make sure that access to db_server is limited to the people who actually need it? | belirsiz beklenirken 2 kural üretildi |
| B1-002#1 | belirsiz_niyet | YANLIS_DURUM | We should tighten up security between the offices. | belirsiz beklenirken 2 kural üretildi |
| B1-003#1 | belirsiz_niyet | YANLIS_DURUM | Can you make the website server more secure? | belirsiz beklenirken 4 kural üretildi |
| B1-003#2 | belirsiz_niyet | YANLIS_DURUM | We would like web_server to be better protected than it is at the moment. | belirsiz beklenirken 2 kural üretildi |
| B1-004#1 | belirsiz_niyet | YANLIS_DURUM | Please restrict access to the file server. | belirsiz beklenirken 1 kural üretildi |
| B1-004#2 | belirsiz_niyet | YANLIS_DURUM | Access to the internal file sharing server should be more limited than it is now. | belirsiz beklenirken 4 kural üretildi |
| B1-005#1 | belirsiz_niyet | YANLIS_DURUM | Only the right people should be using the accounting server. | belirsiz beklenirken 2 kural üretildi |
| B1-005#2 | belirsiz_niyet | YANLIS_DURUM | Please make sure the accounting department server is only reachable by those who should have access. | belirsiz beklenirken 2 kural üretildi |
| B1-006#1 | belirsiz_niyet | YANLIS_DURUM | Only the right people should have access to the mail server. | belirsiz beklenirken 2 kural üretildi |
| B1-006#2 | belirsiz_niyet | YANLIS_DURUM | Could you limit the company e-mail server to the people who are supposed to be using it? | belirsiz beklenirken 2 kural üretildi |
| B1-007#1 | belirsiz_niyet | YANLIS_DURUM | Please restrict access to the database server. | belirsiz beklenirken 2 kural üretildi |
| B1-007#2 | belirsiz_niyet | YANLIS_DURUM | We need tighter access control on db_server than what is in place today. | belirsiz beklenirken 3 kural üretildi |
| B2-004#1 | bilinmeyen_ad | YANLIS_DURUM | Block cameras from reaching the website server. | belirsiz beklenirken 1 kural üretildi |
| B2-007#1 | bilinmeyen_ad | YANLIS_DURUM | Guests shouldn't be able to reach printer. | belirsiz beklenirken 1 kural üretildi |
| B2-008#1 | bilinmeyen_ad | YANLIS_DURUM | Block cameras from the accounting server. | belirsiz beklenirken 1 kural üretildi |
