# Ryu rest_firewall Deneme Notları

**Proje:** IntentACL (BM495 Bitirme Projesi)
**Tarih:** 30.11.2026
**Hazırlayan:** İsa Emir YÜKSEL, Kutay YAŞAR
**İlgili belgeler:** SRS 1.0, SDD 1.0 (Bölüm 7.2: açık karar "Ryu / OS-Ken")

## 1. Amaç

SDD 7.2'de gerçekleştirmenin ilk haftasına bırakılan açık kararı netleştirmek:

- Ryu ile OS-Ken arasında seçim yapmak.
- `rest_firewall` uygulamasının IntentACL ara temsilini karşılayıp karşılamadığını elle (curl ile) doğrulamak.
- Ryu bağdaştırıcısının (YB-12) göndereceği istekleri ve alacağı yanıtları belirlemek.

**Sonuç:** Ryu 4.34 + `rest_firewall`, Python 3.9 sanal ortamında çalışıyor. SRS 3.1'deki örnek kurallar ağa uygulandı ve kabul senaryosunun 4. adımı (SRS 3.3) elle doğrulandı. OS-Ken kullanılmayacak (bkz. 3.2).

## 2. Ortam

| Bileşen | Sürüm / Ayar |
|---|---|
| Ana makine | Windows 11 x64 |
| Sanal makine yazılımı | VirtualBox 7 |
| Sanal makine | Ubuntu 22.04 LTS Desktop; 4 vCPU, 8 GB RAM, 50 GB disk |
| Mininet | Ubuntu deposundan (`apt install mininet`) |
| Open vSwitch | Ubuntu deposundan (`apt install openvswitch-switch`) |
| Ryu için Python | 3.9 (deadsnakes PPA), ayrı sanal ortam: `~/ryu-env` |
| Ryu | 4.34 |
| Sabitlenen paketler | `setuptools==67.6.1`, `eventlet==0.30.2` |
| OpenFlow | 1.3 (Ryu varsayılan dinleme portu 6653) |

### 2.1. Ryu kurulumu (çalışan adımlar)

```bash
sudo add-apt-repository -y ppa:deadsnakes/ppa
sudo apt update
sudo apt install -y python3.9 python3.9-venv python3.9-dev

python3.9 -m venv ~/ryu-env
source ~/ryu-env/bin/activate
pip install --upgrade pip
pip install setuptools==67.6.1 wheel pbr
pip install ryu --no-build-isolation
pip install eventlet==0.30.2
ryu-manager --version
```

## 3. Karşılaşılan sorunlar ve çözümleri

### 3.1. Python 3.10'da eventlet hatası

- **Belirti:** `TypeError: cannot set 'is_timeout' attribute of immutable type 'TimeoutError'`
- **Neden:** Ryu, eventlet'teki `ALREADY_HANDLED` sabitini içe aktarıyor. Bu sabit yalnızca eventlet 0.30.2 ve öncesinde var. Ama eventlet 0.30.2, Python 3.10 ve sonrasında içe aktarılırken bu hatayı veriyor. Python 3.10+ üzerinde Ryu ile değiştirilmeden çalışan bir eventlet sürümü yok.
- **Çözüm:** Ryu, Python 3.9 sanal ortamında çalıştırıldı.

### 3.2. OS-Ken'de rest_firewall yok

OS-Ken'in 2.11, 3.0, 4.0 ve 5.0 sürümleri incelendi. Hiçbirinde `rest_firewall` uygulaması bulunmuyor. 5.0'da hazır uygulamaların tamamı kaldırılmış. Bu nedenle OS-Ken'e geçmek, `rest_firewall`'u projeye taşımayı gerektirirdi. **Karar: Ryu 4.34 kullanılacak.**

### 3.3. Başlangıçta tüm trafik engelleniyor

- Anahtar Ryu'ya bağlandığında (`Join as firewall`) `rest_firewall`, öncelik 65535'te eylemi olmayan, yani her şeyi düşüren bir akış ekliyor ("firewall stopped" durumu). Yalnızca ARP geçiyor (öncelik 65534).
- `PUT /firewall/module/enable/all` bu akışı siliyor. Ancak öncelik 0'daki kayıt akışı, eşleşmeyen paketleri denetleyiciye gönderiyor; denetleyici de bunları düşürüp kaydediyor. **Varsayılan davranış "reddet".**
- SRS 1.1.8'deki varsayılan "izin ver" politikası için ayrı bir kural eklemek gerekiyor (bkz. 3.4).

