"""Dördüncü sınama kümesini model çalıştırmadan denetler. --incele ile dökümü yazdırır."""

import argparse
from collections import Counter
from ipaddress import ip_network
from itertools import combinations
import json
from pathlib import Path
import re
import sys


ROOT = Path(__file__).resolve().parent
EXPECTED = Path("ceviri/beklenen-v1.json")
BATCH = Path("ceviri/uretilen/parti-01.json")
COUNTS = {
    "tam_engelleme": 3,
    "tek_hizmete_izin": 8,
    "hizmet_engelleme": 5,
    "iki_yonlu_engelleme": 4,
    "herkese_hizmet_engelleme": 3,
    "icmp_engelleme": 3,
    "silme": 6,
    "belirsiz_niyet": 5,
    "bilinmeyen_ad": 3,
}
AMBIGUOUS = {"belirsiz_niyet", "bilinmeyen_ad"}
CASE_KEYS = {"id", "kalip", "niyet_turu", "beklenen", "aktif_kurallar"}
RULE_KEYS = {"oncelik", "eylem", "kaynak", "hedef", "protokol", "hedef_port", "gerekce"}
ENDPOINTS = ("kaynak", "hedef")
SERVICE = ("protokol", "hedef_port")
OLDER = ("", "sinama", "sinama2", "sinama3-silme")
# Son vaka cihazı yalnızca tarif ediyor. Tarifleri --incele ile gözden geçirin.
UNKNOWN_NAMES = {"H4-B2-01": {"sensor_net"}, "H4-B2-02": {"render_server"}, "H4-B2-03": set()}


def check(condition, message):
    if not condition:
        raise ValueError(message)


def load(path):
    return json.loads(path.read_text(encoding="utf-8"))


def nonempty(value):
    return isinstance(value, str) and bool(value.strip())


def identifiers(value):
    return set(re.findall(r"\b[a-z0-9]+(?:_[a-z0-9]+)+\b", value.casefold()))


def normalize(sentence):
    return " ".join(sentence.casefold().split()).rstrip(".?!")


def signatures(case):
    # İki yönü de, izin ve genel ret kurallarını da ayrı ayrı karşılaştır.
    pattern = "silme" if case["niyet_turu"] == "silme" else case["kalip"]
    for rule in case["beklenen"].get("kurallar", []):
        yield (pattern, *(rule[k] for k in ENDPOINTS + SERVICE))


def earlier_cases():
    cases, sentences = [], {}
    for folder in OLDER:
        directory = ROOT.parent / folder
        cases.extend(load(directory / EXPECTED)["vakalar"])
        for path in (directory / BATCH.parent).glob("*.json"):
            for entry in load(path):
                for sentence in entry["niyetler"]:
                    sentences[normalize(sentence)] = entry["id"]
    previous = {sig: c["id"] for c in cases for sig in signatures(c)}
    # H3'te bu dört istek somut bir hedef tarif eder ama aktif listede
    # karşılığı olmadığı için beklenen yanıtta kural bulunmaz.
    previous.update({
        ("silme", "guest_net", "file_server", "tcp", "ssh"): "H3-Y-01",
        ("silme", "staff_net", "lab_net", "tcp", "rdp"): "H3-Y-02",
        ("silme", "lab_net", "db_server", "tcp", "mysql"): "H3-Y-03",
        ("silme", "guest_net", "mgmt_net", "icmp", "any"): "H3-Y-04",
    })
    return len(cases), previous, sentences


def check_rule(rule, addresses, services, deletion=False):
    keys = RULE_KEYS | ({"islem"} if deletion else set())
    check(rule.keys() == keys, f"Kural alanları farklı: {keys ^ rule.keys()}")
    if deletion:
        check(rule["islem"] == "sil", "Silme işlemi eksik")
    check(type(rule["oncelik"]) is int and 1000 <= rule["oncelik"] <= 1300, "Geçersiz öncelik")
    check(rule["eylem"] in {"izin", "ret"} and nonempty(rule["gerekce"]), "Eylem veya gerekçe hatalı")
    for key in ENDPOINTS:
        check(rule[key] in addresses, f"Bilinmeyen {key}: {rule[key]}")
    proto, port = rule["protokol"], rule["hedef_port"]
    if proto in {"any", "icmp"}:
        check(port == "any", f"{proto} için port any olmalı")
    else:
        check(port in services and services[port] == proto, f"Geçersiz hizmet: {proto}/{port}")


