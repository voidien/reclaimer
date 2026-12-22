#!/usr/bin/env node
// node check.js ID|GLOB|KIND/GLOB ...: builds each spec, checks it, writes the game's files and its still. Exit 1 if any is refused.
// A refused model writes no game files (and takes its old ones away); its still is drawn anyway when it can be, marked "refused".
// Each run touches only the files of the ids it was given, and writes each whole (a temporary name of its own, then a rename), so many may run at once.
const fs = require("fs"), path = require("path"), K = require("./kit.js"), X = require("./export.js"), V = require("./render.js");
const HOME = path.resolve(__dirname, ".."), ROOT = path.resolve(HOME, "../../.."), WORK = ROOT + "/build/model-kit", OUT = WORK + "/out", GAME = ROOT + "/src/main/resources/assets/void_reclaimer", KINDS = ["module", "section", "block", "entity"];
const rx = g => new RegExp("^" + g.replace(/[.+^${}()|[\]\\]/g, "\\$&").replace(/\*/g, ".*").replace(/\?/g, ".") + "$");
/** Specs that fit the patterns: [kind, id, file]. A file whose name starts with _ is shared code, not a model. */
function find(pats) { const all = KINDS.flatMap(k => { const d = `${HOME}/specs/${k}`; return fs.existsSync(d) ? fs.readdirSync(d).filter(f => f.endsWith(".js") && f[0] !== "_").sort().map(f => [k, f.slice(0, -3), `${d}/${f}`]) : []; }); return pats.length ? all.filter(([k, id]) => pats.some(p => { const [a, b] = p.includes("/") ? p.split("/") : ["*", p]; return rx(a).test(k) && rx(b).test(id); })) : []; }
const write = (f, b) => { fs.mkdirSync(path.dirname(f), { recursive: true }); const t = `${f}.${process.pid}.${Math.random().toString(36).slice(2, 8)}.part`; fs.writeFileSync(t, b); fs.renameSync(t, f); };
/** home: where an entity's files live, "entity" or "block" (its spec's `home`). */
const paths = (k, id, parts, home = "entity") => k === "block" ? [`models/block/${id}.json`, ...parts.map(p => `models/block/${id}_${p}.json`), `textures/block/${id}.png`, `textures/block/${id}_particle.png`] : k === "module" || k === "section" ? [`geo/${k}/${id}.geo.json`, `animations/${k}/${id}.animation.json`, `textures/entity/body/${id}.png`, `textures/entity/body/${id}_accent.png`] : [`geo/${home}/${id}.geo.json`, `animations/${home}/${id}.animation.json`, `textures/${home}/${id}.png`, `textures/${home}/${id}_paint.png`, `body_rigs/${id}.json`];
/** Do the files hold what the spec says? Every face's corners, and the colour at each of its texels, from the exporter's own reading back. */
function same(m, Q) {
  const G = require("./geom.js"), S = G.solids(m, G.boneMats(m)), bad = [], key = p => p.map(v => Math.round(v * 100)).join(), at = new Map(); for (const q of Q) { const k = q.p.map(key).sort().join("|"); (at.get(k) || at.set(k, []).get(k)).push(q); }
  for (const s of S) for (const f in s.c.faces) { const F = s.c.faces[f]; if (F.buried) continue; const P = G.corners(s, f), n = G.dir(s.M, G.SIDES[f][4]), near = (a, b) => G.len(G.sub(a, b)) < 0.03, q = Q.find(q => G.dot(q.n, n) > 0.99 && P.every(p => q.p.some(r => near(p, r))));
    if (!q) { bad.push(`${s.c.name} ${f}: not in the file where the spec has it`); continue; } const uv = P.map(p => q.uv[q.p.findIndex(r => near(p, r))]);
    let off = 0; F.t.forEach((t, i) => { const u = (i % F.w + 0.5) / F.w, v = (Math.floor(i / F.w) + 0.5) / F.h, x = [0, 1].map(k => (uv[0][k] * (1 - u) + uv[1][k] * u) * (1 - v) + (uv[3][k] * (1 - u) + uv[2][k] * u) * v), o = (Math.floor(x[1] * q.tex.h) * q.tex.w + Math.floor(x[0] * q.tex.w)) * 4; if (t ? t.rgb.some((c, k) => c !== q.tex.px[o + k]) : q.tex.px[o + 3] !== 0) off++; }); if (off) bad.push(`${s.c.name} ${f}: ${off} of ${F.t.length} texels are not the paint of the spec`); }
  return bad;
}
function one(kind, id, file, shipped) {
  const t0 = Date.now(), log = [], still = `${WORK}/stills/${kind}/${id}.png`; let m, r;
  try { if (!/^[a-z0-9_]+$/.test(id)) throw new Error("the file's name is the id: a-z 0-9 _"); const spec = require(file); m = K.run(spec, id, kind); r = X.build(m); } catch (e) { r = { files: null, errors: [e.message + (/kit\/|specs\//.test(e.stack || "") && !(e.message || "").includes("have") ? "  (" + (e.stack.split("\n").find(l => l.includes("/specs/")) || "").trim() + ")" : "")], warnings: [] }; }
  const home = m && m.spec.home, parts = m ? m.bones.filter(b => b.part).map(b => b.name) : [], anims = m && kind !== "block" ? Object.entries(m.anim).filter(([, a]) => a.length > 0).map(([n, a]) => [n, a.length, a.yaw]) : [];
  if (r.files) { const mem = V.reader(r.files); mem.parts = parts; r.errors.push(...same(m, V.load(mem, kind, id))); }
  const ok = !r.errors.length;
  if (ok) { for (const p of new Set([...paths(kind, id, parts, home), ...Object.keys(r.files)])) if (r.files[p]) write(`${OUT}/${p}`, r.files[p]); else fs.rmSync(`${OUT}/${p}`, { force: true }); const disk = V.reader(OUT); disk.parts = parts; write(still, V.still(disk, kind, id, { shipped, anims })); }
  else { for (const p of paths(kind, id, parts, home)) fs.rmSync(`${OUT}/${p}`, { force: true }); fs.rmSync(still, { force: true }); if (r.files) try { const mem = V.reader(r.files); mem.parts = parts; write(still, V.still(mem, kind, id, { shipped, anims: [], failed: true })); } catch (e) { log.push("  no still: " + e.message); } }
  const i = r.info || {}; console.log(`${ok ? "OK     " : "REFUSED"} ${kind}/${id}` + (i.size ? `  ${i.size.map(v => v.toFixed(1)).join(" x ")} units, ${i.cubes} cubes, ${i.faces} faces, ${i.sheet ? `sheet ${i.sheet.join("x")} ${Math.round(i.fill * 100)}% full, ${Math.round(i.glow * 100)}% glows` : ""}` : "") + `, ${Date.now() - t0} ms`);
  for (const e of r.errors) console.log("  refused: " + e); for (const w of r.warnings) console.log("  look at: " + w); log.forEach(l => console.log(l)); if (r.files || ok) console.log("  still: " + still);
  return ok;
}
if (require.main === module) {
  const args = process.argv.slice(2).filter(a => a[0] !== "-"), list = find(args); if (!list.length) { console.error(args.length ? "no spec fits " + args.join(" ") : "node check.js ID|GLOB|KIND/GLOB ..."); process.exit(2); }
  const shipped = V.reader(GAME); process.exitCode = list.map(([k, id, f]) => one(k, id, f, shipped)).every(Boolean) ? 0 : 1;
}
module.exports = { find, one, same, write, HOME, ROOT, WORK, OUT, GAME, KINDS };
