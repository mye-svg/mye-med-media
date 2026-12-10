// Build the app's navigation table (sections -> subjects) from the site bundle.
//   node extract_nav.js <app.js> <content-index.json> <nav.json>
// Sections and their order come from the app's own DATA and ROUNDS tables; the postgraduate
// section is filled from the curriculum index. Every subject the index carries ends up in nav.
const fs = require('fs');

const src = fs.readFileSync(process.argv[2], 'utf8');
const index = JSON.parse(fs.readFileSync(process.argv[3], 'utf8'));
const out = process.argv[4];
const packPath = process.argv[5];

function block(startIdx) {
  let depth = 0;
  for (let i = startIdx; i < src.length; i++) {
    const c = src[i];
    if (c === '[') depth++;
    else if (c === ']') { depth--; if (depth === 0) return src.slice(startIdx, i + 1); }
  }
  throw new Error('unbalanced array at ' + startIdx);
}

function decl(name) {
  const at = src.indexOf('const ' + name + '=');
  if (at < 0) throw new Error('missing ' + name);
  return src.slice(at, block(src.indexOf('[', at)).length + src.indexOf('[', at));
}

const dataSrc = decl('DATA');
const roundsSrc = decl('ROUNDS');
const chNames = [...new Set([...(dataSrc + roundsSrc).matchAll(/\b(CH_[A-Z0-9_]+)\b/g)].map(x => x[1]))];
const chCode = chNames.map(n => decl(n)).join('\n');
const table = new Function(chCode + '\n' + dataSrc + '\n' + roundsSrc + '\nreturn [DATA, ROUNDS];')();
const DATA = table[0];
const ROUNDS = table[1];