def check_policy(rules, addresses, protected):
    # server_net içindeki tekil sunucuları ve any kapsamını da hesaba kat.
    for rule in rules:
        if rule["eylem"] == "ret":
            for flow in protected:
                overlap = all(addresses[rule[k]].overlaps(addresses[flow[k]]) for k in ENDPOINTS)
                matches = all(rule[k] in {"any", flow[k]} for k in SERVICE)
                check(not (overlap and matches), f"Korunan akışla kesişme: {flow['ad']}")

    for high, low in combinations(sorted(rules, key=lambda r: -r["oncelik"]), 2):
        if high["oncelik"] == low["oncelik"]:
            overlap = all(addresses[low[k]].overlaps(addresses[high[k]]) for k in ENDPOINTS)
            compatible = all(high[k] == low[k] or "any" in (high[k], low[k]) for k in SERVICE)
            check(not (overlap and compatible), "Eşit öncelikli kurallar kesişiyor")
        covers = all(addresses[low[k]].subnet_of(addresses[high[k]]) for k in ENDPOINTS)
        matches = all(high[k] in {"any", low[k]} for k in SERVICE)
        check(not (covers and matches), f"Gölgelenen kural: {low}")


def check_pattern(pattern, rules, active):
    if pattern == "silme":
        check(1 <= len(rules) <= 2 and 2 <= len(active) <= 4, "Silme için kural sayısı yanlış")
        for rule in rules:
            target = {k: v for k, v in rule.items() if k != "islem"}
            check(active.count(target) == 1, "Silinecek kural tek bir aktif kuralla birebir eşleşmeli")
            same_pair = [r for r in active if all(r[k] == target[k] for k in ENDPOINTS)]
            check(len(same_pair) >= 2, "Aynı yönde başka bir aktif kural gerekli")
        return

    pair = pattern in {"tek_hizmete_izin", "iki_yonlu_engelleme"}
    check(len(rules) == (2 if pair else 1), "Kural sayısı yanlış")
    if pattern == "tek_hizmete_izin":
        rules = sorted(rules, key=lambda r: r["eylem"] != "izin")
    first = rules[0]
    src, dst = first["kaynak"], first["hedef"]
    check(src != dst and dst != "any", "Geçersiz uçlar")
    check((src == "any") == (pattern == "herkese_hizmet_engelleme"), "Yanlış kaynak kapsamı")
    proto = first["protokol"]
    if pattern == "tek_hizmete_izin":
        allow, deny = rules
        check(allow["oncelik"] > deny["oncelik"], "Hizmet izni genel retten önce gelmeli")
        check(allow["eylem"] == "izin" and deny["eylem"] == "ret", "İzin ve ret gerekli")
        check(all(allow[k] == deny[k] for k in ENDPOINTS), "İzin ve ret uçları farklı")
        check(proto in {"tcp", "udp"} and deny["protokol"] == "any", "Hizmet ve genel ret gerekli")
        return

    check(all(r["eylem"] == "ret" for r in rules), "Engelleme için ret gerekli")
    if pattern == "iki_yonlu_engelleme":
        reverse = rules[1]
        check((reverse["kaynak"], reverse["hedef"]) == (dst, src), "Ters yön eksik")
        check(proto == reverse["protokol"] == "any", "İki yön de tüm trafiği kapsamalı")
    elif pattern == "tam_engelleme":
        check(proto == "any", "Tam engelleme için any gerekli")
    elif pattern == "icmp_engelleme":
        check(proto == "icmp", "ICMP gerekli")
    else:
        check(proto in {"tcp", "udp"}, "Belirli bir hizmet gerekli")


def check_case(case, sentences, addresses, services, protected):
    pattern = case["kalip"]
    deletion = pattern == "silme"
    hint = deletion or pattern in AMBIGUOUS
    keys = CASE_KEYS | ({"uretim_ipucu"} if hint else set())
    check(case.keys() == keys, f"Vaka alanları farklı: {keys ^ case.keys()}")
    if hint:
        check(nonempty(case["uretim_ipucu"]), "Üretim ipucu eksik")
    check(case["niyet_turu"] == ("silme" if deletion else "ekleme"), "Niyet türü yanlış")
    active, expected = case["aktif_kurallar"], case["beklenen"]
    check(isinstance(active, list) and (deletion or not active), "Beklenmeyen aktif kurallar")
    known = addresses.keys() | services.keys()
    check((pattern == "bilinmeyen_ad") == (case["id"] in UNKNOWN_NAMES), "Envanter dışı vaka hatalı")
    unknown = UNKNOWN_NAMES.get(case["id"], set())
    check(identifiers(case.get("uretim_ipucu", "")) - known == unknown, "İpucunda ad hatası")
    for sentence in sentences:
        check(identifiers(sentence) - known == unknown, f"Cümlede beklenmeyen veya eksik ad: {sentence}")
    if pattern in AMBIGUOUS:
        check(expected == {"durum": "belirsiz", "soru": "(karşılaştırılmaz)"}, "Belirsiz yanıt hatalı")
        return

    check(expected.keys() == {"durum", "kurallar"} and expected["durum"] == "tamam",
          "Beklenen yanıt hatalı")
    rules = expected["kurallar"]
    check(isinstance(rules, list), "Kural dizisi gerekli")
    for rule in active:
        check_rule(rule, addresses, services)
    for rule in rules:
        check_rule(rule, addresses, services, deletion)
    check_pattern(pattern, rules, active)
    check_policy(active if deletion else rules, addresses, protected)


