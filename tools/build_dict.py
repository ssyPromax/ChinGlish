#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Build app/assets/dict.db for 词问 (Ciwen).

Data sources (all open):
  - ECDICT, MIT, https://github.com/skywind3000/ECDICT
  - ipa-dict en_US, MIT, https://github.com/open-dict-data/ipa-dict
  - CC-CEDICT, CC BY-SA 4.0, https://www.mdbg.net/chinese/dictionary?page=cc-cedict

Run:  py tools/build_dict.py
"""
import csv
import os
import re
import sqlite3
import sys
import time

sys.stdout.reconfigure(encoding="utf-8")

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RAW = os.path.join(ROOT, "data", "raw")
ASSETS = os.path.join(ROOT, "app", "assets")
DB_PATH = os.path.join(ASSETS, "dict.db")
NOTICES = os.path.join(ASSETS, "NOTICES.txt")

EXAM = {"zk", "gk", "cet4", "cet6", "ky", "toefl", "ielts", "gre"}
WORD_RE = re.compile(r"[A-Za-z][A-Za-z'’.\- ]{0,38}\Z")
HAN_RE = re.compile(r"^[\u3400-\u9fff]+$")
CEDICT_RE = re.compile(r"^(\S+)\s+(\S+)\s+\[([^\]]+)\]\s+/(.*)/\s*$")

TONE_VOWELS = {
    "a": "āáǎàa",
    "o": "ōóǒòo",
    "e": "ēéěèe",
    "i": "īíǐìi",
    "u": "ūúǔùu",
    "ü": "ǖǘǚǜü",
}


def as_int(v):
    try:
        return int(v or 0)
    except (TypeError, ValueError):
        return 0


def word_rank(row):
    vals = []
    for key in ("bnc", "frq"):
        n = as_int(row.get(key))
        if n > 0:
            vals.append(n)
    return min(vals) if vals else 10 ** 7


def load_ipa(path):
    ipa = {}
    with open(path, encoding="utf-8") as f:
        for line in f:
            parts = line.rstrip("\n").split("\t")
            if len(parts) >= 2 and parts[0].strip():
                word = parts[0].strip().lower()
                if word and word not in ipa:
                    ipa[word] = parts[1].strip()
    return ipa


def clean_translation(text):
    """Drop ECDICT's noisy auto web-translation lines, keep useful senses."""
    # ECDICT stores newlines as literal backslash-n inside the CSV field.
    text = text.replace("\\r\\n", "\n").replace("\\n", "\n").replace("\\r", "\n")
    lines = []
    for line in text.splitlines():
        line = line.strip()
        if not line:
            continue
        if line.startswith("[网络]"):
            continue
        lines.append(line)
    out = "\n".join(lines).strip()
    if not out:
        out = text.strip()
    if len(out) > 900:
        out = out[:900] + "…"
    return out


def tone_syllable(syllable):
    syllable = syllable.replace("u:", "ü").replace("U:", "Ü").replace("v", "ü").replace("V", "Ü")
    m = re.match(r"([A-Za-zü]+)([0-5])$", syllable)
    if not m:
        return syllable
    base, tone = m.group(1), int(m.group(2))
    if tone in (0, 5):
        return base
    lower = base.lower()
    idx = -1
    if "a" in lower:
        idx = lower.index("a")
    elif "o" in lower:
        idx = lower.index("o")
    elif "e" in lower:
        idx = lower.index("e")
    elif "iu" in lower:
        idx = lower.index("u")
    elif "ui" in lower:
        idx = lower.index("i")
    else:
        for i, ch in enumerate(lower):
            if ch in "iuü":
                idx = i
    if idx < 0:
        return base
    marked = TONE_VOWELS[lower[idx]][tone - 1]
    result = base[:idx] + marked + base[idx + 1:]
    if base[0].isupper():
        result = result[0].upper() + result[1:]
    return result