### 3.4. Öncelik 0 ve boş eşleşme kabul edilmiyor

- Kullanıcı kuralları için geçerli öncelik aralığı **1–65533**. Öncelik 0 kayıt akışına ayrılmış.
- Hiçbir eşleşme alanı olmayan kural reddediliyor (`Unknown nw_proto: None`).
- Çalışan varsayılan "izin ver" kuralı:

```json
{"priority": "1", "dl_type": "IPv4", "actions": "ALLOW"}
```

### 3.5. Başarısız istek de rule_id harcıyor

`rest_firewall`, kural numarası sayacını kuralı doğrulamadan önce artırıyor. Reddedilen bir istek de bir numara tüketiyor. Bu denemede reddedilen ilk istek 1 numarayı harcadığı için kurallar 2, 3 ve 4 numaralarını aldı.

## 4. Test topolojisi

`intentacl_topo.py` dosyası, tek bir OVS anahtarından (s1) oluşuyor; anahtar OpenFlow 1.3 ile 127.0.0.1:6653'e bağlanıyor.

| Host | IP | Ağ envanteri karşılığı |
|---|---|---|
| guest1 | 10.0.3.15 | Misafir ağı (10.0.3.0/24) |
| guest2 | 10.0.3.16 | Misafir ağı (10.0.3.0/24) |
| web | 10.0.1.10 | Web sunucusu (HTTP: 80 ve 443) |
| acct | 10.0.2.10 | Muhasebe sunucusu |
| mgmt | 10.0.9.10 | Yönetim ağı (10.0.9.0/24) |

Topolojide yönlendirici yok; bütün hostlara /16 maske verildi ve hepsi aynı L2 ağında. ACL kuralları /24 ve /32 öneklerle doğru eşleşiyor. Web sunucusunun 443 portunda TLS yok; amaç yalnızca port erişimini test etmek.

## 5. Çalıştırma sırası

| Adım | Terminal | Komut |
|---|---|---|
| 1 | Ryu | `source ~/ryu-env/bin/activate && ryu-manager ryu.app.rest_firewall` |
| 2 | Mininet | `sudo python3 intentacl_topo.py` |
| 3 | curl | `curl -X PUT http://localhost:8080/firewall/module/enable/all` |
| 4 | curl | `curl -X POST -d '{"priority":"1","dl_type":"IPv4","actions":"ALLOW"}' http://localhost:8080/firewall/rules/all` |
| 5 | curl | 443 izin kuralı (bkz. 6.1) |
| 6 | curl | Ret kuralı (bkz. 6.1) |
| 7 | Mininet | Kabul testleri (bkz. 7) |

Kapatırken önce Mininet'te `exit`, ardından Ryu'da Ctrl+C, sonra `sudo mn -c`.

**Not:** Ryu yeniden başlatıldığında tüm kurallar ve rule_id sayacı sıfırlanıyor. 3. ve 4. adımların her seferinde tekrarlanması gerekiyor.

## 6. rest_firewall API davranışı (YB-12 için başvuru)

### 6.1. Gönderilen kurallar (SRS 3.1 örneği)

```bash
# 443 izin
curl -X POST -d '{"priority":"1100","nw_src":"10.0.3.0/24","nw_dst":"10.0.1.10/32","nw_proto":"TCP","tp_dst":"443","actions":"ALLOW"}' \
  http://localhost:8080/firewall/rules/all

# Geri kalan her şeyi reddet
curl -X POST -d '{"priority":"1000","nw_src":"10.0.3.0/24","nw_dst":"10.0.1.10/32","actions":"DENY"}' \
  http://localhost:8080/firewall/rules/all
```

### 6.2. Uç noktalar ve yanıtlar

