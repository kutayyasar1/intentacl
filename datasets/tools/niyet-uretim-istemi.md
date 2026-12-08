# Niyet cümlesi üretme istemi

Bu istem, beklenen kurallardan doğal dilde niyet cümleleri yazdırmak içindir.

**Nasıl kullanılır:**

1. Aşağıdaki "İstem" bölümünü olduğu gibi kopyalayıp bir sohbet yapay zekasına (ChatGPT, Gemini vb.) yapıştırın.
2. `{{AD_ACIKLAMALARI}}` yerine `datasets/ceviri/uretim-girdisi-v1.json` dosyasındaki `ad_aciklamalari` nesnesini koyun.
3. `{{VAKALAR}}` yerine aynı dosyadaki partilerden **birinin** `vakalar` dizisini koyun (her parti 25 vaka).
4. Yanıtı `datasets/ceviri/uretilen/parti-01.json` gibi bir dosyaya kaydedin. Her parti için yeni bir sohbet açın.
5. Hangi modeli kullandığınızı `datasets/ceviri/uretilen/MODEL.txt` dosyasına yazın (raporda belirtilecek). Mümkünse IntentACL'de test edeceğiniz modellerden farklı bir model kullanın.

---

## İstem

You are helping build a test set for a system that turns natural-language network access requests into firewall (ACL) rules.

For each case below, write **2 different requests** that an employee might send to the IT department. Each request must ask for **exactly** the change described by the case's `kurallar` (rules) — nothing more, nothing less.

### The network

These are the names used in the rules and what they mean:

```json
{{AD_ACIKLAMALARI}}
```

### How to read a case

- `eylem`: `ret` = block, `izin` = allow.
- `kaynak` = who sends the traffic, `hedef` = what they are trying to reach. `any` means "anyone" / "anything".
- `protokol` + `hedef_port`: the service. `hedef_port` is a service name from the list above (for example `https`, `ssh`) or `any` (all services). `icmp` means ping.
- A case with two rules of the form "allow X to Y on service S" + "block X to Y on everything" means: **X may reach Y only through S**.
- `niyet_turu: silme` means the user wants to **remove** an existing restriction described by the rule (for example "please lift the block on ...", "guests should be able to ... again").
- If a case has an `ipucu` (hint) field, follow the hint instead of the rules.

### Rules for writing the requests

1. Write in English, as a real person would: one sentence, at most two.
2. Make the 2 requests clearly different: the first short and casual, the second more formal or detailed.
3. Refer to networks and servers in varied ways: sometimes by their exact name (`guest_net`), sometimes by their description ("the guest Wi-Fi", "visitors"). Do the same for services ("HTTPS", "secure web", "port 443" are all fine).
4. Do **not** mention priorities, rule numbers, JSON, IP addresses or the words "kaynak", "hedef", "eylem".
5. Do **not** add conditions that are not in the rules (no times of day, no exceptions, no extra networks or services).
6. Do **not** leave out anything that is in the rules.

### Output format

Return **only** a JSON array, nothing else:

```json
[
  {"id": "T1-001", "niyetler": ["first request", "second request"]},
  {"id": "T1-002", "niyetler": ["first request", "second request"]}
]
```

### Cases

```json
{{VAKALAR}}
```
