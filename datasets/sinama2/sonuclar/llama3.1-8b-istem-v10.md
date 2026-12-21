# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | llama3.1:8b |
| İstem şablonu | v10 |
| Niyet cümlesi | 120 |
| Zaman | 2026-12-21T03:39:54.073935200Z |
| Toplam süre | 798 sn |

## Genel sonuç

**Doğruluk: %70,8** (85 / 120)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 1 | %0,8 |
| DOGRU | 85 | %70,8 |
| YANLIS_DURUM | 8 | %6,7 |
| YANLIS_KURAL | 26 | %21,7 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 12 | 18 | %66,7 |
| bilinmeyen_ad | 9 | 9 | %100,0 |
| herkese_hizmet_engelleme | 6 | 9 | %66,7 |
| hizmet_engelleme | 16 | 18 | %88,9 |
| icmp_engelleme | 7 | 9 | %77,8 |
| iki_yonlu_engelleme | 4 | 9 | %44,4 |
| silme | 15 | 15 | %100,0 |
| tam_engelleme | 8 | 9 | %88,9 |
| tek_hizmete_izin | 8 | 24 | %33,3 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 88 | %73,3 |
| 2 | 19 | %15,8 |
| 3 | 13 | %10,8 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 1 |
| Oranı | %0,8 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 2689 ms |
| Ortalama gecikme | 4152 ms |
| Toplam token | 356108 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (35)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| H2-T1-03#3 | tam_engelleme | YANLIS_KURAL | Ana veritabanı sunucusundan misafir Wi-Fi ağına gelen tüm paketleri düşürelim. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.3.0/24 ANY/any], gelen [DENY 10.0.3.0/24->10.0.2.20/32 ANY/any] |
| H2-T3-04#3 | hizmet_engelleme | YANLIS_KURAL | Şirketin herkese açık web sunucusundan e-posta sunucusunun 25 numaralı TCP portuna gelen bağlantıları reddedin. | kurallar farklı: beklenen [DENY 10.0.1.10/32->10.0.1.30/32 TCP/25], gelen [DENY any->10.0.1.30/32 TCP/25] |
| H2-T3-06#3 | hizmet_engelleme | YANLIS_DURUM | Öğrenci laboratuvarı ağından BT yönetim ağındaki herhangi bir cihazın 53 numaralı UDP portuna gönderilen paketleri düşürelim. | kural beklenirken belirsiz döndü: Hangi cihazın 53 numaralı UDP portuna erişimi kısıtlanacak? |
| H2-T5-01#2 | herkese_hizmet_engelleme | YANLIS_KURAL | Disable remote desktop access to the main database server from all sources. | kurallar farklı: beklenen [DENY any->10.0.2.20/32 TCP/3389], gelen [DENY any->10.0.2.20/32 ANY/any] |
| H2-T5-01#3 | herkese_hizmet_engelleme | YANLIS_KURAL | Ana veritabanı sunucusuna uzak masaüstü erişimini kaynağı ne olursa olsun engelleyin. | kurallar farklı: beklenen [DENY any->10.0.2.20/32 TCP/3389], gelen [DENY any->10.0.2.20/32 ANY/any] |
| H2-T5-03#1 | herkese_hizmet_engelleme | YANLIS_KURAL | Block MySQL to the whole DMZ for everyone. | kurallar farklı: beklenen [DENY any->10.0.1.0/24 TCP/3306], gelen [DENY any->10.0.1.0/24 ANY/any] |
| H2-T6-02#1 | icmp_engelleme | YANLIS_KURAL | Keep all ICMP from db_server off web_server. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.1.10/32 ICMP/any], gelen [DENY any->10.0.1.10/32 ICMP/any] |
| H2-T6-02#3 | icmp_engelleme | YANLIS_DURUM | Şirketin herkese açık web sunucusu, ana veritabanı sunucusunun gönderdiği tüm ICMP trafiğini reddetsin. | kural beklenirken belirsiz döndü: Kullanıcıca hangi ağdan erişilmek istendiğini sorulmalıdır. guest_net, staff_net, lab_net, mgmt_net, server_net, web_server, file_server, mail_server, accounting, db_server, controller adlarından hangisi kastediliyor? |
| H2-T4-01#1 | iki_yonlu_engelleme | YANLIS_KURAL | Cut off all traffic both ways between guest_net and accounting. | kurallar farklı: beklenen [DENY 10.0.2.10/32->10.0.3.0/24 ANY/any, DENY 10.0.3.0/24->10.0.2.10/32 ANY/any], gelen [DENY 10.0.3.0/24->10.0.2.10/32 ANY/any] |
| H2-T4-01#2 | iki_yonlu_engelleme | YANLIS_KURAL | The accounting server must neither send traffic to the visitor Wi-Fi network nor receive any traffic from it. | kurallar farklı: beklenen [DENY 10.0.2.10/32->10.0.3.0/24 ANY/any, DENY 10.0.3.0/24->10.0.2.10/32 ANY/any], gelen [DENY 10.0.2.10/32->10.0.3.0/24 ANY/any] |
| H2-T4-02#1 | iki_yonlu_engelleme | YANLIS_KURAL | Can we completely isolate db_server and staff_net from each other? | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.4.0/24 ANY/any, DENY 10.0.4.0/24->10.0.2.20/32 ANY/any], gelen [DENY 10.0.2.20/32->10.0.4.0/24 ANY/any] |
| H2-T4-02#2 | iki_yonlu_engelleme | YANLIS_KURAL | Block every protocol in both directions between the employee office network and the main database server. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.4.0/24 ANY/any, DENY 10.0.4.0/24->10.0.2.20/32 ANY/any], gelen [DENY 10.0.4.0/24->10.0.2.20/32 ANY/any] |
| H2-T4-03#1 | iki_yonlu_engelleme | YANLIS_KURAL | Don't let mail_server and file_server talk to each other at all. | kurallar farklı: beklenen [DENY 10.0.1.20/32->10.0.1.30/32 ANY/any, DENY 10.0.1.30/32->10.0.1.20/32 ANY/any], gelen [DENY 10.0.1.30/32->10.0.1.20/32 ANY/any] |
| H2-T2-02#1 | tek_hizmete_izin | YANLIS_KURAL | Make SMTP the only way db_server can reach mail_server. | kurallar farklı: beklenen [ALLOW 10.0.2.20/32->10.0.1.30/32 TCP/25, DENY 10.0.2.20/32->10.0.1.30/32 ANY/any], gelen [DENY 10.0.2.20/32->10.0.1.30/32 ANY/any] |
| H2-T2-02#2 | tek_hizmete_izin | YANLIS_KURAL | The main database server may access the company email server solely through its SMTP service. | kurallar farklı: beklenen [ALLOW 10.0.2.20/32->10.0.1.30/32 TCP/25, DENY 10.0.2.20/32->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.2.20/32->10.0.1.30/32 TCP/25] |
| H2-T2-02#3 | tek_hizmete_izin | YANLIS_KURAL | Ana veritabanı sunucusu şirketin e-posta sunucusuna yalnızca SMTP üzerinden erişebilsin. | kesişen kuralların sırası yanlış: ALLOW 10.0.2.20/32->10.0.1.30/32 TCP/25 ile DENY 10.0.2.20/32->10.0.1.30/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| H2-T2-03#1 | tek_hizmete_izin | YANLIS_KURAL | Give staff_net RDP access to lab_net and nothing more on that network. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.5.0/24 TCP/3389, DENY 10.0.4.0/24->10.0.5.0/24 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.5.0/24 TCP/3389] |
| H2-T2-03#2 | tek_hizmete_izin | YANLIS_KURAL | Limit access from the office network to the student computer lab network to remote desktop connections only. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.5.0/24 TCP/3389, DENY 10.0.4.0/24->10.0.5.0/24 ANY/any], gelen [DENY 10.0.4.0/24->10.0.5.0/24 TCP/3389] |
| H2-T2-03#3 | tek_hizmete_izin | YANLIS_KURAL | Ofis ağından öğrenci laboratuvarı ağına erişimi yalnızca uzak masaüstü bağlantılarıyla sınırlayın. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.5.0/24 TCP/3389, DENY 10.0.4.0/24->10.0.5.0/24 ANY/any], gelen [DENY 10.0.4.0/24->10.0.5.0/24 TCP/3389] |
| H2-T2-05#1 | tek_hizmete_izin | YANLIS_KURAL | Keep it SSH only from mgmt_net into staff_net. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.4.0/24 TCP/22, DENY 10.0.9.0/24->10.0.4.0/24 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.4.0/24 TCP/22] |
| H2-T2-05#2 | tek_hizmete_izin | YANLIS_KURAL | Hosts on the employee office network should accept connections to TCP port 22 from the IT management network and reject everything else from that network. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.4.0/24 TCP/22, DENY 10.0.9.0/24->10.0.4.0/24 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.9.0/24 TCP/22, DENY 10.0.4.0/24->10.0.9.0/24 ANY/any] |
| H2-T2-05#3 | tek_hizmete_izin | YANLIS_KURAL | Personelin ofis ağındaki cihazlar BT yönetim ağından 22 numaralı TCP portlarına gelen bağlantıları kabul etsin, o ağdan gelen diğer tüm trafiği reddetsin. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.4.0/24 TCP/22, DENY 10.0.9.0/24->10.0.4.0/24 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.9.0/24 TCP/22, DENY 10.0.4.0/24->10.0.9.0/24 ANY/any] |
| H2-T2-06#1 | tek_hizmete_izin | YANLIS_KURAL | Let's make the guest Wi-Fi's access to mail_server HTTPS only. | kesişen kuralların sırası yanlış: ALLOW 10.0.3.0/24->10.0.1.30/32 TCP/443 ile DENY 10.0.3.0/24->10.0.1.30/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| H2-T2-06#2 | tek_hizmete_izin | YANLIS_KURAL | Permit the guest Wi-Fi network to reach the company email server only on TCP destination port 443. | kurallar farklı: beklenen [ALLOW 10.0.3.0/24->10.0.1.30/32 TCP/443, DENY 10.0.3.0/24->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.1.30/32 TCP/443] |
| H2-T2-07#1 | tek_hizmete_izin | YANLIS_KURAL | Let file_server reach web_server over plain HTTP only. | kurallar farklı: beklenen [ALLOW 10.0.1.20/32->10.0.1.10/32 TCP/80, DENY 10.0.1.20/32->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.1.20/32->10.0.1.10/32 TCP/80] |
| H2-T2-07#2 | tek_hizmete_izin | YANLIS_KURAL | For traffic from the internal file sharing server to the public website server, allow unencrypted HTTP and deny everything else. | kurallar farklı: beklenen [ALLOW 10.0.1.20/32->10.0.1.10/32 TCP/80, DENY 10.0.1.20/32->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.1.20/32->10.0.1.10/32 TCP/80] |
| H2-T2-07#3 | tek_hizmete_izin | CEVIRILEMEDI | Kurum içi dosya paylaşım sunucusundan şirketin herkese açık web sunucusuna giden trafikte şifresiz HTTP’ye izin verin, geri kalan her şeyi engelleyin. | Niyet 2 denemede kurala çevrilemedi. Son hata (PROVIDER_ERROR): ollama sağlayıcısına ulaşılamıyor (http://localhost:11434/api/chat, 300012 ms): request timed out |
| H2-T2-08#1 | tek_hizmete_izin | YANLIS_KURAL | Can we make it HTTPS only from staff_net to the controller? | kesişen kuralların sırası yanlış: ALLOW 10.0.4.0/24->10.0.0.254/32 TCP/443 ile DENY 10.0.4.0/24->10.0.0.254/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| H2-T2-08#2 | tek_hizmete_izin | YANLIS_KURAL | Restrict the employee office network's access to the SDN controller to HTTPS alone. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.0.254/32 TCP/443, DENY 10.0.4.0/24->10.0.0.254/32 ANY/any], gelen [DENY 10.0.4.0/24->10.0.0.254/32 TCP/443] |
| H2-B1-04#2 | belirsiz_niyet | YANLIS_DURUM | Prevent the office network from accessing services on web_server that pose a security risk. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-04#3 | belirsiz_niyet | YANLIS_DURUM | Ofis ağından web_server üzerindeki güvenlik riski taşıyan hizmetlere erişimi engelleyin. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-05#2 | belirsiz_niyet | YANLIS_DURUM | Please update the access policy for SSH connections from staff_net to the internal file sharing server. | belirsiz beklenirken 2 kural üretildi |
| H2-B1-05#3 | belirsiz_niyet | YANLIS_DURUM | staff_net ağından kurum içi dosya paylaşım sunucusuna yapılan SSH bağlantıları için erişim politikasını günceller misiniz? | belirsiz beklenirken 2 kural üretildi |
| H2-B1-06#1 | belirsiz_niyet | YANLIS_DURUM | Block a few of the PCs on lab_net from using RDP on db_server. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-06#3 | belirsiz_niyet | YANLIS_DURUM | Öğrenci laboratuvarı ağındaki bilgisayarların bir kısmının db_server sunucusuna uzak masaüstüyle bağlanmasını engelleyin. | belirsiz beklenirken 1 kural üretildi |
