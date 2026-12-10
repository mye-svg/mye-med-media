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
from urllib.parse import quote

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
    # the pack index the site itself loads: every part, and the counters the app shows come from it
    core = get('packs/index-core.json')
    core_json = json.loads(core)
    core_parts = sum(len(ch.get('parts') or {})
                     for sub in (core_json.get('subjects') or {}).values()
                     for ch in (sub.get('chapters') or {}).values())
    print('index-core: %d subjects, %d parts' % (len(core_json.get('subjects') or {}), core_parts))
    if core_parts < 1900:
        raise SystemExit('index-core looks incomplete: %d parts' % core_parts)
    with open(os.path.join(ASSETS, 'index-core.json'), 'w', encoding='utf-8') as f:
        f.write(core)

    # The site's content-index is missing parts that its own pack index lists (24 subjects, and
    # whole subjects such as int-med). The app navigates the merged tree, so the file it bundles
    # is the merged one: one source of numbers for nav.json, library.json and every screen.
    merged = json.loads(index)
    msub = merged.setdefault('subjects', {})
    added_parts = added_subjects = 0
    for sid, psub in (core_json.get('subjects') or {}).items():
        if sid not in msub:
            msub[sid] = {'chapters': {}}
            added_subjects += 1
        mchs = msub[sid].setdefault('chapters', {})
        for ck, pch in (psub.get('chapters') or {}).items():
            mch = mchs.setdefault(ck, {'parts': {}})
            mparts = mch.setdefault('parts', {})
            for pk_, pp in (pch.get('parts') or {}).items():
                if pk_ in mparts:
                    continue
                mparts[pk_] = {
                    'part_en': pp.get('part_en') or ('Part ' + pk_),
                    'part_ar': pp.get('part_ar') or '',
                    'lessons': []
                }
                added_parts += 1
    index = json.dumps(merged, ensure_ascii=False, separators=(',', ':'))
    with open(os.path.join(ASSETS, 'content-index.json'), 'w', encoding='utf-8') as f:
        f.write(index)
    print('content-index merged with the pack index: +%d parts, +%d subjects' % (added_parts, added_subjects))
    subprocess.check_call(['node', os.path.join(ROOT, 'tools', 'extract_nav.js'), tmp,
                           os.path.join(ASSETS, 'content-index.json'),
                           os.path.join(ASSETS, 'nav.json'),
                           os.path.join(ASSETS, 'index-core.json')])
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

    # part PDFs for a few subjects, so the PDF reader opens with no connection
    lib_raw = get('packs/library/index.json')
    with open(os.path.join(ASSETS, 'library.json'), 'w', encoding='utf-8') as f:
        f.write(lib_raw)
    lib = json.loads(lib_raw)
    nav_all = json.loads(open(os.path.join(ASSETS, 'nav.json'), encoding='utf-8').read())

    # one subject list everywhere: the library index is rebuilt from nav, so nav.json and
    # library.json can never carry different subjects or numbers again
    lib_by_sid = {}
    for sec in lib.get('sections') or []:
        for su in sec.get('subjects') or []:
            sid = su.get('sid')
            if sid:
                lib_by_sid[sid] = su
    sections_out = []
    for sec in nav_all:
        subs = []
        for row in sec['s']:
            src = lib_by_sid.get(row['id']) or {}
            subs.append({
                'sid': row['id'],
                'name': row['n']['en'],
                'name_ar': row['n']['ar'],
                'chapters': src.get('chapters') or []
            })
        sections_out.append({
            'name': sec['n']['en'],
            'name_ar': sec['n']['ar'],
            'sid': sec['id'],
            'subjects': subs
        })
    lib = {'v': lib.get('v') or 1,
           'note': lib.get('note') or 'PDF library',
           'sections': sections_out}
    with open(os.path.join(ASSETS, 'library.json'), 'w', encoding='utf-8') as f:
        json.dump(lib, f, ensure_ascii=False, separators=(',', ':'))
    print('library rebuilt from nav: %d sections, %d subjects' %
          (len(sections_out), sum(len(x['subjects']) for x in sections_out)))

    by_name = {}
    for sec in lib.get('sections') or []:
        for su in sec.get('subjects') or []:
            by_name[su.get('name', '')] = su
    nav = json.loads(open(os.path.join(ASSETS, 'nav.json'), encoding='utf-8').read())
    subj_en = {}
    for sec in nav:
        for su in sec['s']:
            subj_en[su['id']] = su['n']['en']
    # one PDF per subject, offline, inside a fixed budget: the smallest files first so as many
    # subjects as possible open their first part with no connection
    pdf_dir = os.path.join(ASSETS, 'pdf')
    os.makedirs(pdf_dir, exist_ok=True)
    pdf_map = {}
    BUDGET = 38 * 1048576
    cands = []
    for su in by_name.values():
        sid = su.get('sid')
        if not sid:
            continue
        chs = su.get('chapters') or []
        if not chs:
            continue
        parts = chs[0].get('parts') or []
        if not parts:
            continue
        entry = parts[0]
        mb = entry.get('mb') or 0
        if not mb or not entry.get('file'):
            continue
        cands.append((mb, sid, entry['file']))
    cands.sort()
    used = 0
    for mb, sid, file in cands:
        if used + mb * 1048576 > BUDGET:
            continue
        name = '%s_1_1.pdf' % sid
        url = SITE + '/packs/library/' + quote(file)
        try:
            data = urllib.request.urlopen(urllib.request.Request(url, headers={'User-Agent': 'MYE_N-build'}), timeout=180).read()
        except Exception as e:
            print('pdf skip', sid, e)
            continue
        with open(os.path.join(pdf_dir, name), 'wb') as f:
            f.write(data)
        pdf_map['%s/1/1' % sid] = 'pdf/' + name
        used += len(data)
        print('pdf', sid, name, '%.1f MB' % (len(data) / 1048576.0))
    print('offline PDFs: %d subjects, %.1f MB' % (len(pdf_map), used / 1048576.0))
    with open(os.path.join(ASSETS, 'pdf', 'index.json'), 'w', encoding='utf-8') as f:
        json.dump(pdf_map, f)

    # a few Quran ayahs as bundled audio, played by the native player with no connection
    audio_dir = os.path.join(ASSETS, 'audio')
    os.makedirs(audio_dir, exist_ok=True)
    tracks = []
    for n in range(1, 8):
        tracks.append(('fatiha%d' % n, 'Al-Fatiha %d' % n, 'الفاتحة %d' % n, '001%03d' % n))
    tracks.append(('kursi', 'Ayat al-Kursi', 'آية الكرسي', '002255'))
    audio_index = []
    for tid, en, ar, num in tracks:
        name = '%s.mp3' % tid
        try:
            data = urllib.request.urlopen(urllib.request.Request(
                'https://everyayah.com/data/Alafasy_128kbps/%s.mp3' % num,
                headers={'User-Agent': 'MYE_N-build'}), timeout=120).read()
        except Exception as e:
            print('audio skip', tid, e)
            continue
        with open(os.path.join(audio_dir, name), 'wb') as f:
            f.write(data)
        audio_index.append({'id': tid, 'en': en, 'ar': ar, 'file': 'audio/' + name})
    with open(os.path.join(audio_dir, 'index.json'), 'w', encoding='utf-8') as f:
        json.dump(audio_index, f, ensure_ascii=False)
    print('audio tracks: %d' % len(audio_index))

    size = 0
    for dirpath, _dirnames, filenames in os.walk(ASSETS):
        for f in filenames:
            size += os.path.getsize(os.path.join(dirpath, f))
    print('assets total: %.1f MB' % (size / 1048576.0))


if __name__ == '__main__':
    main()
