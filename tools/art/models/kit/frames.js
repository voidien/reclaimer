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
const fs = require("fs"), path = require("path"), G = require("./geom.js"), V = require("./render.js"), B = require("./body.js"), { within } = B;
const args = process.argv.slice(2), opt = (n, d) => { const i = args.indexOf("--" + n); return i < 0 ? d : args.splice(i, 2)[1]; }, flag = n => { const i = args.indexOf("--" + n); if (i >= 0) args.splice(i, 1); return i >= 0; };
const n = +opt("n", 8), cell = +opt("cell", 190), views = opt("views", "0,90,-32,148").split(",").map(Number), paint = opt("paint"), by = opt("by"), size = +opt("size", 1), wear = (opt("wear") || "").split(",").filter(Boolean), section = opt("section"), without = opt("without", "").split(",").filter(Boolean), alone = opt("only"), bare = flag("bare"), game = flag("game"), [id, dir, ...only] = args;
if (!id || !dir) { console.error("node frames.js ID OUTDIR [ANIMATION ...]"); process.exit(2); }
const body = B.open(id, game), { R, M, rig, geo, A } = body;
function painted(tex) { if (!paint) return tex; const p = R.tex(`textures/entity/${id}_paint.png`), col = [0, 2, 4].map(i => parseInt(paint.substr(i, 2), 16)), px = Buffer.from(tex.px); for (let i = 0; i < px.length; i += 4) if (p.px[i + 3]) for (let k = 0; k < 3; k++) px[i + k] = p.px[i + k] * col[k] / 255; return { ...tex, px }; }
const skin = painted(R.tex(`textures/entity/${id}.png`));
/** The rig at a moment of an animation, with its modules, as quads. */
function at(anim, t) {
  let Q = V.gecko(R, `geo/entity/${id}.geo.json`, `textures/entity/${id}.png`, null, anim, t); for (const q of Q) q.tex = skin; const mats = Q.mats;
  if (section) { // plugged in as BodyPartsLayer.renderSpecSections does
    const [socket, what] = section.split("="), m = rig.section_places[socket], file = `geo/section/${what}.geo.json`, from = R.raw(file) ? R : M, bones = from.json(file)["minecraft:geometry"][0].bones, own = n => within(bones, n), hatch = (rig.when_empty || {})[socket] || [];
    const T = B.placed(geo, mats, m); Q = Q.filter(q => !within(geo.bones, q.bone).some(b => hatch.includes(b)));
    for (const q of V.gecko(from, file, `textures/entity/body/${what}.png`, `textures/entity/body/${what}_accent.png`)) if (!own(q.bone).some(b => without.includes(b)) && (!alone || own(q.bone).includes(alone))) Q.push({ ...q, p: q.p.map(v => G.put(T, v)), n: G.dir(T, q.n) });
  }
  if (bare || !rig) return Q;
  for (const { m, T, Q: on } of B.modules(body, mats, wear)) for (const q of on) if (!m.part || q.bone === m.part) Q.push({ ...q, p: q.p.map(v => G.put(T, v)), n: G.dir(T, q.n) });
  return Q;
}
const beside = (!by ? [] : by.startsWith("models/") ? V.java(M, [by + ".json"]) : V.gecko(M, by + ".geo.json", by.replace("geo/", "textures/") + ".png", null)).map(q => ({ ...q, p: q.p.map(v => [v[0] / size, (v[1] - 9.6 * (1 - size)) / size, v[2] / size]) }));
fs.mkdirSync(dir, { recursive: true });
for (const [name, a] of Object.entries(A)) {
  const short = name.split(".").at(-1); if (only.length && !only.includes(short)) continue;
  const full = B.over(A, a), ch = Math.round(cell * 1.15), pg = new V.Page(n * cell, views.length * ch), scale = cell / 41;
  for (let i = 0; i < n; i++) { const t = a.animation_length * i / n, Q = at(full, t).concat(beside); views.forEach((yaw, r) => { const x = i * cell, y = r * ch, clip = [x, y, cell, ch]; pg.rect(...clip, V.BG[(i + r) % 2]); const v = { yaw, pitch: 8, x: x + cell / 2, y: y + ch * 0.87, mid: [0, 0, 0], scale, clip }; pg.draw(Q, v); pg.outline(v, [90, 60, 46], [[-14, 0, -14], [14, 0, 14]]); pg.text(x + 5, y + 5, r ? "" : `${i ? "" : short + " "}${t.toFixed(2)}`); }); }
  const out = path.join(dir, `${id}_${short}.png`); fs.writeFileSync(out, pg.save()); console.log(out);
}