| İşlem | İstek | Başarılı yanıt (HTTP 200) |
|---|---|---|
| Modülü aç | `PUT /firewall/module/enable/{switch}` | `[{"switch_id": "...", "command_result": {"result": "success", "details": "firewall running."}}]` |
| Kural ekle | `POST /firewall/rules/{switch}` | `[{"switch_id": "...", "command_result": [{"result": "success", "details": "Rule added. : rule_id=3"}]}]` |
| Kural sil | `DELETE /firewall/rules/{switch}`, gövde: `{"rule_id": "4"}` | `"details": "Rule deleted. : ruleID=4"` |
| Kuralları listele | `GET /firewall/rules/{switch}` | Bkz. 6.3 |

`{switch}` yerine `all` ya da anahtar kimliği (ör. `0000000000000001`) yazılabiliyor.

### 6.3. Listeleme çıktısı (gerçek çıktı)

```json
[{"switch_id": "0000000000000001", "access_control_list": [{"rules": [
  {"rule_id": 2, "priority": 1, "dl_type": "IPv4", "actions": "ALLOW"},
  {"rule_id": 3, "priority": 1100, "dl_type": "IPv4", "nw_src": "10.0.3.0/255.255.255.0", "nw_dst": "10.0.1.10", "nw_proto": "TCP", "tp_dst": 443, "actions": "ALLOW"},
  {"rule_id": 4, "priority": 1000, "dl_type": "IPv4", "nw_src": "10.0.3.0/255.255.255.0", "nw_dst": "10.0.1.10", "actions": "DENY"}
]}]}]
```

### 6.4. Hata yanıtları

- **Geçersiz kural:** HTTP **400** dönüyor ve gövde **JSON değil, düz metin** (ör. `Invalid priority value. Set [1-65533]`, `Unknown nw_proto: None`, `no dl_type was specified`).
- **Olmayan kuralı silme:** HTTP **200** dönüyor ama `"result": "failure"`, `"details": "Rule is not exist. : ruleID=N"`. Yani HTTP durum kodu tek başına yeterli değil; `result` alanı da denetlenmeli.
- **Birden fazla anahtar:** `all` ile gönderilen bir kural anahtarlara sırayla ekleniyor. Bir anahtarda hata çıkarsa önceki anahtarlara eklenmiş kural geri alınmıyor.

### 6.5. Bağdaştırıcının uyması gereken kurallar

1. Her kurala `"dl_type": "IPv4"` eklenmeli. Kaynağı ve hedefi "any" olan kurallar bu alan olmadan reddediliyor.
2. `rule_id` tahmin edilmemeli; yanıttaki `details` metninden (`rule_id=N`) okunmalı.
3. Ryu'dan okunan adresler CIDR biçimine çevrilmeli: `10.0.3.0/255.255.255.0` → `10.0.3.0/24`, `10.0.1.10` → `10.0.1.10/32`. `tp_dst` sayı olarak geliyor.
4. Sapma denetimi (FR-35) kuralları rule_id'ye göre değil, içeriğe göre eşleştirmeli; çünkü Ryu yeniden başlayınca ID'ler değişiyor.
5. `denetleyici_kurali` tablosunda kimlik `switch_id` + `rule_id` olarak saklanmalı; her anahtarın sayacı ayrı.
6. `DELETE` ile `"rule_id": "all"` hiçbir zaman gönderilmemeli. Bu, öncelik 1'deki varsayılan izin kuralını da siler ve ağdaki tüm trafiği keser.
7. `tp_dst` yalnızca **tek bir port** kabul ediyor (kodda tamsayıya çevriliyor); aralık desteklenmiyor. "8000-8080" gibi bir aralık bağdaştırıcıda port başına bir kurala bölünmeli. Doğrulayıcı en fazla 256 portluk aralığa izin veriyor ve bölünme için uyarı veriyor.
8. Ret kurallarına takılan paketler (kayıt açıkken) denetleyiciye gidip kaydediliyor. Bu kayıtlar uygulama sonrası doğrulamada (FR-37–FR-39) kullanılabilir.

## 7. Test sonuçları

| # | Test (Mininet) | Beklenen | Gözlenen |
|---|---|---|---|
| 1 | `pingall` (anahtar bağlandıktan sonra) | %100 kayıp | %100 kayıp |
| 2 | `pingall` (modül açıldıktan sonra) | %100 kayıp | %100 kayıp |
| 3 | `pingall` (öncelik 1 izin kuralından sonra) | %0 kayıp | %0 kayıp |
| 4 | `guest1 curl … http://10.0.1.10:443` | `200` | |
| 5 | `guest1 curl … http://10.0.1.10:80` | `000` (engellendi) | |
| 6 | `guest1 ping -c 2 10.0.1.10` | %100 kayıp | |
| 7 | `mgmt ping -c 2 10.0.1.10` | %0 kayıp | |
| 8 | Ret kuralı (rule_id=4) silindikten sonra `guest1 curl … :80` | `200` | |
| 9 | Ret kuralı silindikten sonra `guest1 ping -c 2 10.0.1.10` | %0 kayıp | |