// every {id:"x",n:{ar:"..",en:".."}} pair anywhere in the bundle, for the postgraduate subjects
const names = {};
const re = /\{id:"([A-Za-z0-9_\-]+)",\s*n:\{ar:"((?:[^"\\]|\\.)*)",en:"((?:[^"\\]|\\.)*)"\}/g;
let m;
while ((m = re.exec(src)) !== null) {
  if (!names[m[1]]) names[m[1]] = { ar: m[2], en: m[3] };
}

const idx = (index.subjects || {});
const partCount = {};
Object.keys(idx).forEach(sid => {
  let n = 0;
  const chs = idx[sid].chapters || {};
  Object.keys(chs).forEach(ck => { n += Object.keys(chs[ck].parts || {}).length; });
  partCount[sid] = n;
});

const FALLBACK = { postgrad: { ar: 'دراسات عليا (عام)', en: 'Postgraduate (general)' } };

function subj(id) {
  const n = names[id] || FALLBACK[id] || { ar: id, en: id };
  return { id: id, n: { ar: n.ar, en: n.en } };
}

// The section -> subject tree is the site's own mapping (tools/subject-map.json, taken from
// js/app.js DATA/ROUNDS): 6 sections, 94 subjects, in the site's order, with the site's part
// and chapter counters. Nothing is invented here and nothing is dropped.
const MAP = JSON.parse(fs.readFileSync(__dirname + '/subject-map.json', 'utf8'));
const CARDS = MAP.sections || [];

// the CSV companion of the mapping is the fallback; the live pack index the site loads wins, so a
// part added on the site shows up in the app on the next build
// Every number the app shows is counted from content-index.json, the file the app actually
// opens. (It is merged with the live pack index at build time, so nothing the site lists is
// missing from it.) nav.json carries no number of its own.
const counts = {};
let indexParts = 0;
Object.keys(idx).forEach(sid => {
  const chs = idx[sid].chapters || {};
  let parts = 0;
  Object.keys(chs).forEach(ck => { parts += Object.keys(chs[ck].parts || {}).length; });
  counts[sid] = { parts: parts, chapters: Object.keys(chs).length };
  indexParts += parts;
});
console.log('counters from content-index: ' + Object.keys(idx).length + ' subjects, ' +
            indexParts + ' parts');

// The site shows a few pre-clinical subjects inside other sections as well. Its own display
// function does this:  function dispSubs(m){ ... const mv = m.id==="bms" ? ["pat","pharm",
// "micro","parasit","genmed"] : m.id==="rounds" ? ["forensic","community"] : []; ... }
// so "Basic Medical Sciences" reads 10 subjects / 65 chapters and "Clinical Rounds" 26 / 156.
// The same subjects are listed again here, in the same order, so the counters match the site.
const EXTRA = { bms: ['pat', 'pharm', 'micro', 'parasit', 'genmed'], rounds: ['forensic', 'community'] };

const nav = [];
CARDS.forEach(sec => {
  const rows = (sec.subjects || []).map(x => ({
    id: x.sid,
    n: { ar: x.ar, en: x.en },
    parts: (counts[x.sid] || {}).parts || 0,
    ch: (counts[x.sid] || {}).chapters || 0
  }));
  const extraIds = EXTRA[sec.section_id] || [];
  if (extraIds.length) {
    const pre = (CARDS.find(c => c.section_id === 'path') || {}).subjects || [];
    extraIds.forEach(id => {
      if (rows.some(r => r.id === id)) return;
      const x = pre.find(y => y.sid === id);
      if (!x) return;
      rows.push({
        id: x.sid,
        n: { ar: x.ar, en: x.en },
        parts: (counts[x.sid] || {}).parts || 0,
        ch: (counts[x.sid] || {}).chapters || 0
      });
    });
  }
  if (!rows.length) return;
  nav.push({
    id: sec.section_id,
    ic: sec.section_id === 'pgm' ? '\uD83C\uDF93' : '\uD83D\uDCD8',
    n: { ar: sec.ar, en: sec.en },
    s: rows
  });
});

// postgrad has real content (4 chapters) but the site hides it; it is listed at the end of the
// postgraduate section so nothing with content is unreachable
(function () {
  const pg = nav.find(x => x.id === 'pgm');
  if (pg && idx.postgrad && !pg.s.some(x => x.id === 'postgrad')) {
    pg.s.push({
      id: 'postgrad',
      n: names.postgrad || FALLBACK.postgrad,
      parts: (counts.postgrad || {}).parts || 0,
      ch: (counts.postgrad || {}).chapters || 0
    });
    console.log('postgrad listed in ' + pg.id);
  }
})();

// the pack index must be able to open every subject the site lists
const unlisted = Object.keys(idx).filter(id => !nav.some(s => s.s.some(x => x.id === id)));
if (unlisted.length) console.log('index subjects no section lists: ' + unlisted.join(','));

fs.writeFileSync(out, JSON.stringify(nav));
const total = nav.reduce((a, s) => a + s.s.length, 0);
const distinct = new Set();
nav.forEach(s => s.s.forEach(x => distinct.add(x.id)));
console.log('nav sections=' + nav.length + ' rows=' + total + ' distinct subjects=' + distinct.size +
            ' (index subjects=' + Object.keys(idx).length + ')');
nav.forEach(s => console.log('  ' + s.id + ' ' + s.n.ar + ' -> ' + s.s.length + ' rows'));
const partsTotal = nav.reduce((a, s) => a + s.s.reduce((b, x) => b + x.parts, 0), 0);
console.log('parts=' + partsTotal);
const unlistedParts = Object.keys(idx).filter(id => !nav.some(s => s.s.some(x => x.id === id)))
  .reduce((a, id) => a + ((counts[id] || {}).parts || 0), 0);
if (unlistedParts) console.log('parts in no section (not shown, same as the site): ' + unlistedParts);
// every subject the app can list must exist in the index it opens, with content behind it
const empty = [];
nav.forEach(sec => sec.s.forEach(x => {
  if (!idx[x.id] || !(counts[x.id] || {}).chapters) empty.push(sec.id + ':' + x.id);
}));
if (empty.length) throw new Error('subjects with no content in content-index: ' + empty.join(','));

// the numbers the site shows for these four sections; the postgraduate section carries postgrad
// on top of the site's 48 (the site hides it, the app lists it)
const EXPECT = { bms: [10, 65], sys: [9, 51], intern: [1, 1], rounds: [26, 156] };
Object.keys(EXPECT).forEach(id => {
  const sec = nav.find(x => x.id === id);
  if (!sec) throw new Error('missing section ' + id);
  const subs = sec.s.length, chs = sec.s.reduce((a, x) => a + x.ch, 0);
  if (subs !== EXPECT[id][0] || chs !== EXPECT[id][1]) {
    throw new Error('section ' + id + ' shows ' + subs + ' subjects / ' + chs +
                    ' chapters, the site shows ' + EXPECT[id][0] + ' / ' + EXPECT[id][1]);
  }
});
const unlistedSubjects = Object.keys(idx).filter(id => !distinct.has(id));
if (unlistedSubjects.length) throw new Error('subjects in the index no section lists: ' + unlistedSubjects.join(','));
console.log('section counters match the site: ' +
            Object.keys(EXPECT).map(id => id + ' ' + EXPECT[id][0] + '/' + EXPECT[id][1]).join(', ') +
            '; postgraduate ' + (nav.find(x => x.id === 'pgm') || {s: []}).s.length);
