// Runs the art page's script against a stub DOM and prints the commands it draws, as JSON: {"commands": [[label, command], ...]}.
// The label is the line above a command ("All 66 rows · $3.00"), empty for the two commands for the whole list.
// test_art_page.py uses it: what the script draws is what a reader copies. Usage: node art_page_dom.js PAGE.html [STORAGE.json]
// STORAGE.json seeds the page's localStorage as {key: value}, as a reader's earlier ticks would (artSel: the ticked rows' keys).
const fs = require('fs');

const html = fs.readFileSync(process.argv[2], 'utf8');
const script = [...html.matchAll(/<script>([\s\S]*?)<\/script>/g)].map(m => m[1]).join('\n');
const byId = {};
const appended = [];

function element(id) {
  const e = {
    id, _html: '', textContent: '', children: [], dataset: {}, style: {}, hidden: false, disabled: false, className: '',
    setAttribute() {}, getAttribute() { return null; }, addEventListener() {}, querySelectorAll() { return []; },
    querySelector() { return null; }, closest() { return null; },
    classList: { add() {}, remove() {}, toggle() {}, contains() { return false; } },
    appendChild(child) { this.children.push(child); this._html += child._html; appended.push(child); return child; },
  };
  Object.defineProperty(e, 'innerHTML', {
    get() { return this._html; },
    set(value) { this._html = value; if (value === '') this.children.length = 0; },
  });
  return e;
}

global.document = {
  getElementById: id => byId[id] ||= element(id), createElement: tag => element(tag), querySelectorAll: () => [],
  addEventListener() {}, createRange: () => ({ selectNodeContents() {} }), body: element('body'),
};
global.window = global;
const seeded = process.argv[3] ? JSON.parse(fs.readFileSync(process.argv[3], 'utf8')) : {};
global.localStorage = { getItem: k => (k in seeded ? JSON.stringify(seeded[k]) : null), setItem() {} };
global.getSelection = () => ({ removeAllRanges() {}, addRange() {} });
global.navigator = { clipboard: { writeText() {} } };
(0, eval)(script);

const unescape = s => s.replace(/&quot;/g, '"').replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&amp;/g, '&');
const drawn = Object.values(byId).map(e => e._html).concat(appended.map(e => e._html)).join('\n');
const found = new Set();
for (const m of drawn.matchAll(/<div>(?:<div class="lbl">([^<]*)<\/div>)?<div class="cmd"><pre>([^<]*)<\/pre>/g))
  found.add(JSON.stringify([unescape(m[1] || ''), unescape(m[2])]));
console.log(JSON.stringify({ commands: [...found].map(s => JSON.parse(s)) }));
