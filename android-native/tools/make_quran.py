#!/usr/bin/env python3
"""Builds the Quran, tafsir, reciter and hadith assets from public sources.

Run from android-native/:  python3 tools/make_quran.py
Sources: alquran.cloud (Uthmani text, Muyassar tafsir), mp3quran.net (reciter servers),
AhmedBaset/hadith-json (Riyad as-Salihin, Forty Nawawi). Output is plain JSON in assets/.
"""
import json, os, sys, urllib.request

ASSETS = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                      "app", "src", "main", "assets")
UA = {"User-Agent": "MYE_N-build/1.0"}


def get(url):
    req = urllib.request.Request(url, headers=UA)
    with urllib.request.urlopen(req, timeout=180) as r:
        return json.loads(r.read().decode("utf-8"))


def write(path, obj):
    full = os.path.join(ASSETS, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, separators=(",", ":"))
    print("%-34s %6.2f MB" % (path, os.path.getsize(full) / 1048576.0))


def quran():
    d = get("https://api.alquran.cloud/v1/quran/quran-uthmani")["data"]
    out = []
    for s in d["surahs"]:
        out.append({
            "n": s["number"],
            "ar": s["name"].replace("\u0671\u0644\u0633\u0651\u064f\u0648\u0631\u064e\u0629\u064f ", ""),
            "en": s["englishName"],
            "tr": s["englishNameTranslation"],
            "type": s["revelationType"],
            "ayahs": [a["text"].replace("\ufeff", "").strip() for a in s["ayahs"]],
        })
    write("quran/text.json", {"surahs": out})
    return out


def tafsir():
    d = get("https://api.alquran.cloud/v1/quran/ar.muyassar")["data"]
    out = []
    for s in d["surahs"]:
        out.append({"n": s["number"], "ayahs": [a["text"].strip() for a in s["ayahs"]]})
    write("quran/tafsir.json", {"name": "التفسير الميسر", "surahs": out})


def reciters():
    d = get("https://mp3quran.net/api/v3/reciters?language=ar")
    out = []
    for r in d.get("reciters", []):
        for m in r.get("moshaf", []):
            total = m.get("surah_total") or 0
            if total < 114:
                continue  # "every surah" only: skip partial collections
            out.append({
                "id": "%s-%s" % (r["id"], m["id"]),
                "name": r["name"],
                "rewaya": m["name"],
                "server": m["server"],
            })
    write("quran/reciters.json", {"reciters": out})
    print("reciters:", len(out))


def hadith():
    base = "https://raw.githubusercontent.com/AhmedBaset/hadith-json/main/db/by_book/"
    for slug, path, out in [
        ("other_books/riyad_assalihin.json", "hadith/riyad.json", "رياض الصالحين"),
        ("forties/nawawi40.json", "hadith/nawawi40.json", "الأربعون النووية"),
    ]:
        d = get(base + slug)
        chapters = [{"id": c["id"], "ar": c.get("arabic", ""), "en": c.get("english", "")}
                    for c in d.get("chapters", [])]
        hadiths = []
        for h in d.get("hadiths", []):
            hadiths.append({
                "n": h.get("idInBook"),
                "ch": h.get("chapterId"),
                "ar": (h.get("arabic") or "").strip(),
                "en": (h.get("english") or "").strip() if isinstance(h.get("english"), str) else "",
            })
        write(out, {"title": out and d.get("metadata", {}).get("arabic", {}).get("title", ""),
                    "author": d.get("metadata", {}).get("arabic", {}).get("author", ""),
                    "chapters": chapters, "hadiths": hadiths})
        print(out, "hadiths:", len(hadiths))


def tajweed():
    src = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "content", "tajweed.json")
    dst = os.path.join(ASSETS, "quran", "tajweed.json")
    with open(src, encoding="utf-8") as f:
        data = f.read()
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    with open(dst, "w", encoding="utf-8") as f:
        f.write(data)
    print("%-34s %6.2f MB" % ("quran/tajweed.json", os.path.getsize(dst) / 1048576.0))


if __name__ == "__main__":
    quran()
    tajweed()
    tafsir()
    reciters()
    hadith()