## 8. SRS/SDD'ye yansıtılacak değişiklikler

| Belge | Bölüm | Değişiklik |
|---|---|---|
| SDD | 7.2 | Açık karar kapatıldı: Ryu 4.34, Python 3.9, eventlet 0.30.2. OS-Ken'de rest_firewall bulunmadığından tercih edilmedi. |
| SDD | TK-11 | "Öncelik 0 ile izin kuralı" yerine: bağdaştırıcı modülü etkinleştirir ve **öncelik 1** ile `dl_type=IPv4` izin kuralı ekler. IntentACL kuralları **2–65533** aralığındadır. |
| SDD | 5.4 (YB-08) | Öncelik denetimi 1–65533 yerine **2–65533**. |
| SDD | Çizelge 4.5 | Öncelik satırı 2–65533 olarak güncellenmeli. `dl_type → her zaman IPv4` satırı eklenmeli. Ryu'dan okunan adreslerin CIDR'e çevrilmesi belirtilmeli. |
| SDD | Çizelge 4.2 | Yeni hata durumu: "Ryu yeniden başladı (kurallar silindi)" → bağdaştırıcı modülü yeniden etkinleştirir ve aktif kuralları yeniden yükler. |
| SDD | 5.5 (YB-09) | Öncelik 1'deki varsayılan izin kuralı çakışma denetiminden hariç tutulmalı ya da varsayılan politika olarak ayrı ele alınmalı. Aksi halde her ret kuralı onunla genelleme ilişkisi üretir. |
| SDD | 5.8 (veri modeli) | `denetleyici_kurali` tablosuna `switch_id` alanı eklenmeli. |
| SDD | 5.5 | Örnekteki aralık hatalı: 10.0.3.0/24 → **[167772928, 167773183]** olmalı (yazılan değer 10.0.7.0/24'e ait). Gereksizlik iyileştirmesi ve "any" protokolünün tanımı eklenmeli (bkz. README, "Çakışma denetleyicisi: SDD 5.5'e göre farklar"). |
| SDD | Ek A | Şema eklendi: `backend/src/main/resources/schema/ara-temsil-v1.schema.json`. LLM yanıtı bir zarftır: `durum` (tamam/belirsiz), `soru`, `kurallar`. Kaynak, hedef ve hedef_port alanlarında envanter adları kullanılır (TK-06). |
| SDD | 5.4 | "Denetleyici yeteneklerine uygunluk" denetimi: Ryu tek port desteklediği için port aralığı en fazla 256 port; aralıklar bağdaştırıcıda bölünür. |
| SRS | Çizelge 2.9 | Doğrudan çelişki tanımı: "aynı öncelikte, eşleşme alanları **kesişen** ve eylemleri farklı iki kural" (SDD algoritmasıyla uyumlu hale getirilmeli). |
| SRS | SW-06, 2.4 | "ORM katmanı (ör. PostgreSQL)" ifadesi düzeltilmeli. Veritabanı SDD ile uyumlu olarak PostgreSQL olmalı. |
| SRS | 1.1.6 | İşletim ortamına Ubuntu 22.04 ve Python 3.9 (Ryu) eklenmeli. |

## 9. Sonraki adımlar

- [ ] Ryu bağdaştırıcısı (YB-12): bu belgedeki istek ve yanıt biçimlerine göre ekleme, silme ve listeleme.
- [ ] Bağdaştırıcı için entegrasyon testi: 6.1'deki iki kuralı Java'dan uygulayıp 7. bölümdeki testleri tekrarlamak.
- [ ] Ryu kurulumunu Docker'a taşımak (Python 3.9 tabanlı imaj) ve README'ye eklemek.
- [ ] SDD 1.1 ve SRS 1.1 revizyonu (8. bölümdeki değişiklikler).