def validate():
    inventory = ROOT / "envanter.json"
    check(inventory.read_bytes() == (ROOT.parent / inventory.name).read_bytes(), "Envanter farklı")
    items = load(inventory)["nesneler"]
    check(len(items) == len({i["ad"] for i in items}) == 18, "Envanterde 18 farklı ad olmalı")
    addresses = {i["ad"]: ip_network(i["deger"]) for i in items if i["tur"] in {"host", "alt_ag"}}
    addresses["any"] = ip_network("0.0.0.0/0")
    services = {i["ad"]: i["deger"].split("/")[0] for i in items if i["tur"] == "hizmet"}
    protected = load(ROOT.parent / "korunan-akislar.json")["akislar"]
    old_count, previous, old_sentences = earlier_cases()
    data = load(ROOT / EXPECTED)
    check(data.keys() == {"surum", "tohum", "envanter", "aciklama", "vakalar"}, "Üst alanlar hatalı")
    check(data["surum"] == "1" and data["envanter"] == "datasets/sinama4/envanter.json"
          and type(data["tohum"]) is int, "Küme bilgileri hatalı")
    for term in ("2026-12-21", "OpenAI GPT via Codex", "sınama", "istem"):
        check(term in data["aciklama"], f"Açıklamada eksik: {term}")
    cases = data["vakalar"]
    counts = Counter(c["kalip"] for c in cases)
    check(counts == COUNTS, f"Kalıp dağılımı hatalı: {counts}")
    ids = [c["id"] for c in cases]
    check(len(set(ids)) == len(ids) and all(re.fullmatch(r"H4-(T[1-6]|S1|B[12])-\d{2}", i) for i in ids),
          "Vaka kimliği hatalı")
    check(list((ROOT / BATCH.parent).glob("*.json")) == [ROOT / BATCH], "Parti dosyaları hatalı")
    intents = {}
    seen = set()
    for entry in load(ROOT / BATCH):
        check(entry.keys() == {"id", "niyetler"}, "Parti alanları hatalı")
        key, sentences = entry["id"], entry["niyetler"]
        check(key not in intents, f"{key}: yinelenen parti kaydı")
        check(isinstance(sentences, list) and len(sentences) == 3 and all(map(nonempty, sentences)),
              f"{key}: üç dolu cümle gerekli")
        for sentence in sentences:
            normalized = normalize(sentence)
            check(normalized not in old_sentences, f"{key}: eski cümle ({old_sentences.get(normalized)})")
            check(normalized not in seen, f"{key}: yinelenen cümle")
            seen.add(normalized)
        intents[key] = sentences
    check(set(ids) == intents.keys(), f"Vaka ve parti farkı: {set(ids) ^ intents.keys()}")
    current = set()
    for case in cases:
        key = case["id"]
        try:
            check_case(case, intents[key], addresses, services, protected)
            for sig in signatures(case):
                check(sig not in previous, f"Eski vaka {previous.get(sig)} ile çakışma: {sig}")
                check(sig not in current, f"Yinelenen birleşim: {sig}")
                current.add(sig)
        except (ValueError, KeyError, TypeError) as exc:
            raise ValueError(f"{key}: {exc}") from exc
    deletions = [c["beklenen"]["kurallar"] for c in cases if c["kalip"] == "silme"]
    check(sum(len(group) == 2 for group in deletions) == 1, "Tek bir çift silme gerekli")
    deleted = [r for group in deletions for r in group]
    check({r["eylem"] for r in deleted} == {"izin", "ret"}, "İzin ve ret silmeleri gerekli")
    check(any(r["protokol"] == "any" for r in deleted), "Genel kural silme eksik")
    print(f"Geçti. {len(cases)} vaka, {len(counts)} kalıp, {len(seen)} cümle, "
          f"{len(current)} beklenen kural. {old_count} eski vakayla ortak birleşim yok. "
          f"{len(protected)} korunan akış denetlendi.")
    return cases, intents


def format_rules(rules):
    return " | ".join(
        f"{'sil ' if 'islem' in r else ''}{r['eylem']} {r['kaynak']} → {r['hedef']} "
        f"{r['protokol']}/{r['hedef_port']} @{r['oncelik']}" for r in rules
    )


def review(cases, intents):
    for case in cases:
        expected = case["beklenen"]
        summary = (format_rules(expected["kurallar"]) if "kurallar" in expected
                   else "belirsiz — " + case["uretim_ipucu"])
        print(f"\n{case['id']} {case['kalip']} | {summary}")
        if case["aktif_kurallar"]:
            print("Aktif | " + format_rules(case["aktif_kurallar"]))
        for n, sentence in enumerate(intents[case["id"]], 1):
            print(f"{n}. {sentence}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--incele", action="store_true", help="Beklenen ve aktif kuralları, cümleleri yazdır")
    args = parser.parse_args()
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    try:
        result = validate()
    except (OSError, ValueError, KeyError, TypeError, AttributeError) as error:
        sys.exit(f"Hata: {error}")
    if args.incele:
        review(*result)
