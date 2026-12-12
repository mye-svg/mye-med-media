#!/usr/bin/env python3
"""Bundle the layered atlas into the APK so it works on a phone that has never been online.

The layered atlas is small (the seven layer files plus the page, its script and the three
companion files), and the old WebView app shipped its atlas inside the APK, so a reader on a weak
connection could still open it. This script copies exactly what the viewer needs into
app/src/main/assets/atlas-bundle/, with the same relative paths the downloader writes, so the app
can seed its own folder from the bundle on first launch and the viewer opens immediately.

The three-dimensional atlases (about 36 MB and 32 MB) stay downloads: too big to ship twice.

    python3 tools/make_atlas_bundle.py
"""
import json
import os
import sys
import urllib.request

BASE = "https://mye-med.pages.dev"
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "assets", "atlas-bundle")

FILES = [
    ("index.html", "/layers"),
    ("layers.js", "/layers.js"),
    ("cand/layers/manifest.json", "/cand/layers/manifest.json"),
]
COMPANIONS = ["cards.json", "sysmap.json", "parts.json"]


def get(path):
    url = BASE + path
    req = urllib.request.Request(url, headers={"User-Agent": "MYE_N-build"})
    with urllib.request.urlopen(req, timeout=60) as r:
        return r.read()


def put(rel, data):
    dst = os.path.normpath(os.path.join(OUT, rel))
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    with open(dst, "wb") as f:
        f.write(data)
    return len(data)


def main():
    total = 0
    written = []
    for rel, path in FILES:
        data = get(path)
        total += put(rel, data)
        written.append(rel)
    for name in COMPANIONS:
        try:
            data = get("/cand/layers/" + name)
        except Exception as e:  # a companion the site does not serve is skipped, not a failure
            print("skip", name, e)
            continue
        total += put("cand/layers/" + name, data)
        written.append("cand/layers/" + name)

    manifest = json.loads(get("/cand/layers/manifest.json").decode("utf-8"))
    for key, row in manifest.items():
        if not isinstance(row, dict):
            continue
        f = row.get("file")
        if not f:
            continue
        rel = f[1:] if f.startswith("/") else f
        data = get("/" + rel)
        want = row.get("bytes", 0)
        if want and len(data) != want:
            print("size mismatch:", rel, len(data), "!=", want)
            return 1
        total += put(rel, data)
        written.append(rel)

    print("bundled %d files, %d bytes (%.2f MB)" % (len(written), total, total / 1048576.0))
    for w in written:
        print("  ", w)
    return 0


if __name__ == "__main__":
    sys.exit(main())
