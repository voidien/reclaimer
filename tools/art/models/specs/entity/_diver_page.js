// The Diver as the owner approved it on the bodies page (2026-12-21): a deep-sea diving suit for the void, in the page's own units (16 a block at the
// page's scale 0.62; front -Z, up +Y, +X its right hand). Kept whole, so the game's files can be made again; _diver.js turns it into the rig.
// Every cube keeps the number it had on the page: its colours and the hair it is grown by come from that number.
const RAMP = require("../../kit/kit.js").RAMP;
const MAT = {
  andesite: { r: "andesite", b: 3 }, iron: { r: "iron", b: 3 }, brass: { r: "brass", b: 3 }, copper: { r: "copper", b: 3 }, rusty: { r: "andesite", b: 2, rust: 0.42 }, scrap: { r: "iron", b: 4, rust: 0.3 },
  primer: { r: "tan", b: 3, rust: 0.24 }, tan: { r: "tan", b: 3 }, cyan: { r: "cyan", b: 2, glow: 1 }, hot: { r: "cyan", b: 5, glow: 1 }, flame: { r: "flame", b: 2, glow: 1 }, pit: { r: "iron", b: 1 },
};
const hash = require("../../kit/kit.js").hash;
/** One texel of the page: { r: ramp, i: step }. v counts from the bottom up. */
function texel(mat, u, v, nu, nv, seed) {
  const M = MAT[mat]; let i = M.b, r = M.r; const n = hash(u, v, seed);
  if (M.glow) i += (u > 0 && v > 0 && u < nu - 1 && v < nv - 1) ? 1 : 0;
  else {
    if (n > 0.86) i++; else if (n < 0.12) i--;
    if (nv > 2) { if (v === nv - 1) i++; if (v === 0) i--; }
    if (nu > 3 && nv > 3 && (u === 1 || u === nu - 2) && (v === 1 || v === nv - 2)) i--;
    if (M.rust && hash(u >> 1, v >> 1, seed + 7) < M.rust && n > 0.2) { r = "copper"; i = n > 0.7 ? 2 : 1; }
  }
  return { r, i: Math.max(0, Math.min(5, i)) };
}
function model(id, scale) {
  const m = { id, scale, bones: [], cubes: [], modules: [] };
  m.bone = (name, parent, pivot) => { m.bones.push({ name, parent, pivot }); return name; };
  m.box = (bone, mat, o, size, opt) => { m.cubes.push({ bone, mat, o, size, ...opt }); };
  m.c = (bone, mat, mid, size, opt) => m.box(bone, mat, mid.map((v, i) => v - size[i] / 2), size, opt);
  return m;
}
/** The one thing the bodies share: a cyan cube with a lens at its front, held by brass corners. */
function core(m, bone, p, s) {
  const h = s / 2; m.c(bone, "cyan", p, [s, s, s]); m.c(bone, "hot", [p[0], p[1], p[2] - h - 0.15], [s * 0.45, s * 0.45, 0.5]);
  for (const x of [-1, 1]) for (const y of [-1, 1]) for (const z of [-1, 1]) m.c(bone, "brass", [p[0] + x * (h - 0.4), p[1] + y * (h - 0.4), p[2] + z * (h - 0.4)], [1.3, 1.3, 1.3]);
}
/** An eight-sided ring round p with its flat side to `axis` ("z": faces the front, "y": lies level). */
function ring(m, bone, p, r, w, t, axis, mats, opt) {
  const len = 2 * r * Math.tan(Math.PI / 8) + t * 0.4;
  for (let i = 0; i < 8; i++) {
    const mat = mats[i % mats.length], a = i * 45, q = a * Math.PI / 180;
    if (axis === "z") m.c(bone, mat, [p[0] + Math.cos(q) * r, p[1] + Math.sin(q) * r, p[2]], [t, len, w], { rot: [0, 0, a], ...opt });
    else m.c(bone, mat, [p[0] + Math.cos(q) * r, p[1], p[2] - Math.sin(q) * r], [t, w, len], { rot: [0, a, 0], ...opt });
  }
}
/** A socket: a brass collar round a dark plate, so an empty slot still looks meant. face: the way it looks. */
function socket(m, bone, p, w, face, opt) {
  const t = 0.5, z = face === "z" || face === "-z", y = face === "y" || face === "-y", dim = a => z ? [a, a, t] : y ? [a, t, a] : [t, a, a];
  // on the page a slot of one mark also left the other mark's plate standing: that one is not made (stray), only its number is kept
  for (const [mat, tier] of [["brass", 2], ["copper", 1]]) m.c(bone, mat, p, dim(w), { ...opt, tier, ...(opt && opt.tier && opt.tier !== tier ? { stray: 1 } : {}) });
  const d = face[0] === "-" ? -1 : 1, q = p.slice(); q[z ? 2 : y ? 1 : 0] += d * 0.2; m.c(bone, "pit", q, dim(w * 0.62), opt);
}
/** Where the page puts one of the game's modules: foot at p, s times its size, turned by rot. n: the cubes it had there, whose numbers stay taken. */
const TOOK = { dust_sensor: 17, cogwheel_crown: 5, mechanical_drill: 29, storage_mk1: 25, storage_mk2: 22, thruster_mk1: 3, thruster_mk2: 6 };
function mod(m, bone, name, p, o) { m.modules.push({ bone, name, p, s: o.s || 1, rot: o.rot || [0, 0, 0], tier: o.tier }); for (let i = 0; i < TOOK[name]; i++) m.cubes.push({ bone, module: name }); }

