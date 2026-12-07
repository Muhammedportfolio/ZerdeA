#!/usr/bin/env node
/*
 * Учебное описание ZerdeAI (RU).
 * Статически проверяет покрытие переводов. Не запускает пользовательский интерфейс и не обращается к ИИ.
 * Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
 */
'use strict';
// Static audit only: never runs app.js, calls a provider, or reads user data.
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const root = path.resolve(__dirname, '..');
const source = fs.readFileSync(path.join(root, 'web/app.js'), 'utf8');
const dictionary = { kk: {}, en: {} };
const cyrillic = /[А-Яа-яЁёӘәҒғҚқҢңӨөҰұҮүҺһІі]/;
const stringPattern = "(?:'(?:[^'\\\\]|\\\\.)*'|\"(?:[^\"\\\\]|\\\\.)*\")";

function balanced(text, from) {
  let depth = 0, quote = '', escaped = false;
  for (let i = from; i < text.length; i++) {
    const c = text[i];
    if (quote) {
      if (escaped) escaped = false;
      else if (c === '\\') escaped = true;
      else if (c === quote) quote = '';
      continue;
    }
    if (c === '"' || c === "'") { quote = c; continue; }
    if (c === '{') depth++;
    else if (c === '}' && --depth === 0) return text.slice(from, i + 1);
  }
  throw Error('Unclosed dictionary object');
}

function readDictionaries(text) {
  const matches = [];
  for (const expression of [/(?:var|let|const)\s+(kk|en)\s*=\s*\{/g, /Object\.assign\(\s*(kk|en)\s*,\s*\{/g]) {
    let match;
    while ((match = expression.exec(text))) matches.push({ offset: match.index, language: match[1] });
  }
  // Preserve source order when dictionaries overwrite individual entries.
  matches.sort((a, b) => a.offset - b.offset).forEach(match => {
    const object = balanced(text, text.indexOf('{', match.offset));
    const value = vm.runInNewContext('(' + object + ')', {}, { timeout: 1000 });
    Object.assign(dictionary[match.language], value);
  });
  const assignment = new RegExp('\\b(kk|en)\\s*\\[\\s*(' + stringPattern + ')\\s*\\]\\s*=\\s*(' + stringPattern + ')', 'g');
  let match;
  while ((match = assignment.exec(text))) dictionary[match[1]][literal(match[2])] = literal(match[3]);
}

function literal(code) { return vm.runInNewContext(code, {}, { timeout: 1000 }); }
function lineAt(offset) { return source.slice(0, offset).split('\n').length; }

// Returns source expressions for call arguments, respecting nested expressions and strings.
function argumentsAt(from) {
  const args = []; let start = from, depth = 0, quote = '', escaped = false;
  for (let i = from; i < source.length; i++) {
    const c = source[i];
    if (quote) {
      if (escaped) escaped = false;
      else if (c === '\\') escaped = true;
      else if (c === quote) quote = '';
      continue;
    }
    if (c === '"' || c === "'" || c === '`') { quote = c; continue; }
    if ('([{'.includes(c)) depth++;
    else if (c === ')' && depth === 0) { args.push(source.slice(start, i)); return args; }
    else if (')]}'.includes(c)) depth--;
    else if (c === ',' && depth === 0) { args.push(source.slice(start, i)); start = i + 1; }
  }
  return args;
}

readDictionaries(source);
readDictionaries(fs.readFileSync(path.join(root, 'web/i18n-legacy.js'), 'utf8'));
// This standalone file contains only a static entries array and assignment loop.
vm.runInNewContext(fs.readFileSync(path.join(root, 'web/i18n-modern.js'), 'utf8'),
  { kk: dictionary.kk, en: dictionary.en, window: {}, lang: 'en' }, { timeout: 1000 });

const keys = new Set([...Object.keys(dictionary.kk), ...Object.keys(dictionary.en)]);
const usages = [], calls = /\b(t|title|btn|inp|ta|select|preferenceToggle)\s*\(/g;
let call;
while ((call = calls.exec(source))) {
  const args = argumentsAt(calls.lastIndex);
  const candidates = call[1] === 'title' ? args.slice(0, 2) : call[1] === 'preferenceToggle' ? args.slice(1, 2) : args.slice(0, 1);
  for (const expression of candidates) {
    const literals = new RegExp(stringPattern, 'g'); let match;
    while ((match = literals.exec(expression))) {
      const key = literal(match[0]);
      if (!cyrillic.test(key)) continue;
      keys.add(key); usages.push({ key, helper: call[1], line: lineAt(call.index) });
    }
  }
}

const missing = Object.fromEntries(['kk', 'en'].map(language => [language,
  [...keys].filter(key => typeof dictionary[language][key] !== 'string' || !dictionary[language][key].trim()).sort()]));
const rawBranches = [];
const branches = new RegExp("lang\\s*===?\\s*['\"]kk['\"]\\s*\\?\\s*(" + stringPattern + ")\\s*:\\s*(" + stringPattern + ')', 'g');
let branch;
while ((branch = branches.exec(source))) {
  const kk = literal(branch[1]), other = literal(branch[2]);
  if (cyrillic.test(kk) || cyrillic.test(other)) rawBranches.push({ line: lineAt(branch.index), kazakh: kk, other });
}
const rawDirectUi = [];
const direct = new RegExp("(?:\\.(?:textContent|placeholder|title)\\s*=\\s*|\\b(?:Error|alert|confirm|prompt|toast)\\s*\\(\\s*)(" + stringPattern + ')', 'g');
let raw;
while ((raw = direct.exec(source))) {
  const text = literal(raw[1]);
  if (cyrillic.test(text)) rawDirectUi.push({ line: lineAt(raw.index), text });
}

const report = {
  generatedAt: new Date().toISOString(),
  files: ['web/app.js', 'web/i18n-legacy.js', 'web/i18n-modern.js'],
  scope: 'All dictionary keys plus Cyrillic literal UI keys in t, title (both text arguments), btn, inp, ta, select, preferenceToggle, including conditional argument literals.',
  exclusions: ['User-authored content and built-in learning material', 'Dynamic server/provider/compiler messages', 'Native JavaFX desktop and installer text', 'Runtime DOM execution and visual translation correctness', 'UI text computed without a literal or dictionary entry'],
  dictionaryCounts: { kk: Object.keys(dictionary.kk).length, en: Object.keys(dictionary.en).length },
  auditedKeyCount: keys.size,
  literalUsageCount: usages.length,
  uniqueLiteralKeyCount: new Set(usages.map(usage => usage.key)).size,
  missing,
  rawKazakhRussianStringBranches: rawBranches,
  rawDirectUiCandidates: rawDirectUi,
  keys: [...keys].sort(),
  usages,
  passed: !missing.kk.length && !missing.en.length && !rawBranches.length && !rawDirectUi.length
};
const output = path.resolve(root, process.argv[2] || 'verification/I18N_COVERAGE_2026-12-01.json');
fs.mkdirSync(path.dirname(output), { recursive: true });
fs.writeFileSync(output, JSON.stringify(report, null, 2) + '\n');
console.log(JSON.stringify({ output: path.relative(root, output), auditedKeys: report.auditedKeyCount,
  dictionaries: report.dictionaryCounts, literalUsages: report.literalUsageCount,
  missing: { kk: missing.kk.length, en: missing.en.length }, rawKazakhRussian: rawBranches.length,
  rawDirectUi: rawDirectUi.length, passed: report.passed }, null, 2));
if (!report.passed) process.exitCode = 1;
