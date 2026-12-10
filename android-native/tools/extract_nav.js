// Build the app's navigation table (sections -> subjects) from the site bundle.
//   node extract_nav.js <app.js> <content-index.json> <nav.json>
// Sections and their order come from the app's own DATA and ROUNDS tables; the postgraduate
// section is filled from the curriculum index. Every subject the index carries ends up in nav.
const fs = require('fs');

const src = fs.readFileSync(process.argv[2], 'utf8');
const index = JSON.parse(fs.readFileSync(process.argv[3], 'utf8'));
const out = process.argv[4];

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

const used = {};
const nav = [];
[DATA, ROUNDS].forEach(table => {
  table.forEach(sec => {
    const subs = (sec.s || []).map(x => x.id).filter(id => {
      if (used[id] || !(partCount[id] > 0)) return false;
      used[id] = true;
      return true;
    }).map(subj);
    if (subs.length) {
      nav.push({ id: sec.id, ic: sec.ic || '📘', n: { ar: sec.n.ar, en: sec.n.en }, s: subs });
    }
  });
});

const pg = Object.keys(idx).filter(id => id.indexOf('pg') === 0 && !used[id]).map(id => {
  used[id] = true;
  return subj(id);
});
if (pg.length) {
  nav.push({ id: 'pg', ic: '🎓', n: { ar: 'الدراسات العليا', en: 'Postgraduate' }, s: pg });
}

const missing = Object.keys(idx).filter(id => !used[id]);
if (missing.length) {
  const host = nav.filter(s => s.id === 'pgm')[0];
  const extra = missing.map(id => { used[id] = true; return subj(id); });
  if (host) host.s = host.s.concat(extra);
  else nav.push({ id: 'more', ic: '📚', n: { ar: 'مواد تانية', en: 'More subjects' }, s: extra });
}

fs.writeFileSync(out, JSON.stringify(nav));
const total = nav.reduce((a, s) => a + s.s.length, 0);
console.log('nav sections=' + nav.length + ' subjects=' + total + ' (index subjects=' + Object.keys(idx).length + ')');
if (nav.length < 4 || total < 60) throw new Error('nav looks wrong: ' + nav.length + ' sections, ' + total + ' subjects');
