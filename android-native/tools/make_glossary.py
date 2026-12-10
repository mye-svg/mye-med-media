#!/usr/bin/env python3
"""Builds the app's bilingual medical glossary from Arabic Wikipedia (CC BY-SA).

For each category it takes the Arabic article titles and asks for their English equivalents, so the
app has real Arabic and English names side by side. If Wikipedia cannot be reached the script writes
an empty list: the app then says the file is not built instead of showing anything made up.
"""
import json
import os
import sys
import time
import urllib.parse
import urllib.request

API = "https://ar.wikipedia.org/w/api.php"
UA = "MYE_N-glossary/1.0 (medical study app build; contact: mye-med)"

CATEGORIES = [
    ("disease", "تصنيف:أمراض"),
    ("anatomy", "تصنيف:تشريح"),
]


def call(params):
    params = dict(params)
    params["format"] = "json"
    params["formatversion"] = "2"
    url = API + "?" + urllib.parse.urlencode(params)
    req = urllib.request.Request(url, headers={"User-Agent": UA, "Accept": "application/json"})
    with urllib.request.urlopen(req, timeout=60) as r:
        return json.loads(r.read().decode("utf-8"))


def members(category, limit=500):
    out = []
    cont = {}
    while len(out) < limit:
        p = {"action": "query", "list": "categorymembers", "cmtitle": category,
             "cmlimit": "500", "cmnamespace": "0"}
        p.update(cont)
        data = call(p)
        for m in data.get("query", {}).get("categorymembers", []):
            out.append(m["title"])
        cont = data.get("continue") or {}
        if not cont:
            break
        time.sleep(0.2)
    return out[:limit]


def english(titles):
    pairs = {}
    for i in range(0, len(titles), 50):
        chunk = titles[i:i + 50]
        try:
            data = call({"action": "query", "prop": "langlinks", "lllang": "en",
                         "titles": "|".join(chunk), "redirects": "1"})
        except Exception as e:  # noqa: BLE001
            print("glossary: langlinks chunk failed: %s" % e)
            continue
        for page in data.get("query", {}).get("pages", []):
            ar = page.get("title")
            links = page.get("langlinks") or []
            if ar and links:
                pairs[ar] = links[0].get("title", "")
        time.sleep(0.2)
    return pairs


def main():
    out_path = sys.argv[1] if len(sys.argv) > 1 else "app/src/main/assets/glossary.json"
    rows = []
    seen = set()
    for kind, category in CATEGORIES:
        try:
            titles = members(category)
        except Exception as e:  # noqa: BLE001
            print("glossary: %s failed: %s" % (kind, e))
            continue
        pairs = english(titles)
        for ar, en in pairs.items():
            if not ar or not en:
                continue
            key = (en.lower(), kind)
            if key in seen:
                continue
            seen.add(key)
            rows.append({"en": en, "ar": ar, "kind": kind, "desc": ""})
        print("glossary: %s -> %d pairs from %d titles" % (kind, len(pairs), len(titles)))
    rows.sort(key=lambda r: r["ar"])
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(rows, f, ensure_ascii=False)
    print("glossary: %d entries -> %s" % (len(rows), out_path))


if __name__ == "__main__":
    main()
