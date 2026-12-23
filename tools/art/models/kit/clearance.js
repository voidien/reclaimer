#!/usr/bin/env node
// node clearance.js BODY PART [PART ...] [--game] [--n 16] [--bare] [--wear cogwheel_crown] [--socket pack] [--anim walk,run] [--max D]
// How near a part comes to the body it is on, in every animation: the nearest place of each, or how deep it goes in, with the two bones and the moment.
// BODY: a body of geo/entity with a body_rigs file. PART: a section with a model of its own (waker_pack; --socket: where it plugs in, the first of the
// rig's section_places without it), or a bone of the body and all that hangs on it (helm, boot_l), measured against the rest less the bone it hangs on.
// It reads the files `check.js` wrote (--game: the game's own). The body has a module on every mount (--bare: none), and the trim of --wear.
// Units are the body's file's; a block is 16 of them over the size class's scale. n moments of each animation; cubes, as solids; what a part touches at
// rest is told once, and in a move only when it goes deeper than that. Exit 1 when a part goes deeper than --max into anything it does not touch at rest.
const G = require("./geom.js"), V = require("./render.js"), B = require("./body.js");
/** Under this much, two cubes lie against each other and are not in each other. */
const TOUCH = 0.05;
const solids = (Q, T) => Q.boxes.map(b => ({ bone: b.bone, s: T ? G.solid(G.mul(T, b.s.M), b.s.o, b.s.size) : b.s })).map(b => ({ ...b, r: Math.hypot(...b.s.ax.map(a => a.h)) }));
/** The part's cubes and the body's at a moment: `anim` null is the body at rest. */
function stand(b, part, { socket, bare, wear }, anim, t) {
  const Q = V.gecko(b.R, `geo/entity/${b.id}.geo.json`, `textures/entity/${b.id}.png`, null, anim, t), own = B.within, file = `geo/section/${part}.geo.json`, from = [b.R, b.M].find(r => r.raw(file)); let body = solids(Q), mine;
  if (from) {
    const place = b.rig.section_places || {}, at = socket || Object.keys(place)[0]; if (!place[at]) throw new Error(`${b.id} has no place for a section${at ? " at " + at : ""}`); const hatch = (b.rig.when_empty || {})[at] || [];
    mine = solids(V.gecko(from, file, `textures/entity/body/${part}.png`, null), B.placed(b.geo, Q.mats, place[at])); body = body.filter(c => !own(b.geo.bones, c.bone).some(n => hatch.includes(n)));
  } else {
    if (!b.geo.bones.some(q => q.name === part)) throw new Error(`no section ${part}, and ${b.id} has no bone of that name; its bones: ${b.geo.bones.map(q => q.name).join(" ")}`);
    const up = holder(b, part); mine = body.filter(c => own(b.geo.bones, c.bone).includes(part)); body = body.filter(c => !own(b.geo.bones, c.bone).includes(part) && c.bone !== up);
  }
  if (!bare) for (const { what, m, T, Q: on } of B.modules(b, Q.mats, wear)) {
    if (!from && own(b.geo.bones, m.bone).includes(part)) continue; // it goes along with the part
    for (const c of solids({ boxes: on.boxes.filter(q => !m.part || q.bone === m.part) }, T)) body.push({ ...c, bone: `${what} on ${m.bone}` });
  }
  const seen = c => c.r > 1e-3 && c.s.ax.every(a => a.h > 1e-4 || c.r > 0.02); return { mine: mine.filter(seen), body: body.filter(seen) };
}
/** The nearest bone with cubes that `part` hangs on: the two meet in a joint. */
const holder = (b, part) => B.within(b.geo.bones, part).slice(1).find(n => (b.geo.bones.find(q => q.name === n).cubes || []).length);
/** The least gap of each pair of bones, "of the part|of the body", with what stands no nearer than another pair left rough: `rest` pairs, known to touch, do not count as near. */
function gaps({ mine, body }, rest = {}) {
  const pairs = {}; let least = Infinity;
  for (const m of mine) for (const o of body) {
    const k = m.bone + "|" + o.bone, far = k in rest ? 0 : Math.max(least, 0); if (G.len(G.sub(m.s.mid, o.s.mid)) - m.r - o.r > far) continue;
    const d = G.gap(m.s, o.s, far); if (!(k in rest) && d < least) least = d; if (!(k in pairs) || d < pairs[k]) pairs[k] = d;
  } return pairs;
}
/** Measures one part of a body: { rest: pairs that touch at rest, moves: [{ name, near: { d, pair, t }, into: [{ d, pair, t }] }] }, deepest first. */
function measure(b, part, o = {}) {
  const n = o.n || 16, rest = Object.fromEntries(Object.entries(gaps(stand(b, part, o, null, 0))).filter(([, d]) => d < TOUCH)), moves = [];
  for (const [full, a] of Object.entries(b.A)) {
    const name = full.split(".").at(-1); if (o.anim && !o.anim.includes(name)) continue; const worst = {}, whole = B.over(b.A, a);
    for (let i = 0; i < n; i++) { const t = a.animation_length * i / n; for (const [pair, d] of Object.entries(gaps(stand(b, part, o, whole, t), rest))) if (!worst[pair] || d < worst[pair].d) worst[pair] = { d, pair, t }; }
    const all = Object.values(worst).sort((x, y) => x.d - y.d); moves.push({ name, near: all.find(w => !(w.pair in rest)), into: all.filter(w => w.d < -TOUCH && (!(w.pair in rest) || w.d < rest[w.pair] - TOUCH)) });
  } return { rest, moves };
}
/** The report of one part, and how deep it goes into what it does not touch at rest. */
function report(b, part, o) {
  const { rest, moves } = measure(b, part, o), says = p => p.replace("|", " and "), up = !b.R.raw(`geo/section/${part}.geo.json`) && !b.M.raw(`geo/section/${part}.geo.json`) && holder(b, part), lines = [`${part} on ${b.id}` + (up ? ` (not measured against ${up}, which it hangs on)` : "")];
  for (const [p, d] of Object.entries(rest).sort((x, y) => x[1] - y[1])) lines.push(`  at rest ${says(p)}: ${d < -TOUCH ? (-d).toFixed(2) + " in" : "touch"}`); let deep = 0;
  for (const { name, near, into } of moves) {
    if (near) deep = Math.max(deep, -near.d);
    if (!into.length) lines.push(`  ${name.padEnd(13)} clear${near ? `, ${Math.max(0, near.d).toFixed(2)} at the nearest: ${says(near.pair)} at ${near.t.toFixed(2)} s` : ""}`);
    into.forEach((w, i) => lines.push(`  ${(i ? "" : name).padEnd(13)} ${(-w.d).toFixed(2)} in: ${says(w.pair)} at ${w.t.toFixed(2)} s${w.pair in rest ? " (touch at rest)" : ""}`));
  } return { lines, deep };
}
if (require.main === module) {
  const args = process.argv.slice(2), opt = (n, d) => { const i = args.indexOf("--" + n); return i < 0 ? d : args.splice(i, 2)[1]; }, flag = n => { const i = args.indexOf("--" + n); if (i >= 0) args.splice(i, 1); return i >= 0; }, list = s => s && s.split(",").filter(Boolean);
  const o = { n: +opt("n", 16), socket: opt("socket"), wear: list(opt("wear", "")) || [], anim: list(opt("anim")), bare: flag("bare") }, max = opt("max"), game = flag("game"), [id, ...parts] = args, stray = args.find(a => a.startsWith("--"));
  if (stray || !parts.length || !(o.n >= 1) || (max !== undefined && !(+max >= 0))) { console.error((stray ? `no option ${stray}\n` : "") + "node clearance.js BODY PART [PART ...] [--game] [--n 16] [--bare] [--wear TRIM,...] [--socket S] [--anim A,...] [--max D]"); process.exit(2); }
  try {
    const b = B.open(id, game); if (!b.rig) throw new Error(`no body_rigs file names ${id}`); const names = Object.keys(b.A).map(k => k.split(".").at(-1)), lost = (o.anim || []).find(a => !names.includes(a)); if (lost) throw new Error(`${id} has no animation ${lost}; it has ${names.join(" ")}`);
    for (const part of parts) { const r = report(b, part, o); console.log(r.lines.join("\n")); if (max !== undefined && r.deep > +max) { console.log(`  too deep: ${r.deep.toFixed(2)}, ${max} is allowed`); process.exitCode = 1; } }
  } catch (e) { console.error(e.message); process.exit(2); }
}
module.exports = { measure, report };
