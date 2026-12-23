// A body as the game stands it: its rig file, where the rig puts a mount or a section, and what an animation played alone holds of the first one.
// Shared by frames.js, which draws it, and clearance.js, which measures it.
const fs = require("fs"), G = require("./geom.js"), V = require("./render.js"), C = require("./check.js");
/** What stands on a mount when nothing says otherwise. */
const STAND = { thruster: "thruster_mk2", storage: "storage_mk2", sensor: "dust_sensor", tool: "mechanical_drill", cosmetic: "running_lights", core: "core_mk2", utility: "uplink_module" };
const H = m => { const s = [-1, 1, -1]; return m.map((v, i) => i % 4 === 3 ? v * s[i >> 2] : v * s[i >> 2] * s[i % 4]); };
/** A bone and all it hangs on. */
const within = (bones, n) => { const out = []; for (let b = bones.find(q => q.name === n); b; b = bones.find(q => q.name === b.parent)) out.push(b.name); return out; };
const need = (R, f) => { const j = R.json(f); if (!j) throw new Error(`no ${f}: export the body with check.js, or give --game`); return j; };
/** A body's files: the ones `check.js` wrote, or the game's own; what they do not have of a section or a module is the game's. */
function open(id, game) {
  const R = V.reader(game ? C.GAME : C.OUT), home = (game ? C.GAME : C.OUT) + "/body_rigs", rig = fs.existsSync(home) && fs.readdirSync(home).map(f => R.json("body_rigs/" + f)).find(r => r.model.endsWith(`/${id}.geo.json`));
  return { id, R, M: V.reader(C.GAME), rig, geo: need(R, `geo/entity/${id}.geo.json`)["minecraft:geometry"][0], A: need(R, `animations/entity/${id}.animation.json`).animations };
}
/** Where a mount or a section's place of the rig stands, with the bones at `mats`. */
function placed(geo, mats, m) { const p = geo.bones.find(b => b.name === m.bone).pivot, o = m.offset || [0, 0, 0], s = m.scale || 1, at = H(mats[m.bone]), T = G.mul(at, G.turn([0, 0, 0], [0, m.yaw || 0, 0], [s, s, s])), to = G.put(at, [p[0] + o[0], p[1] + o[1], -p[2] - o[2]]); [0, 1, 2].forEach(i => { T[i * 4 + 3] = to[i]; }); return T; }
/** The modules on a body, each where it stands: on every mount what STAND says, and the trim of `wear` at the place the rig writes for it. */
function modules(b, mats, wear = []) {
  const out = []; for (const [name, m] of Object.entries(b.rig.mounts || {})) {
    const [on, item] = name.split(":"), what = item || STAND[name.match(/mount_([a-z]+)_/)[1]]; if (item && (!wear.includes(item) || !on.startsWith("mount_"))) continue;
    if (!b.M.raw(`geo/module/${what}.geo.json`)) continue; const T = placed(b.geo, mats, m); if (G.dot(...[0, 1].map(() => G.dir(T, [0, 1, 0]))) < 1e-6) continue;
    const Q = V.gecko(b.M, `geo/module/${what}.geo.json`, `textures/entity/body/${what}.png`, `textures/entity/body/${what}_accent.png`); out.push({ what, m, T, Q });
  } return out;
}
/** A bone's channels held at their first key. */
const first = b => Object.fromEntries(Object.entries(b).map(([c, k]) => [c, { 0: Object.entries(k).sort((x, y) => x[0] - y[0])[0][1] }]));
/** An animation over the body's first one, held: a move of one arm is a layer, and leaves the rest of the body as it stands. */
const over = (A, a) => { const base = Object.values(A)[0]; return { ...a, bones: { ...Object.fromEntries(Object.keys(base.bones).map(b => [b, first(base.bones[b])])), ...a.bones } }; };
module.exports = { STAND, within, open, placed, modules, over };
