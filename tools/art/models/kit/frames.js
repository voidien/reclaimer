#!/usr/bin/env node
// node frames.js ID OUTDIR [ANIMATION ...] [--n 8] [--cell 190] [--views 0,90,-32,148] [--paint RRGGBB] [--bare] [--game] [--by geo/block/helm] [--size 0.68] [--wear brass_trim,cogwheel_crown]
//          [--section SOCKET=ID] [--without BONE,BONE] [--only BONE]
// Contact sheets of a body rig's animations, one picture each: a row a view (degrees: 0 the front, 90 its left side, 148 the back), n frames of one cycle,
// on a ground line. Drawn from the files `check.js` wrote (--game: the game's own), with a module on every mount of its body_rigs file (--bare: none).
// --section: a section with a model of its own at the place the rig names for that socket (its section_places), the bones of its when_empty hidden;
// --without: less these bones of it and what hangs on them; --only: just that bone of it and what hangs on it.
// --wear: trim, each at the place the rig writes for it. --paint: the paint layer over it in that colour. --by: another model of the game beside it in the same place, as a chair to
// sit on (geo/block/helm, or a block's own models/block/uplink_seat). --size: the size class's scale of the body, 1 without: the chair is drawn that much bigger, and as
// low under it as a rider of that size sits (vanilla: 0.6 of a block over the seat's floor, less 0.6 times its scale).
const fs = require("fs"), path = require("path"), G = require("./geom.js"), V = require("./render.js"), C = require("./check.js");
const args = process.argv.slice(2), opt = (n, d) => { const i = args.indexOf("--" + n); return i < 0 ? d : args.splice(i, 2)[1]; }, flag = n => { const i = args.indexOf("--" + n); if (i >= 0) args.splice(i, 1); return i >= 0; };
const n = +opt("n", 8), cell = +opt("cell", 190), views = opt("views", "0,90,-32,148").split(",").map(Number), paint = opt("paint"), by = opt("by"), size = +opt("size", 1), wear = (opt("wear") || "").split(",").filter(Boolean), section = opt("section"), without = opt("without", "").split(",").filter(Boolean), alone = opt("only"), bare = flag("bare"), game = flag("game"), [id, dir, ...only] = args;
if (!id || !dir) { console.error("node frames.js ID OUTDIR [ANIMATION ...]"); process.exit(2); }
const R = V.reader(game ? C.GAME : C.OUT), M = V.reader(C.GAME), home = (game ? C.GAME : C.OUT) + "/body_rigs", rig = fs.existsSync(home) && fs.readdirSync(home).map(f => R.json("body_rigs/" + f)).find(r => r.model.endsWith(`/${id}.geo.json`)), geo = R.json(`geo/entity/${id}.geo.json`)["minecraft:geometry"][0], A = R.json(`animations/entity/${id}.animation.json`).animations;
/** What stands on a mount when nothing says otherwise. */
const STAND = { thruster: "thruster_mk2", storage: "storage_mk2", sensor: "dust_sensor", tool: "mechanical_drill", cosmetic: "running_lights", core: "core_mk2", utility: "uplink_module" };
const H = m => { const s = [-1, 1, -1]; return m.map((v, i) => i % 4 === 3 ? v * s[i >> 2] : v * s[i >> 2] * s[i % 4]); };
function painted(tex) { if (!paint) return tex; const p = R.tex(`textures/entity/${id}_paint.png`), col = [0, 2, 4].map(i => parseInt(paint.substr(i, 2), 16)), px = Buffer.from(tex.px); for (let i = 0; i < px.length; i += 4) if (p.px[i + 3]) for (let k = 0; k < 3; k++) px[i + k] = p.px[i + k] * col[k] / 255; return { ...tex, px }; }
const skin = painted(R.tex(`textures/entity/${id}.png`));
/** A bone and all it hangs on. */
const within = (bones, n) => { const out = []; for (let b = bones.find(q => q.name === n); b; b = bones.find(q => q.name === b.parent)) out.push(b.name); return out; };
/** Where a mount or a section's place of the rig stands. */
function placed(Q, m, mats = Q.mats) { const p = geo.bones.find(b => b.name === m.bone).pivot, o = m.offset || [0, 0, 0], s = m.scale || 1, at = H(mats[m.bone]), T = G.mul(at, G.turn([0, 0, 0], [0, m.yaw || 0, 0], [s, s, s])), to = G.put(at, [p[0] + o[0], p[1] + o[1], -p[2] - o[2]]); [0, 1, 2].forEach(i => { T[i * 4 + 3] = to[i]; }); return T; }
/** The rig at a moment of an animation, with its modules, as quads. */
function at(anim, t) {
  let Q = V.gecko(R, `geo/entity/${id}.geo.json`, `textures/entity/${id}.png`, null, anim, t); for (const q of Q) q.tex = skin; const mats = Q.mats;
  if (section) { // plugged in as BodyPartsLayer.renderSpecSections does
    const [socket, what] = section.split("="), m = rig.section_places[socket], file = `geo/section/${what}.geo.json`, from = R.raw(file) ? R : M, bones = from.json(file)["minecraft:geometry"][0].bones, own = n => within(bones, n), hatch = (rig.when_empty || {})[socket] || [];
    const T = placed(Q, m); Q = Q.filter(q => !within(geo.bones, q.bone).some(b => hatch.includes(b)));
    for (const q of V.gecko(from, file, `textures/entity/body/${what}.png`, `textures/entity/body/${what}_accent.png`)) if (!own(q.bone).some(b => without.includes(b)) && (!alone || own(q.bone).includes(alone))) Q.push({ ...q, p: q.p.map(v => G.put(T, v)), n: G.dir(T, q.n) });
  }
  if (bare || !rig) return Q;
  for (const [name, m] of Object.entries(rig.mounts || {})) {
    const [on, item] = name.split(":"), what = item || STAND[name.match(/mount_([a-z]+)_/)[1]]; if (item && (!wear.includes(item) || !on.startsWith("mount_"))) continue;
    const file = `geo/module/${what}.geo.json`; if (!M.raw(file)) continue;
    const T = placed(Q, m, mats);
    if (G.dot(...[0, 1].map(() => G.dir(T, [0, 1, 0]))) < 1e-6) continue;
    for (const q of V.gecko(M, file, `textures/entity/body/${what}.png`, `textures/entity/body/${what}_accent.png`)) if (!m.part || q.bone === m.part) Q.push({ ...q, p: q.p.map(v => G.put(T, v)), n: G.dir(T, q.n) });
  }
  return Q;
}
/** A bone's channels held at their first key. */
const first = b => Object.fromEntries(Object.entries(b).map(([c, k]) => [c, { 0: Object.entries(k).sort((x, y) => x[0] - y[0])[0][1] }]));
const beside = (!by ? [] : by.startsWith("models/") ? V.java(M, [by + ".json"]) : V.gecko(M, by + ".geo.json", by.replace("geo/", "textures/") + ".png", null)).map(q => ({ ...q, p: q.p.map(v => [v[0] / size, (v[1] - 9.6 * (1 - size)) / size, v[2] / size]) }));
fs.mkdirSync(dir, { recursive: true });
for (const [name, a] of Object.entries(A)) {
  const short = name.split(".").at(-1), over = Object.values(A)[0]; // a move of one arm is drawn over the first animation, as a layer is
  const full = { ...a, bones: { ...Object.fromEntries(Object.keys(over.bones).map(b => [b, first(over.bones[b])])), ...a.bones } }; if (only.length && !only.includes(short)) continue; const ch = Math.round(cell * 1.15), pg = new V.Page(n * cell, views.length * ch), scale = cell / 41;
  for (let i = 0; i < n; i++) { const t = a.animation_length * i / n, Q = at(full, t).concat(beside); views.forEach((yaw, r) => { const x = i * cell, y = r * ch, clip = [x, y, cell, ch]; pg.rect(...clip, V.BG[(i + r) % 2]); const v = { yaw, pitch: 8, x: x + cell / 2, y: y + ch * 0.87, mid: [0, 0, 0], scale, clip }; pg.draw(Q, v); pg.outline(v, [90, 60, 46], [[-14, 0, -14], [14, 0, 14]]); pg.text(x + 5, y + 5, r ? "" : `${i ? "" : short + " "}${t.toFixed(2)}`); }); }
  const out = path.join(dir, `${id}_${short}.png`); fs.writeFileSync(out, pg.save()); console.log(out);
}