def pinyin_marks(pinyin):
    parts = [tone_syllable(p) for p in pinyin.split()]
    return " ".join(parts)


def clean_cedict_definition(raw):
    parts = [p.strip() for p in raw.split("/") if p.strip()]
    out = []
    for p in parts:
        if re.match(r"^(CL|cl):", p):
            continue
        if p.startswith(("variant of ", "old variant of ", "see also ", "see ")):
            continue
        out.append(p)
        if len(out) >= 4 or sum(len(x) for x in out) >= 180:
            break
    return "；".join(out)


def build_words(ipa):
    words = {}
    forms = {}
    with open(os.path.join(RAW, "ecdict.csv"), encoding="utf-8", newline="") as f:
        reader = csv.DictReader(f)
        for row in reader:
            word = (row.get("word") or "").strip()
            translation = (row.get("translation") or "").strip()
            if not word or not translation or not WORD_RE.fullmatch(word):
                continue
            tags = (row.get("tag") or "").split()
            rank = word_rank(row)
            collins = as_int(row.get("collins"))
            oxford = as_int(row.get("oxford"))
            if rank >= 10 ** 7 and not (set(tags) & EXAM) and collins <= 0 and oxford <= 0:
                continue
            key = word  # keep case variants (China / china)
            if key in words:
                continue
            phonetic = (row.get("phonetic") or "").strip()
            ipa_text = ipa.get(word.lower(), "")
            exchange = (row.get("exchange") or "").strip()
            words[key] = {
                "word": word,
                "lower": word.lower(),
                "ipa": ipa_text,
                "phonetic": phonetic,
                "translation": clean_translation(translation),
                "tags": " ".join(tags),
                "exchange": exchange,
                "freq": rank,
                "collins": collins,
                "oxford": oxford,
            }
            for item in exchange.split("/"):
                if ":" not in item:
                    continue
                code, value = item.split(":", 1)
                if code in ("p", "d", "i", "3", "s", "r", "t") and value.strip():
                    form = value.strip().lower()
                    if form and form != word.lower() and form not in forms:
                        forms[form] = word
    return words, forms


def build_zh():
    entries = []
    seen = set()
    with open(os.path.join(RAW, "cedict_ts.u8"), encoding="utf-8") as f:
        for line in f:
            if line.startswith("#"):
                continue
            m = CEDICT_RE.match(line)
            if not m:
                continue
            traditional, simplified, pinyin, raw_def = m.groups()
            term = simplified.strip()
            if not HAN_RE.fullmatch(term) or not (1 <= len(term) <= 8):
                continue
            definition = clean_cedict_definition(raw_def)
            if not definition:
                continue
            py = pinyin_marks(pinyin.strip())
            key = (term, traditional.strip(), py, definition)
            if key in seen:
                continue
            seen.add(key)
            entries.append(key)
    return entries


