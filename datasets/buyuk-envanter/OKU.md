# Büyük envanterle çeviri doğruluğu

OpenAI GPT via Codex, 2026-12-21

Amaç, şirket ölçeğinde bir envanterin yerel modelin çeviri doğruluğunu nasıl etkilediğini ölçmek.
Karşılaştırmada yalnızca modele verilen envanter değişir. `ceviri`, `sinama` ve `sinama2`
kümelerindeki 180 vakanın 440 cümlesi ve beklenen çıktıları aynen kullanılır.

Özgün 18 nesneye 5 alt ağ, 15 host ve 20 hizmet eklendi. Toplam 58 nesnenin
10'u alt ağ, 21'i host, 27'si hizmettir. Yeni host adreslerinin tümü
`agent/buyuk_topoloji_verisi.py` dosyasından gelir. Envanterdeki /24 ağlar
Mininet'in /16 adres planı içindeki kural kapsamlarını gösterir.

## Çakışma denetimi

Cümleleri beklenen kurallarla ve 31 `belirsiz` vakayı üretim ipuçlarıyla karşılaştırdık.
14 `bilinmeyen_ad` vakasında geçen adları ve eş anlamlılarını yeni ad ve açıklamalardan
çıkardık. İnsan kaynakları (`segment_06`), yazılım geliştirme (`segment_08`) ve
yedekleme sunucusu (`dc_node_10`) için yalnızca topolojideki konumu kullandık.
Böylece `hr_net`, `dev_net` ve `backup_server` istemde tanımlanmıyor.
`dns` hizmeti ile `resolver_host` ayrı tutuldu. “Plain HTTP” için ikinci bir port eklenmedi.

Depo kökünde `python datasets/buyuk-envanter/kontrol.py` komutu özgün kayıtları,
adresleri, hizmetleri, topoloji eşleşmelerini ve sözcük çakışmalarını denetler.
Bu denetim modeli çalıştırmaz ve anlam eşleşmesini tek başına garanti etmez.

## Yeni nesneler

| Ad | Tür | Değer | İstemdeki açıklama |
|---|---|---|---|
| `segment_06` | alt_ag | `10.0.6.0/24` | campus segment 06 on switch s4 |
| `finance_net` | alt_ag | `10.0.7.0/24` | finance network |
| `segment_08` | alt_ag | `10.0.8.0/24` | campus segment 08 on switch s9 |
| `bms_net` | alt_ag | `10.0.10.0/24` | building automation network |
| `dc_net` | alt_ag | `10.0.20.0/24` | data center network |
| `proxy_host` | host | `10.0.1.40` | outbound proxy |
| `resolver_host` | host | `10.0.1.53` | internal recursive resolver |
| `segment_06_pc_1` | host | `10.0.6.11` | segment 06 workstation 1 |
| `segment_06_pc_2` | host | `10.0.6.12` | segment 06 workstation 2 |
| `finance_pc_1` | host | `10.0.7.11` | finance workstation 1 |
| `finance_pc_2` | host | `10.0.7.12` | finance workstation 2 |
| `segment_08_pc_1` | host | `10.0.8.11` | segment 08 workstation 1 |
| `segment_08_pc_2` | host | `10.0.8.12` | segment 08 workstation 2 |
| `bms_unit_1` | host | `10.0.10.11` | building automation unit 1 |
| `bms_unit_2` | host | `10.0.10.12` | building automation unit 2 |
| `dc_node_10` | host | `10.0.20.10` | data center node 10 on switch s8 |
| `monitor_host` | host | `10.0.20.20` | infrastructure monitoring host |
| `directory_host` | host | `10.0.20.30` | LDAP directory host |
| `git_host` | host | `10.0.20.40` | Git source code repository |
| `ci_host` | host | `10.0.20.50` | continuous integration runner |
| `ldap` | hizmet | `tcp/389` | directory queries (LDAP) |
| `ntp` | hizmet | `udp/123` | clock synchronization (NTP) |
| `snmp` | hizmet | `udp/161` | equipment polling (SNMP) |
| `syslog` | hizmet | `udp/514` | system log forwarding (Syslog) |
| `ftp` | hizmet | `tcp/21` | transfer control channel (FTP) |
| `imap` | hizmet | `tcp/143` | message retrieval (IMAP) |
| `postgres` | hizmet | `tcp/5432` | PostgreSQL client connections |
| `smb` | hizmet | `tcp/445` | shared resource access (SMB) |
| `kerberos` | hizmet | `tcp/88` | Kerberos authentication |
| `radius` | hizmet | `udp/1812` | network authentication (RADIUS) |
| `mqtt` | hizmet | `tcp/1883` | telemetry messaging (MQTT) |
| `amqp` | hizmet | `tcp/5672` | message queuing (AMQP) |
| `sip` | hizmet | `udp/5060` | voice call signaling (SIP) |
| `tftp` | hizmet | `udp/69` | boot image transfer (TFTP) |
| `bgp` | hizmet | `tcp/179` | route exchange (BGP) |
| `rsync` | hizmet | `tcp/873` | data synchronization (rsync) |
| `netflow` | hizmet | `udp/2055` | traffic flow export (NetFlow) |
| `redis` | hizmet | `tcp/6379` | Redis cache access |
| `coap` | hizmet | `udp/5683` | sensor communication (CoAP) |
| `bacnet` | hizmet | `udp/47808` | building automation traffic (BACnet/IP) |

## Sonuç (21.12.2026): envanter büyüyünce çeviri

İkinci sınama kümesinin 120 cümlesi aynı istemle (v10) iki kez çevrildi: biri özgün 18 nesnelik envanterle,
biri bu 58 nesnelik envanterle. Cümleler ve beklenen çıktılar aynı; değişen tek şey istemdeki envanter
listesi (istem ortanca 2.282 tokendan 2.839 tokena uzadı).

| | 18 nesne | 58 nesne | Düzelen / bozulan | McNemar |
|---|---:|---:|---:|---:|
| qwen2.5:7b-instruct | %70,8 | %64,2 | 4 / 12 | p = 0,08 |
| llama3.1:8b | %70,8 | %72,5 | 10 / 8 | p = 0,81 |

qwen'de düşüş anlamlılık sınırında; llama'da fark yok. qwen'in büyük envanterde bozulan cümlelerinden
örnekler:

- Yeni ad karıştı: "muhasebe sunucusu" yerine yeni eklenen `finance_net` seçildi (H2-T4-01 #3).
- Hedef genelleşti: tek bir sunucu yerine `any` yazıldı (H2-T1-01 #2, H2-T6-02 #2).
- Ekleme silme sanıldı: iki engelleme isteğinde model `"islem":"sil"` yazdı; sistem "ağda böyle bir kural
  yok" diye sordu (H2-T3-01 #1, H2-T3-02 #2).

Hiçbiri sessizce yanlış kurala dönüşmedi: ya soru soruldu ya da yanlış kural uzman onayına düştü. Ama
envanter yüzlerce nesneye çıkarsa küçük modellerde doğruluğun düşmesi beklenmelidir. Böyle bir ağda istem
yalnızca istekle ilgili envanter nesnelerini içerecek biçimde daraltılabilir; bu yapılmadı.

Raporlar `sonuclar/` altında.
