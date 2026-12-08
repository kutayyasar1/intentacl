#!/usr/bin/env python3
"""
Üretilen niyet cümlelerini beklenen cevaplarla birleştirip çeviri test kümesini oluşturur.

Girdiler:
  datasets/ceviri/beklenen-v1.json        generate_expected.py çıktısı
  datasets/ceviri/uretilen/*.json         yapay zekanın ürettiği cümleler (parti-01.json, ...)

Çıktı:
  datasets/ceviri/ceviri-test-v1.json     her cümle için bir satır; "kontrol" alanıyla

Betik tekrar çalıştırılabilir: var olan çıktıdaki "kontrol" kararları korunur.

Kullanım (depo kök klasöründen):
  python datasets/tools/build_testset.py
"""

import json
import re
import sys
from pathlib import Path

VERSION = "1"
ROOT = Path(__file__).resolve().parents[1]
CEVIRI = ROOT / "ceviri"
EXPECTED = CEVIRI / f"beklenen-v{VERSION}.json"
GENERATED_DIR = CEVIRI / "uretilen"
OUTPUT = CEVIRI / f"ceviri-test-v{VERSION}.json"

SENTENCES_PER_CASE = 2
SUFFIXES = "abcdefghij"

# Cümlede olmaması gereken ifadeler (istemdeki 4. kural)
FORBIDDEN = [
    (re.compile(r"\b\d{1,3}(\.\d{1,3}){3}\b"), "IP adresi"),
    (re.compile(r"\bpriorit", re.I), "öncelik"),
    (re.compile(r"\b(kaynak|hedef|eylem|json)\b", re.I), "teknik alan adı"),
]


def load_json(path):
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except json.JSONDecodeError as e:
        sys.exit(f"HATA: {path.name} geçerli JSON değil: {e}")


def main():
    if not EXPECTED.exists():
        sys.exit("HATA: Önce generate_expected.py çalıştırılmalı.")
    cases = {c["id"]: c for c in load_json(EXPECTED)["vakalar"]}

    previous = {}
    if OUTPUT.exists():
        for row in load_json(OUTPUT)["satirlar"]:
            previous[row["id"]] = row

    sentences = {}
    problems = []
    files = sorted(GENERATED_DIR.glob("*.json"))
    if not files:
        sys.exit(f"HATA: {GENERATED_DIR} klasöründe üretilmiş cümle dosyası yok.")
    for f in files:
        data = load_json(f)
        if not isinstance(data, list):
            problems.append(f"{f.name}: JSON dizisi bekleniyordu")
            continue
        for item in data:
            cid = item.get("id")
            texts = item.get("niyetler")
            if cid not in cases:
                problems.append(f"{f.name}: bilinmeyen vaka kimliği {cid!r}")
                continue
            if cid in sentences:
                problems.append(f"{f.name}: {cid} birden fazla kez üretilmiş (ilki kullanıldı)")
                continue
            if not isinstance(texts, list) or not all(isinstance(t, str) and t.strip() for t in texts):
                problems.append(f"{f.name}: {cid} için 'niyetler' boş olmayan metinlerden oluşan bir dizi olmalı")
                continue
            if len(texts) != SENTENCES_PER_CASE:
                problems.append(f"{f.name}: {cid} için {len(texts)} cümle var (beklenen {SENTENCES_PER_CASE})")
            sentences[cid] = [t.strip() for t in texts]

    rows = []
    seen_texts = {}
    for cid, case in cases.items():
        for i, text in enumerate(sentences.get(cid, [])):
            rid = f"{cid}-{SUFFIXES[i]}"
            for pattern, what in FORBIDDEN:
                if pattern.search(text):
                    problems.append(f"{rid}: cümlede {what} var: {text!r}")
            key = text.lower()
            if key in seen_texts:
                problems.append(f"{rid}: {seen_texts[key]} ile aynı cümle")
            seen_texts[key] = rid

            old = previous.get(rid)
            status = old["kontrol"] if old and old.get("niyet") == text else "bekliyor"
            note = old.get("not", "") if old and old.get("niyet") == text else ""
            rows.append({
                "id": rid,
                "vaka_id": cid,
                "kalip": case["kalip"],
                "niyet_turu": case["niyet_turu"],
                "niyet": text,
                "aktif_kurallar": case["aktif_kurallar"],
                "beklenen": case["beklenen"],
                "kontrol": status,
                "not": note,
            })

    missing = [cid for cid in cases if cid not in sentences]
    out = {
        "surum": VERSION,
        "aciklama": "Çeviri test kümesi (SRS FR-42). Deneylerde yalnızca kontrol = 'uygun' olan satırlar kullanılır.",
        "envanter": "datasets/envanter.json",
        "satirlar": rows,
    }
    OUTPUT.write_text(json.dumps(out, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    counts = {}
    for r in rows:
        counts[r["kontrol"]] = counts.get(r["kontrol"], 0) + 1
    print(f"{len(rows)} satır yazıldı: {OUTPUT}")
    print("Kontrol durumu: " + ", ".join(f"{k}={v}" for k, v in sorted(counts.items())))
    if missing:
        print(f"Cümlesi henüz üretilmemiş {len(missing)} vaka var (ilk birkaçı: {', '.join(missing[:5])})")
    if problems:
        print(f"\n{len(problems)} uyarı:")
        for p in problems:
            print("  - " + p)


if __name__ == "__main__":
    main()