def main():
    t0 = time.time()
    os.makedirs(ASSETS, exist_ok=True)
    if os.path.exists(DB_PATH):
        os.remove(DB_PATH)

    print("loading ipa-dict…")
    ipa = load_ipa(os.path.join(RAW, "en_US.txt"))
    print("  ipa entries:", len(ipa))

    print("reading ECDICT…")
    words, forms = build_words(ipa)
    print("  words:", len(words), " forms:", len(forms))

    print("reading CC-CEDICT…")
    zh = build_zh()
    print("  zh entries:", len(zh))

    con = sqlite3.connect(DB_PATH)
    con.executescript(
        """
        PRAGMA journal_mode=OFF;
        PRAGMA synchronous=OFF;
        PRAGMA page_size=4096;
        PRAGMA cache_size=20000;
        CREATE TABLE words(
            id INTEGER PRIMARY KEY,
            word TEXT NOT NULL,
            lower TEXT NOT NULL,
            ipa TEXT NOT NULL DEFAULT '',
            phonetic TEXT NOT NULL DEFAULT '',
            translation TEXT NOT NULL,
            tags TEXT NOT NULL DEFAULT '',
            exchange TEXT NOT NULL DEFAULT '',
            freq INTEGER NOT NULL DEFAULT 1000000,
            collins INTEGER NOT NULL DEFAULT 0,
            oxford INTEGER NOT NULL DEFAULT 0
        );
        CREATE TABLE forms(
            form TEXT PRIMARY KEY,
            base TEXT NOT NULL
        );
        CREATE TABLE zh(
            id INTEGER PRIMARY KEY,
            term TEXT NOT NULL,
            traditional TEXT NOT NULL DEFAULT '',
            pinyin TEXT NOT NULL DEFAULT '',
            definition TEXT NOT NULL
        );
        CREATE TABLE meta(key TEXT PRIMARY KEY, value TEXT NOT NULL);
        """
    )

    word_rows = sorted(words.values(), key=lambda r: (r["lower"], r["word"]))
    con.executemany(
        "INSERT INTO words(word, lower, ipa, phonetic, translation, tags, exchange, freq, collins, oxford)"
        " VALUES(?,?,?,?,?,?,?,?,?,?)",
        [
            (
                r["word"], r["lower"], r["ipa"], r["phonetic"], r["translation"],
                r["tags"], r["exchange"], r["freq"], r["collins"], r["oxford"],
            )
            for r in word_rows
        ],
    )
    con.executemany(
        "INSERT OR IGNORE INTO forms(form, base) VALUES(?,?)",
        sorted(forms.items()),
    )
    con.executemany(
        "INSERT INTO zh(term, traditional, pinyin, definition) VALUES(?,?,?,?)",
        zh,
    )
    meta = {
        "format": "ciwen-dict-1",
        "built": time.strftime("%Y-%m-%d"),
        "words": str(len(word_rows)),
        "forms": str(len(forms)),
        "zh": str(len(zh)),
        "license": "ECDICT (MIT) + ipa-dict en_US (MIT) + CC-CEDICT (CC BY-SA 4.0)",
    }
    con.executemany("INSERT INTO meta(key, value) VALUES(?,?)", sorted(meta.items()))
    con.commit()
    con.executescript(
        """
        CREATE INDEX idx_words_word ON words(word);
        CREATE INDEX idx_words_lower ON words(lower);
        CREATE INDEX idx_words_freq ON words(freq);
        CREATE INDEX idx_forms_base ON forms(base);
        CREATE INDEX idx_zh_term ON zh(term);
        CREATE INDEX idx_zh_traditional ON zh(traditional);
        """
    )
    con.execute("VACUUM")
    con.commit()
    con.close()

    notices = """ChinGlish — 离线词典数据来源与许可
========================================
ECDICT
  MIT License
  https://github.com/skywind3000/ECDICT
  Copyright (c) 2025 Linwei
  用途：中文释义、考试/柯林斯/牛津标签、BNC/COCA 词频、词形变化（exchange）。

ipa-dict（en_US）
  MIT License
  https://github.com/open-dict-data/ipa-dict
  Copyright (c) 2016 dohliam
  美式音标；派生自 cmudict-ipa（MIT, Copyright (c) 2016 Lingliang Zhang）。

CC-CEDICT
  CC BY-SA 4.0
  https://www.mdbg.net/chinese/dictionary?page=cc-cedict
  用途：中文词条 → 英文释义/拼音。
  数据来自 MDBG 发布的 CC-CEDICT；引用作品 CEDICT © 1997-1998 Paul Andrew Denisowski。

本文件随 App 一起分发；App 代码本身为个人使用项目。
"""
    with open(NOTICES, "w", encoding="utf-8") as f:
        f.write(notices)

    size = os.path.getsize(DB_PATH)
    print("DB written:", DB_PATH, "%.1f MB" % (size / 1024 / 1024))
    print("words=%d forms=%d zh=%d elapsed=%.1fs" % (len(word_rows), len(forms), len(zh), time.time() - t0))


if __name__ == "__main__":
    main()