function diver() {
  const m = model("diver", 0.62), HY = 21.2, HR = 6.2, D = 180 / Math.PI, E = Math.tan(Math.PI / 8);
  const T1 = { tier: 1 }, T2 = { tier: 2 };
  const two = (b, a, c, mid, size, opt) => { m.c(b, a, mid, size, { ...opt, tier: 1 }); m.c(b, c, mid, size, { ...opt, tier: 2 }); };
  // a full eight-sided drum of four crossed slabs, standing on `axis`
  const drum = (b, mats, p, r, h, opt, axis) => { for (let i = 0; i < 4; i++) { const w = 2 * r, e = 2 * r * E + 0.05, mt = mats[i % mats.length];
    if (axis === "z") m.c(b, mt, p, [w, e, h], { ...opt, rot: [0, 0, i * 45] }); else if (axis === "x") m.c(b, mt, p, [h, e, w], { ...opt, rot: [i * 45, 0, 0] }); else m.c(b, mt, p, [w, h, e], { ...opt, rot: [0, i * 45, 0] }); } };
  // a limb with its corners cut: two crossed boxes
  const puff = (b, mat, p, w, h, d, opt) => { const c = 0.62; m.c(b, mat, p, [w, h, d * c], opt); m.c(b, mat, p, [w * c, h, d], opt); };
  // a plate of a ring standing round p: a = degrees from the front toward +X, tilt leans its top inward
  const plate = (b, mat, p, r, a, size, tilt, opt) => { const q = a / D; m.c(b, mat, [p[0] + Math.sin(q) * r, p[1], p[2] - Math.cos(q) * r], size, { ...opt, rot: [tilt, -a, 0] }); };
  // a bar from one point to another
  const bar = (b, mat, a, c, w, opt) => { const d = [0, 1, 2].map(i => c[i] - a[i]), L = Math.hypot(...d); m.c(b, mat, [0, 1, 2].map(i => (a[i] + c[i]) / 2), [w, w, L + w * 0.5], { ...opt, rot: [-Math.asin(d[1] / L) * D, Math.atan2(d[0], d[2]) * D, 0] }); };

  // one of the game's modules, shown with every slot full; what it takes the place of carries bare: 2
  const full = (b, id, p, o) => mod(m, b, id, p, { fit: 2, ...o }), KIT = { fit: 1, bare: 2 };

  m.bone("root", null, [0, 9, 0]); m.bone("chest", "root", [0, 9, 0]); m.bone("helm", "chest", [0, 16.5, 0]);

  // ---- helmet: a round drum with a sloped crown, open in front to the porthole
  const W = 2 * HR * E + 0.25;
  core(m, "helm", [0, HY, -3.9], 6);
  m.c("helm", "pit", [0, HY + 0.2, 0], [6.6, 6, 6]);
  for (let i = 1; i < 8; i++) {
    plate("helm", ["", "rusty", "scrap", "rusty", "primer", "rusty", "primer", "scrap"][i], [0, HY + 0.15, 0], HR - 0.6, i * 45, [W, 5.9, 1.2], 0, T1); plate("helm", "andesite", [0, HY + 0.15, 0], HR - 0.6, i * 45, [W, 5.9, 1.2], 0, T2);
  }
  for (let i = 0; i < 8; i++) {
    if (i !== 3) plate("helm", ["primer", "rusty", "rusty", "", "rusty", "primer", "rusty", "scrap"][i], [0, HY + (i % 2 ? 3.9 : 3.65), 0], i % 2 ? 4.2 : 4.65, i * 45, [i % 2 ? 4 : i ? 4.1 : 3, i % 2 ? 4 : 3.4, 1.2], 45, T1);
    plate("helm", i % 2 ? "andesite" : "brass", [0, HY + (i % 2 ? 3.9 : 3.65), 0], i % 2 ? 4.2 : 4.65, i * 45, [i % 2 ? 4 : i ? 4.1 : 3, i % 2 ? 4 : 3.4, 1.2], 45, T2);
  }
  drum("helm", ["andesite"], [0, HY + 5.4, 0], 4, 1.4, T2);
  drum("helm", ["scrap", "rusty"], [0, HY + 5.3, 0], 3.9, 1.2, T1); m.c("helm", "copper", [2.3, HY + 7, 1.6], [1.5, 2.8, 1.5], { tier: 1, rot: [0, 0, -14] }); m.c("helm", "copper", [3.3, HY + 8.4, 1.6], [2.8, 1.4, 1.5], { tier: 1, rot: [0, 0, -14] });
  // SENSOR slot on the crown: a collar with a copper plug screwed in, or the dust sensor
  socket(m, "helm", [0, HY + 6.3, 0], 4.2, "y", T2); m.c("helm", "copper", [0, HY + 7, 0], [2.6, 1.5, 2.6], { tier: 2, bare: 2, rot: [0, 45, 0] });
  socket(m, "helm", [-0.8, HY + 6.1, -0.6], 3.6, "y", T1); m.c("helm", "scrap", [-0.8, HY + 6.5, -0.6], [2, 0.9, 2], { tier: 1, bare: 2, rot: [0, 20, 0] });
  full("helm", "dust_sensor", [0, HY + 6.4, 0], { s: 0.85, tier: 2 }); full("helm", "dust_sensor", [-0.8, HY + 6.1, -0.6], { s: 0.8, tier: 1, rot: [0, 12, 9] });
  // the porthole: a deep round frame, guard bars in front
  ring(m, "helm", [0, HY, -5.9], 4.35, 3.2, 1.25, "z", ["brass"], T2);
  ring(m, "helm", [0, HY, -5.9], 4.35, 3.2, 1.25, "z", ["brass", "copper", "brass", "scrap", "brass", "brass", "copper", "scrap"], T1);
  m.c("helm", "iron", [-2.2, HY, -7.6], [0.5, 7.6, 0.6]); m.c("helm", "iron", [2.2, HY, -7.6], [0.5, 7.6, 0.6], T2);
  m.c("helm", "iron", [2.2, HY + 0.2, -7.6], [0.5, 7.4, 0.6], { tier: 1, rot: [0, 0, 13] });
  // side ports; the salvaged one has a plate bolted over its right-hand one
  for (const s of [-1, 1]) { const o = s < 0 ? {} : T2; drum("helm", ["brass"], [s * 6.2, HY + 0.2, 0.6], 2.1, 1.4, o, "x"); m.c("helm", "cyan", [s * 6.95, HY + 0.2, 0.6], [0.4, 2, 2], o); }
  m.c("helm", "primer", [6.3, HY + 0.2, 0.6], [0.8, 4, 4.4], { tier: 1, rot: [9, 0, 0] });

  // ---- collar: a wide bolted plate the helmet sits in
  const CY = 15.2;
  puff("chest", "iron", [0, CY + 1.9, 0], 10, 1.7, 10);
  // eight wedges; the back one stops short, and its neighbours are trimmed, to let the pack socket through
  for (let i = 0; i < 8; i++) { const s = i === 3 ? 1 : i === 5 ? -1 : 0, L = i === 4 ? 5.2 : 7.3, w = 2 * 7.3 * E + 0.05 - (s ? 0.7 : 0), p = [s * 0.25, CY + 0.6, -Math.abs(s) * 0.25];
    plate("chest", "brass", p, L / 2, i * 45, [w, 1.3, L], 0, T2); plate("chest", ["rusty", "primer", "scrap", "rusty"][i % 4], p, L / 2, i * 45, [w, 1.3, L], 0, T1); }
  for (let i = 0; i < 8; i++) if (i % 4 !== 2 && i !== 3 && i !== 4) plate("chest", i % 3 === 1 ? "copper" : "iron", [0, CY + 1.4, 0], 6.6, i * 45 + 22.5, [1.3, 1, 1.3], 0, i % 3 === 1 ? T2 : {});

  // ---- barrel body
  drum("chest", ["andesite"], [0, 12.4, 0], 5.3, 4.6, T2); drum("chest", ["rusty", "scrap", "primer", "rusty"], [0, 12.4, 0], 5.3, 4.6, T1);
  puff("root", "iron", [0, 9, 0], 8.8, 3, 8.8);
  // weight belt
  // the middle weight is the COSMETIC slot: a buckle with a dark eye, or a cog badge
  socket(m, "root", [0, 9.6, -5.75], 2.6, "-z"); full("root", "cogwheel_crown", [0, 9.6, -5.7], { s: 0.72, rot: [-90, 0, 0] });
  for (const a of [-45, 0, 45]) { plate("root", "brass", [0, 9.6, 0], 5, a, [2.6, 2.6, 1.4], 0, T2); if (a !== 45) plate("root", "copper", [0, 9.6 + a / 80, 0], 5, a, [2.6, 2.8, 1.4], 0, T1); }

  // ---- arms: thick sleeves and mitts; the salvaged left hand is a pincer
  for (const s of [-1, 1]) {
    const n = s < 0 ? "l" : "r", x = s * 8.6, a = m.bone("arm_" + n, "chest", [s * 6, 13.6, 0]), e = m.bone("fore_" + n, a, [x, 10.4, 0]), h = m.bone("hand_" + n, e, [x, 6.6, 0]);
    puff(a, "iron", [s * 7.4, 12.6, 0], 4.2, 4.6, 4.4);
    m.c(a, "brass", [x, 10.6, 0], [3.7, 1.1, 3.7], { rot: [0, 45, 0] });
    if (s > 0) puff(e, "rusty", [x, 8.6, 0], 5, 3.6, 5.2, T1); else m.c(e, "primer", [x, 8.6, 0], [3.6, 4, 3.6], T1);
    puff(e, "andesite", [x, 8.6, 0], 5, 3.6, 5.2, T2);
    const M = s < 0 ? T2 : {};
    puff(e, "brass", [x, 6.6, 0], 4.4, 0.9, 4.6, M);
    puff(h, "iron", [x, 4.8, 0], 3.8, 3, 4.4, M); m.c(h, "iron", [x - s * 1.6, 5.2, -2.1], [1.4, 2.4, 1.5], M);
  }
  m.c("hand_l", "brass", [-8.6, 6.2, 0], [2.6, 1.4, 4], T1); for (const k of [-1, 1]) { m.c("hand_l", "copper", [-8.6, 4.5, k * 2.1], [1.8, 3, 1.3], { tier: 1, rot: [k * -20, 0, 0] }); m.c("hand_l", "copper", [-8.6, 2.4, k * 1.8], [1.6, 3.4, 1.2], { tier: 1, rot: [k * 26, 0, 0] }); }
  // TOOL slot, left: an empty mitt (Mk I: an empty pincer), or a drill held out ahead
  full("hand_l", "mechanical_drill", [-8.6, 3.2, -3.4], { s: 1.65, tier: 2 }); full("hand_l", "mechanical_drill", [-8.6, 2.9, 1.3], { s: 1.3, tier: 1, rot: [-90, 0, 0] });
  // TOOL slot, right: a wrench
  m.c("hand_r", "iron", [8.6, 4.6, -3.6], [1.1, 1.1, 7], { fit: 1 }); m.c("hand_r", "brass", [8.6, 4.6, -7.4], [3.8, 1.3, 1.7], { fit: 1 }); for (const k of [-1, 1]) m.c("hand_r", "brass", [8.6 + k * 1.4, 4.6, -9], [1.1, 1.3, 2.2], { fit: 1 });

  // ---- legs and lead boots
  for (const s of [-1, 1]) {
    const n = s < 0 ? "l" : "r", x = s * 3.7, t = m.bone("thigh_" + n, "root", [s * 3, 8, 0]), g = m.bone("shin_" + n, t, [x, 5, 0]), f = m.bone("foot_" + n, g, [x, 2.6, 0]);
    puff(t, "iron", [s * 3.4, 6.4, 0], 4.2, 3.6, 4.4);
    puff(g, s < 0 ? "rusty" : "primer", [x, 4, 0], 4.6, 2.4, 4.8, T1); puff(g, "andesite", [x, 4, 0], 4.6, 2.4, 4.8, T2); 
    puff(f, "brass", [x, 2.6, 0], 5, 0.9, 5.2, {});
    two(f, "scrap", "iron", [x, 1.2, -0.8], [4.8, 2.4, 6.4]); two(f, s < 0 ? "copper" : "rusty", "brass", [x, 1.1, -4.2], [3.8, 2, 2]);
  }

  // ---- PACK socket: a round hatch in the back, a brass collar round a dark plate, with a latch at each side.
  // Its outer face is at z = 5.8 (centre y 11.8): a pack's own back plate starts there. Free for a pack: x -3.4..3.4, y 7.5..18.5, z from 5.8;
  // over the tanks (wider than that) only above y 18.5 or behind z 11.3: the tanks reach z 10.3 at rest and swing back to 11.2 in flight.
  // The helmet's back edge stays out of that box but for a hair (y 18.3, z 6.6) when it looks round.
  m.bone("pack", "chest", [0, 13.4, 5.6]);
  const PY = 11.8;
  two("chest", "scrap", "iron", [0, PY, 4.7], [7.4, 8.2, 1]); m.c("chest", "pit", [0, PY, 5.1], [5.8, 5.8, 0.4]);
  for (const a of [0, 45]) m.c("chest", "iron", [0, PY, 5.3], [4.8, 2.2, 0.3], { rot: [0, 0, a] }), m.c("chest", "iron", [0, PY, 5.3], [2.2, 4.8, 0.3], { rot: [0, 0, a] });
  two("chest", "scrap", "brass", [0, PY, 5.4], [2.4, 2.4, 0.4]); m.c("chest", "pit", [0, PY, 5.45], [1.4, 1.4, 0.5]); // the coupling in its middle
  ring(m, "chest", [0, PY, 5.3], 3.3, 1, 1.1, "z", ["brass"], T2); ring(m, "chest", [0, PY, 5.3], 3.3, 1, 1.1, "z", ["copper", "brass", "scrap", "copper", "copper", "brass", "copper", "rusty"], T1);
  for (const s of [-1, 1]) { m.c("chest", "iron", [s * 3.9, PY, 5.8], [0.8, 3, 1.8]); m.c("chest", "copper", [s * 3.9, PY, 6.9], [0.9, 2, 1.2]); }

  // ---- STORAGE and THRUSTER slots: two tanks in cradles beside the pack socket, a thruster under each; they swing out to thrust.
  // Empty: the cradle's hoops and rails round nothing. Kit: a plain tank and a copper nozzle. Full: the game's storage and thruster. At Mk I one big, one small.
  m.bone("tanks", "chest", [0, 15, 5]);
  for (const s of [-1, 1]) {
    const b = m.bone(s < 0 ? "tank_l" : "tank_r", "tanks", [s * 5.6, 15, 5]), x = s * 6.75, z = 7.5;
    m.c(b, "iron", [s * 5.4, 13.4, 4.4], [2, 2, 3.4]);
    for (const [o, r, lo, top] of [[T2, 2.45, 7.6, 15.4], s < 0 ? [T1, 2.55, 7, 16] : [T1, 1.95, 8.6, 14.8]]) {
      const M2 = o === T2, h = top - lo, trim = M2 ? "brass" : "copper";
      m.c(b, "iron", [x, lo + h * 0.42, z - r + 0.35], [1.6, h * 0.84, 1.1], o); // the rail it hangs on
      for (const y of [lo + 1.9, top - 1.8]) ring(m, b, [x, y, z], r, 0.8, 0.5, "y", M2 ? ["brass"] : s < 0 ? ["copper", "scrap", "copper"] : ["scrap"], { ...o, bare: 2 });
      puff(b, trim, [x, lo + 0.1, z], 2 * r - 0.5, 0.9, 2 * r - 0.5, o); // the cup under it
      socket(m, b, [x, lo - 0.5, z], 2 * r - 1.6, "-y", o);
      puff(b, M2 ? "andesite" : s < 0 ? "primer" : "scrap", [x, (lo + top) / 2 + 0.2, z], 2 * r - 0.3, h - 0.6, 2 * r - 0.3, { ...o, ...KIT }); puff(b, M2 ? "andesite" : "copper", [x, top + 0.3, z], r + 0.5, 1.2, r + 0.5, { ...o, ...KIT }); m.c(b, "copper", [x, top + 1.1, z], [1.1, 1, 1.1], { ...o, ...KIT });
      m.c(b, "copper", [x, lo - 1.2, z], [3, 1.5, 3], { ...o, ...KIT }); m.c(b, "cyan", [x, lo - 2, z], [1.9, 0.4, 1.9], { ...o, ...KIT }); m.c(b, "flame", [x, lo - 4.8, z], [1.7, 5.4, 1.7], { ...o, ...KIT, flame: 1 });
      const st = M2 ? 1.8 : s < 0 ? 1.75 : 1.35, tl = M2 ? 1 : s < 0 ? 1.2 : 1;
      full(b, M2 ? "storage_mk2" : "storage_mk1", [x, lo + 0.5, z], { s: st, tier: o.tier, rot: [0, 180, 0] });
      full(b, M2 ? "thruster_mk2" : "thruster_mk1", [x, lo + (M2 ? 0.4 : 0.8), z], { s: tl, tier: o.tier, rot: [-90, 0, 0] }); m.c(b, "flame", [x, lo - (M2 ? 5 : 4) * tl, z], [1.7, 5.4, 1.7], { ...o, fit: 2, flame: 1 });
    }
  }
  // with no pack on, the hatch is shut by a wheel that turns
  const BARE = { nopack: 1 };
  m.bone("wheel", "chest", [0, PY, 6.6]);
  m.c("wheel", "iron", [0, PY, 6], [1.4, 1.4, 1.6], BARE);
  for (const a of [0, 45, 90, 135]) m.c("wheel", "brass", [0, PY, 6.6], [4.6, 0.8, 0.7], { rot: [0, 0, a], ...BARE, ...(a === 45 ? T2 : {}) });

  // ---- the air line, cut short: up from the collar, over, and down in a curl; it streams out in flight
  const line = [[3.6, 15.8, 5.2], [4.2, 18.4, 7.6], [5.2, 19, 10.4], [6.4, 17, 12.2], [7.2, 14, 12.2], [7.5, 11, 11.6], [7.4, 8.8, 12.8], [7, 9, 15.2], [6.5, 11.2, 16]];
  const NL = line.length - 1, up = line.slice(1).map((c, i) => Math.atan2(c[1] - line[i][1], c[2] - line[i][2]) * D);
  let par = "chest"; for (let i = 0; i < NL; i++) { par = m.bone("line" + i, par, line[i]); bar(par, i % 2 ? "iron" : "copper", line[i], line[i + 1], 1.5, BARE); }
  m.c(par, "brass", line[NL], [2.2, 2.2, 1.4], { tier: 2, ...BARE, rot: [-70, 0, 0] });

  return m;
}
module.exports = { diver, texel };
