#!/usr/bin/env python3
"""
Bir parti için yapay zekaya yapıştırılmaya hazır istemi üretir.

niyet-uretim-istemi.md dosyasındaki "## İstem" bölümünü alır, {{AD_ACIKLAMALARI}} ve
{{VAKALAR}} yerlerini uretim-girdisi-v1.json dosyasındaki verilerle doldurur.

Kullanım (depo kök klasöründen):
  python datasets/tools/make_prompt.py 1      # 1. parti -> datasets/ceviri/istemler/parti-01.txt
  python datasets/tools/make_prompt.py all    # bütün partiler
"""

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
TEMPLATE = ROOT / "tools" / "niyet-uretim-istemi.md"
INPUT = ROOT / "ceviri" / "uretim-girdisi-v1.json"
OUT_DIR = ROOT / "ceviri" / "istemler"


def main():
    if len(sys.argv) != 2:
        sys.exit("Kullanım: python datasets/tools/make_prompt.py <parti numarası | all>")
    text = TEMPLATE.read_text(encoding="utf-8")
    marker = "## İstem"
    if marker not in text:
        sys.exit("HATA: istem dosyasında '## İstem' başlığı bulunamadı")
    prompt = text.split(marker, 1)[1].strip()

    data = json.loads(INPUT.read_text(encoding="utf-8"))
    batches = {b["parti"]: b["vakalar"] for b in data["partiler"]}
    wanted = sorted(batches) if sys.argv[1] == "all" else [int(sys.argv[1])]

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    names = json.dumps(data["ad_aciklamalari"], ensure_ascii=False, indent=2)
    for n in wanted:
        if n not in batches:
            sys.exit(f"HATA: {n}. parti yok (mevcut: {', '.join(map(str, sorted(batches)))})")
        cases = json.dumps(batches[n], ensure_ascii=False, indent=2)
        filled = prompt.replace("{{AD_ACIKLAMALARI}}", names).replace("{{VAKALAR}}", cases)
        out = OUT_DIR / f"parti-{n:02d}.txt"
        out.write_text(filled + "\n", encoding="utf-8")
        print(f"{out}  ({len(batches[n])} vaka)")
    print("\nDosyanın tamamını kopyalayıp yapay zekaya yapıştırın; yanıtı "
          "datasets/ceviri/uretilen/parti-NN.json olarak kaydedin.")


if __name__ == "__main__":
    main()
