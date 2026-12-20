"""Sınama kümesini model çalıştırmadan denetler. --incele ile dökümü yazdırır."""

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
    "tam_engelleme": 6,
    "tek_hizmete_izin": 8,
    "hizmet_engelleme": 6,
    "iki_yonlu_engelleme": 3,
    "herkese_hizmet_engelleme": 3,
    "icmp_engelleme": 3,
    "silme": 5,
    "belirsiz_niyet": 3,
    "bilinmeyen_ad": 3,
}
AMBIGUOUS = {"belirsiz_niyet", "bilinmeyen_ad"}
CASE_KEYS = {"id", "kalip", "niyet_turu", "beklenen", "aktif_kurallar"}
RULE_KEYS = {"oncelik", "eylem", "kaynak", "hedef", "protokol", "hedef_port", "gerekce"}
ENDPOINTS = ("kaynak", "hedef")
SERVICE = ("protokol", "hedef_port")


def check(condition, message):
    if not condition:
        raise ValueError(message)


def load(path):
    return json.loads(path.read_text(encoding="utf-8"))


def nonempty(value):
    return isinstance(value, str) and bool(value.strip())


def signatures(case):
    # İki yönü de, izin ve genel ret kurallarını da ayrı ayrı karşılaştır.
    for rule in case["beklenen"].get("kurallar", []):
        yield (case["kalip"], *(rule[k] for k in ENDPOINTS + SERVICE))


def check_rule(rule, addresses, services, deletion=False):
    keys = RULE_KEYS | ({"islem"} if deletion else set())
    check(rule.keys() == keys, f"Kural alanları farklı: {keys ^ rule.keys()}")
    if deletion:
        check(rule["islem"] == "sil", "Silme işlemi eksik")
    check(type(rule["oncelik"]) is int and 0 < rule["oncelik"] <= 65535, "Geçersiz öncelik")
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
        covers = all(addresses[low[k]].subnet_of(addresses[high[k]]) for k in ENDPOINTS)
        matches = all(high[k] in {"any", low[k]} for k in SERVICE)
        check(not (covers and matches), f"Gölgelenen kural: {low}")


def check_pattern(pattern, rules, active):
    if pattern == "silme":
        check(len(rules) == 1 and 2 <= len(active) <= 3, "Silme için kural sayısı yanlış")
        target = {k: v for k, v in rules[0].items() if k != "islem"}
        check(active.count(target) == 1, "Silinecek kural tek bir aktif kuralla birebir eşleşmeli")
        return

    pair = pattern in {"tek_hizmete_izin", "iki_yonlu_engelleme"}
    check(len(rules) == (2 if pair else 1), "Kural sayısı yanlış")
    first = rules[0]
    src, dst = first["kaynak"], first["hedef"]
    check(src != dst and dst != "any", "Geçersiz uçlar")
    check((src == "any") == (pattern == "herkese_hizmet_engelleme"), "Yanlış kaynak kapsamı")
    proto = first["protokol"]
    if pattern == "tek_hizmete_izin":
        allow, deny = rules
        check(allow["eylem"] == "izin" and deny["eylem"] == "ret", "İzin ve ret gerekli")
        check(allow["oncelik"] > deny["oncelik"], "İzin önce gelmeli")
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
    if pattern in AMBIGUOUS:
        check(expected.keys() == {"durum", "soru"} and expected["durum"] == "belirsiz"
              and nonempty(expected["soru"]), "Belirsiz yanıt hatalı")
        if pattern == "bilinmeyen_ad":
            names = set(re.findall(r"\b[a-z]+_[a-z]+\b", case["uretim_ipucu"]))
            unknown = names - addresses.keys() - services.keys()
            check(len(unknown) == 1 and all(next(iter(unknown)) in s for s in sentences),
                  "Envanter dışı ad üç cümlede de bulunmalı")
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
    addresses = {i["ad"]: ip_network(i["deger"]) for i in items if i["tur"] in {"host", "alt_ag"}}
    addresses["any"] = ip_network("0.0.0.0/0")
    services = {i["ad"]: i["deger"].split("/")[0] for i in items if i["tur"] == "hizmet"}
    protected = load(ROOT.parent / "korunan-akislar.json")["akislar"]
    old = load(ROOT.parent / EXPECTED)["vakalar"]
    previous = {sig: c["id"] for c in old for sig in signatures(c)}
    data = load(ROOT / EXPECTED)
    check(data.keys() == {"surum", "tohum", "envanter", "aciklama", "vakalar"}, "Üst alanlar hatalı")
    check(data["surum"] == "1" and data["envanter"] == "datasets/sinama/envanter.json"
          and type(data["tohum"]) is int, "Küme bilgileri hatalı")
    for term in ("2026-12-21", "OpenAI GPT via Codex", "sınama", "istem"):
        check(term in data["aciklama"], f"Açıklamada eksik: {term}")
    cases = data["vakalar"]
    counts = Counter(c["kalip"] for c in cases)
    check(counts == COUNTS, f"Kalıp dağılımı hatalı: {counts}")
    ids = [c["id"] for c in cases]
    check(len(set(ids)) == len(ids) and all(i.startswith("H-") for i in ids), "Vaka kimliği hatalı")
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
            normalized = sentence.strip().casefold()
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
    print(f"Geçti. {len(cases)} vaka, {len(counts)} kalıp, {len(seen)} cümle, "
          f"{len(current)} beklenen kural. {len(old)} eski vakayla ortak birleşim yok. "
          f"{len(protected)} korunan akış denetlendi.")
    return cases, intents


def meaning(case):
    pattern = case["kalip"]
    if pattern in AMBIGUOUS:
        return "Clarify — " + case["uretim_ipucu"]
    r = case["beklenen"]["kurallar"][0]
    path = f"{r['kaynak']} → {r['hedef']}"
    service = {"any": "all traffic", "icmp": "ICMP"}.get(r["protokol"], r["hedef_port"])
    if pattern == "iki_yonlu_engelleme":
        return "Block all traffic " + path.replace("→", "↔")
    if pattern == "tek_hizmete_izin":
        return f"Allow only {service} from {path}"
    action = "allow" if r["eylem"] == "izin" else "block"
    if pattern == "silme":
        return f"Remove {service} {action} rule for {path}"
    return f"Block {service} from {path}"


def review(cases, intents):
    print("\n| id | kalip | Expected meaning |\n|---|---|---|")
    for case in cases:
        print(f"| {case['id']} | {case['kalip']} | {meaning(case)} |")
    for case in cases:
        print(f"\n**{case['id']}**\n")
        for n, sentence in enumerate(intents[case["id"]], 1):
            print(f"{n}. {sentence}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--incele", action="store_true", help="Vaka tablosunu ve cümleleri yazdır")
    args = parser.parse_args()
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    try:
        result = validate()
    except (OSError, ValueError, KeyError, TypeError, AttributeError) as error:
        sys.exit(f"Hata: {error}")
    if args.incele:
        review(*result)
