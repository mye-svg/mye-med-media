#!/usr/bin/env python3
"""Build the content the native app bundles, from the live site, at build time.

  assets/nav.json             sections + subjects, taken from the app's own DATA table
  assets/content-index.json   subjects -> chapters -> parts -> lessons
  assets/cards/<subject>.json practical cards per part (question, answer, image url)

The app never asks the network to open a screen: everything above is inside the APK.
"""
import collections
import json
import os
import subprocess
import sys
import urllib.request

SITE = os.environ.get('MYE_SITE', 'https://mye-med.pages.dev').rstrip('/')
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, 'app', 'src', 'main', 'assets')


def get(path):
    url = SITE + '/' + path.lstrip('/')
    req = urllib.request.Request(url, headers={'User-Agent': 'MYE_N-build'})
    with urllib.request.urlopen(req, timeout=300) as r:
        return r.read().decode('utf-8')


def main():
    if os.path.isdir(ASSETS):
        for name in os.listdir(ASSETS):
            p = os.path.join(ASSETS, name)
            if os.path.isdir(p):
                for f in os.listdir(p):
                    os.remove(os.path.join(p, f))
                os.rmdir(p)
            else:
                os.remove(p)
    os.makedirs(ASSETS, exist_ok=True)

    app_js = get('js/app.js')
    tmp = os.path.join('/tmp', 'mye-app.js')
    with open(tmp, 'w', encoding='utf-8') as f:
        f.write(app_js)
    index = get('content-index.json')
    with open(os.path.join(ASSETS, 'content-index.json'), 'w', encoding='utf-8') as f:
        f.write(index)
    subprocess.check_call(['node', os.path.join(ROOT, 'tools', 'extract_nav.js'), tmp,
                           os.path.join(ASSETS, 'content-index.json'),
                           os.path.join(ASSETS, 'nav.json')])
    idx = json.loads(index)
    subjects = idx.get('subjects') or {}
    parts = sum(len(ch.get('parts') or {}) for s in subjects.values() for ch in (s.get('chapters') or {}).values())
    print('content-index: %d subjects, %d parts' % (len(subjects), parts))
    if parts < 1500:
        raise SystemExit('content-index looks incomplete: %d parts' % parts)

    data = json.loads(get('practical/data.json'))
    by_subject = collections.OrderedDict()
    for key, val in data.items():
        subj = key.split('/')[0]
        by_subject.setdefault(subj, {})[key] = val
    cards_dir = os.path.join(ASSETS, 'cards')
    os.makedirs(cards_dir, exist_ok=True)
    total = 0
    for subj, obj in by_subject.items():
        for v in obj.values():
            total += len(v.get('items') or [])
        with open(os.path.join(cards_dir, subj + '.json'), 'w', encoding='utf-8') as f:
            json.dump(obj, f, ensure_ascii=False, separators=(',', ':'))
    print('cards: %d parts, %d cards, %d subject files' % (len(data), total, len(by_subject)))
    if total < 30000:
        raise SystemExit('practical cards look incomplete: %d' % total)

    size = 0
    for dirpath, _dirnames, filenames in os.walk(ASSETS):
        for f in filenames:
            size += os.path.getsize(os.path.join(dirpath, f))
    print('assets total: %.1f MB' % (size / 1048576.0))


if __name__ == '__main__':
    main()
