// The Mech's new body: an armoured knight with a cape of radiator plates. The owner's approved page model (2026-12-21), kept here whole, with its own
// colours texel for texel, so it can be made again. Lengths are the page's units; F turns them into the game's (16 a block): feet at y = 0, front -Z,
// +X its right hand. Mk I is salvage (rust, scrap, primer), Mk II is clean (andesite, iron, brass, copper). Its moves: _knight_moves.js.
const F = 0.695;                                              // the page's scale: a body of 1.8 blocks at a size class scale of 1.0
const { RAMP } = require("../../kit/kit.js"), moves = require("./_knight_moves.js");
const MAT = {
  andesite: { r: "andesite", b: 3 }, iron: { r: "iron", b: 3 }, brass: { r: "brass", b: 3 }, copper: { r: "copper", b: 3 },
  rusty: { r: "andesite", b: 2, rust: 0.42 }, scrap: { r: "iron", b: 4, rust: 0.3 }, primer: { r: "tan", b: 3, rust: 0.24 }, pit: { r: "iron", b: 1 },
  cyan: { r: "cyan", b: 2, glow: 1 }, hot: { r: "cyan", b: 5, glow: 1 }, flame: { r: "flame", b: 2, glow: 1 },
};
const hash = (a, b, c) => { let h = (a * 374761393 + b * 668265263 + c * 2147483647) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967295; };
/** The page's paint of one texel, v from the bottom up: the ramp's middle, lighter along the top edge, darker below, worn at random; rusted in patches. */
function texel(mat, u, v, nu, nv, seed) {
  const M = MAT[mat], n = hash(u, v, seed); let r = M.r, i = M.b;
  if (M.glow) i += u > 0 && v > 0 && u < nu - 1 && v < nv - 1 ? 1 : 0;
  else {
    if (n > 0.86) i++; else if (n < 0.12) i--;
    if (nv > 2) { if (v === nv - 1) i++; if (v === 0) i--; }
    if (nu > 3 && nv > 3 && (u === 1 || u === nu - 2) && (v === 1 || v === nv - 2)) i--;
    if (M.rust && hash(u >> 1, v >> 1, seed + 7) < M.rust && n > 0.2) { r = "copper"; i = n > 0.7 ? 2 : 1; }
  }
  return { r, i: Math.max(0, Math.min(5, i)), a: 255, k: M.glow ? mat : r === "tan" ? "tan" : r };
}
/** The paint layer's greys, by the step of the metal under it: a colour multiplied by them keeps the plate's light and wear. */
const GREY = [104, 134, 166, 198, 226, 250];
/** Where paint shows on a painted plate: all of a clean one; on a salvaged one it has flaked off the rust and here and there besides. */
const coat = (t, tier, u, v, seed) => tier === 1 && (t.r === "copper" || hash(u, v, seed + 31) < 0.1) ? undefined : GREY[t.i];
const DIR = { front: 0, back: 1, left: 2, right: 3, top: 4, bottom: 5 };
/** Cubes whose faces would share a plane with a neighbour's: grown a hair more, by number. */
const APART = {28: 0.037, 29: 0.037, 31: 0.074, 34: 0.037, 35: 0.037, 36: 0.074, 37: 0.111, 39: 0.074, 50: 0.148, 51: 0.111, 52: 0.074, 54: 0.037, 58: 0.074, 89: 0.037, 136: 0.074, 143: 0.037, 160: 0.074, 161: 0.074, 178: 0.037, 199: 0.148, 201: 0.037, 202: 0.148, 205: 0.111, 208: 0.111, 211: 0.148, 214: 0.111, 216: 0.148, 217: 0.037, 227: 0.037, 228: 0.074};

module.exports = tier => ({
  about: "the Mech's body: an armoured knight, a glowing core in an open cuirass, a cape of radiator plates down its back", tier, density: 1 / F,
  build(m) {
    let id = 0; const s2 = [-1, 1], n = s => s < 0 ? "l" : "r", v3 = v => v.map(q => q * F);
    const bone = (name, parent, at, rot) => m.bone(name, parent, v3(at), rot);
    const c = (b, mat, mid, size, o = {}) => {
      const k = id++; if (o.tier && o.tier !== tier) return;
      const e = (k * 7 % 11) * 0.011 + (APART[k] || 0), face = f => cv => { for (let v = 0; v < cv.h; v++) for (let u = 0; u < cv.w; u++) { const t = texel(mat, u, cv.h - 1 - v, cv.w, cv.h, k * 6 + f); if (o.coat) t.coat = coat(t, tier, u, v, k * 6 + f); cv.t[v * cv.w + u] = t; } };
      const paint = {}; for (const f in DIR) paint[f] = face(DIR[f]);
      m.box(b, mat, mid.map((v, i) => (v - size[i] / 2 - e) * F), size.map(v => (v + 2 * e) * F), { rot: o.rot, paint, name: `${b} ${mat} ${k}`, free: "a joint or a gap between plates" });
    };
    /** One metal at Mk I, another at Mk II. */
    const two = (b, one, clean, mid, size, o) => { c(b, one, mid, size, { ...o, tier: 1 }); c(b, clean, mid, size, { ...o, tier: 2 }); };
    /** An empty slot: a brass (Mk I: copper) collar round a dark plate, looking along `face`. A fitted module covers it. */
    const socket = (b, p, w, face) => { const a = "xyz".indexOf(face.at(-1)), dim = q => [0, 1, 2].map(i => i === a ? 0.5 : q), q = p.slice(); q[a] += face[0] === "-" ? -0.2 : 0.2; two(b, "copper", "brass", p, dim(w)); c(b, "pit", q, dim(w * 0.62)); };
    const PAINTED = { coat: 1 };

    // ---- pelvis, belt, and the plates that hang round the hips
    bone("pelvis", "root", [0, 18, 0]); bone("chest", "pelvis", [0, 20.5, 0]); bone("helm", "chest", [0, 31.5, 0]);
    c("pelvis", "iron", [0, 18.4, 0], [8, 3.4, 5]); c("pelvis", "brass", [0, 20.2, 0], [9.4, 1.2, 6.2]); c("chest", "iron", [0, 21.6, 0], [7.6, 2.6, 5]);
    for (const s of s2) {
      const t = bone("tasset_" + n(s), "pelvis", [s * 4, 19.6, 0]), f = bone("fauld_" + n(s), "pelvis", [s * 2.2, 19.6, -3]), tilt = [0, 0, s * 13];
      two(t, s < 0 ? "primer" : "rusty", "andesite", [s * 5.5, 16.8, 0], [1.3, 6, 6.6], { rot: tilt, ...PAINTED }); c(t, "brass", [s * 6.2, 13.9, 0], [1.6, 0.8, 7], { rot: tilt, tier: 2 });
      two(f, s < 0 ? "rusty" : "scrap", "andesite", [s * 2.5, 17, -3.5], [4.4, 5.2, 1.1], { rot: [9, 0, 0], ...PAINTED }); c(f, "brass", [s * 2.5, 14.5, -3.9], [4.7, 0.7, 1.4], { rot: [9, 0, 0], tier: 2 });
    }
    // ---- cuirass, open in the middle to the core
    c("chest", "cyan", [0, 26.6, -2.6], [5.4, 5.4, 5.4]); c("chest", "hot", [0, 26.6, -5.45], [2.43, 2.43, 0.5]);
    for (const x of s2) for (const y of s2) for (const z of s2) c("chest", "brass", [x * 2.3, 26.6 + y * 2.3, z * 2.3 - 2.6], [1.3, 1.3, 1.3]);
    c("chest", "iron", [0, 26.4, 1], [11, 9, 6]);
    for (const s of s2) {
      two("chest", s < 0 ? "rusty" : "primer", "andesite", [s * 5, 26.6, -1.2], [4, 9.4, 8]);
      two("chest", "rusty", "andesite", [s * 3.6, 30, -3.4], [4.6, 2.6, 4.4], { rot: [0, s * -10, 0] }); c("chest", "brass", [s * 3.3, 26.6, -5], [0.9, 7, 1.2], { tier: 2 });
    }
    two("chest", "scrap", "andesite", [0, 22.9, -2.8], [7.4, 2.4, 5]); c("chest", "brass", [0, 30, -5.2], [7.4, 0.9, 1.2], { tier: 2 }); c("chest", "brass", [0, 23.6, -5.1], [6, 0.9, 1.2], { tier: 2 });
    c("chest", "copper", [-6.6, 25.4, -4.4], [0.9, 6, 0.9], { tier: 1 }); c("chest", "copper", [-4, 22.6, -5.4], [5.6, 0.9, 0.9], { tier: 1 });
    c("chest", "iron", [0, 31.6, 0], [8, 1.8, 6.4]); c("chest", "brass", [0, 32.2, 0], [6.6, 0.8, 6]);
    // ---- great helm: a flat top, a slit, breaths at the front, a comb. No crown of its own (the owner, 2026-12-21)
    two("helm", "scrap", "andesite", [0, 35.6, -0.3], [6.4, 6.2, 6.8]); c("helm", "pit", [0, 36.2, -3.75], [5.6, 1.5, 0.5]); c("helm", "cyan", [0, 36.2, -3.95], [4.8, 0.75, 0.4]);
    c("helm", "brass", [0, 34.4, -3.85], [0.9, 3.4, 0.6]); c("helm", "brass", [0, 37.3, -3.85], [6, 0.7, 0.6], { tier: 2 }); two("helm", "rusty", "andesite", [0, 33.9, -3.5], [4.6, 2.4, 1.2]);
    for (const x of [-1.5, 1.5]) for (const y of [33.4, 34.4]) c("helm", "pit", [x, y, -4.15], [0.7, 0.5, 0.2]);
    two("helm", "primer", "iron", [0, 39, -0.3], [5.4, 0.9, 5.8]);
    c("helm", "brass", [0, 40, 0.4], [1.1, 2.2, 7], { tier: 2 }); c("helm", "copper", [0, 41, 1.6], [0.8, 1.6, 6.4], { tier: 2 }); c("helm", "copper", [2, 40, 1.4], [0.8, 2.2, 3.4], { tier: 1, rot: [0, 0, -12] });
    for (const s of s2) socket("helm", [s * 3.4, 35.8, 0.6], 2, s < 0 ? "-x" : "x");
    // ---- arms: layered pauldrons, slim upper arms, big vambraces, a shield on the left one
    for (const s of s2) {
      const x = s * 9.6, a = bone("arm_" + n(s), "chest", [s * 8, 30, 0]), p = bone("pauldron_" + n(s), "chest", [s * 7, 31.6, 0]), e = bone("fore_" + n(s), a, [x, 22.6, 0]), h = bone("hand_" + n(s), e, [x, 14.6, 0]);
      const T = { tier: 2, rot: [0, 0, s * -10] }, O = { tier: 1, rot: [0, 0, s * -10] };
      c(p, "andesite", [s * 10, 31.4, 0], [7, 2.6, 8.4], { ...T, ...PAINTED }); c(p, "andesite", [s * 10.8, 29.2, 0], [6.4, 2.4, 7.6], { ...T, ...PAINTED }); c(p, "iron", [s * 11.2, 27.2, 0], [5.6, 2, 6.8], T);
      c(p, "brass", [s * 10.1, 30.1, 0], [7.4, 0.7, 8.8], T); c(p, "brass", [s * 8, 33, 0], [1.2, 1.6, 6], T);
      if (s < 0) { c(p, "primer", [s * 10.2, 31.2, 0], [7.6, 3.4, 9], { ...O, ...PAINTED }); c(p, "rusty", [s * 11.2, 28.4, 0.4], [6, 2.6, 7.4], { ...O, ...PAINTED }); c(p, "copper", [s * 9, 33.2, -2], [3, 0.6, 3], O); }
      else { c(p, "scrap", [s * 9.8, 31, 0], [5.6, 2.2, 6.4], { ...O, ...PAINTED }); c(p, "copper", [s * 11.6, 32.4, 2.4], [0.9, 0.9, 5], { tier: 1 }); c(p, "copper", [s * 12, 30.6, 0], [0.9, 4, 0.9], { tier: 1 }); }
      c(a, "brass", [x, 29.4, 0], [3.4, 3.4, 3.4]); c(a, "iron", [x, 26, 0], [3.4, 6, 3.6]);
      c(e, "brass", [x, 22.8, 0.6], [3.8, 2.6, 4]); c(e, "brass", [x + s * 2, 22.8, 0.6], [0.9, 3.4, 3.4], { tier: 2, rot: [45, 0, 0] });
      two(e, s < 0 ? "rusty" : "primer", "andesite", [x, 18.8, 0], [5.4, 6.6, 5.8]); c(e, "brass", [x, 21.4, 0], [5.8, 0.8, 6.2], { tier: 2 }); c(e, "copper", [x + s * 2.9, 18.8, 0.6], [0.8, 5, 1.2]); two(e, "scrap", "iron", [x, 15.6, 0], [4.4, 1.4, 4.8]);
      socket(e, [x, 19, -3], 2.2, "-z");
      c(h, "iron", [x, 13.6, 0], [3.8, 3, 4]); for (const z of [-1.4, 0, 1.4]) c(h, "andesite", [x + s * 0.8, 11.6, z], [1.4, 2, 1.1]); c(h, "brass", [x - s * 1.5, 12.4, -1.4], [1.1, 2, 1.2]);
    }
    c("fore_l", "iron", [-13.4, 18.4, -0.4], [0.9, 13, 8.6], { tier: 2 }); c("fore_l", "andesite", [-14, 19.4, -0.4], [0.7, 9.6, 7.2], { tier: 2, ...PAINTED }); c("fore_l", "brass", [-14.4, 19, -0.4], [0.7, 12, 1], { tier: 2 }); c("fore_l", "brass", [-14.4, 21, -0.4], [0.7, 1, 8], { tier: 2 }); c("fore_l", "iron", [-13.4, 11.4, -0.4], [0.9, 2.6, 5], { tier: 2 });
    c("fore_l", "primer", [-13.6, 18.6, -0.4], [0.9, 11, 8], { tier: 1, rot: [5, 0, 0], ...PAINTED }); c("fore_l", "scrap", [-14.2, 20.6, 1], [0.7, 4, 5], { tier: 1, rot: [-8, 0, 0] });
    // ---- legs
    for (const s of s2) {
      const x = s * 3.6, t = bone("thigh_" + n(s), "pelvis", [x, 17.4, 0]), g = bone("shin_" + n(s), t, [x, 10.8, 0]), f = bone("foot_" + n(s), g, [x, 2.8, 0.4]);
      c(t, "iron", [x, 14.6, 0], [4, 6.4, 4.4]); two(t, s < 0 ? "scrap" : "rusty", "andesite", [x, 14, -1.7], [4.4, 4.6, 1.8]);
      c(g, "brass", [x, 10.8, -0.7], [4.2, 3, 5]); two(g, "copper", "brass", [x, 11, -3.4], [2.6, 3.2, 1.2], { rot: [0, 0, 45] });
      two(g, s < 0 ? "rusty" : "primer", "andesite", [x, 6.4, -0.2], [5, 7, 5.4]); c(g, "brass", [x, 6.6, -3.1], [1, 6.6, 0.8], { tier: 2 }); two(g, "scrap", "iron", [x, 3.2, 0], [4.4, 1.2, 5]); c(g, "copper", [x, 6.8, 2.9], [2.6, 5, 1.4]);
      socket(g, [x, 7.4, 3.7], 2, "z");
      two(f, "scrap", "iron", [x, 1.5, -0.8], [4.8, 2.6, 7]); two(f, "rusty", "andesite", [x, 1.1, -4.6], [4.2, 2, 2.6]); c(f, "brass", [x, 2.7, -2.6], [4.4, 0.7, 2.4], { tier: 2 }); c(f, "cyan", [x, 0.2, 0], [2.4, 0.3, 3]);
      socket(f, [x, 1.7, 2.8], 1.8, "z");
      bone("fx_flame_sole_" + n(s), f, [x, 0.1, 0]); c("fx_flame_sole_" + n(s), "flame", [x, -2, 0], [2, 4.2, 2.6]);
    }
    // ---- the pack with its two nozzles, and the cape: three strips of radiator plates, hinged to each other
    bone("pack", "chest", [0, 27.4, 3.4]); two("pack", "scrap", "iron", [0, 27.4, 5], [9, 7.6, 3.2]); c("pack", "brass", [0, 30.8, 5.2], [9.4, 0.9, 3.4], { tier: 2 });
    for (const s of s2) { c("pack", "copper", [s * 3, 28.4, 7.4], [3.2, 3.2, 2]); c("pack", "cyan", [s * 3, 28.4, 8.5], [1.9, 1.9, 0.4]); bone("fx_flame_back_" + n(s), "pack", [s * 3, 28.4, 8.6]); c("fx_flame_back_" + n(s), "flame", [s * 3, 28.4, 11.4], [1.8, 1.8, 5.6]); }
    socket("pack", [0, 28.6, 6.7], 2, "z");
    for (const [i, name] of [[-1, "l"], [0, "m"], [1, "r"]]) for (let k = 0, par = "pack"; k <= (i ? 2 : 3); k++) {
      const y = 24.6 - k * 4.4, z = 6.6 + k * 0.5, b = bone(`cape_${name}_${k}`, par, [i * 3.6, y + 2.2, z]); par = b;
      if (i !== 1 || k !== 2) c(b, k % 2 ? "scrap" : i < 0 ? "primer" : "rusty", [i * 3.6, y, z], [3.4, 4.2, 0.8], { tier: 1, ...PAINTED });   // the last plate of the right strip was lost
      c(b, "iron", [i * 3.6, y, z], [3.4, 4.2, 0.8], { tier: 2, ...PAINTED }); c(b, "copper", [i * 3.6, y - 1.9, z + 0.1], [3.5, 0.6, 1], { tier: 2 });
    }
    // ---- a saddlebag's strap on each hip, behind the tasset and in front of the cape. The torso's storage hangs here
    for (const s of s2) { const b = bone("bag_" + n(s), "pelvis", [s * 5, 20, 4]); c(b, "brass", [s * 5, 20, 4], [2.6, 1, 2]); c(b, "iron", [s * 5.2, 17.8, 4.4], [0.9, 4.6, 2]); socket(b, [s * 5.8, 17.4, 4.5], 2.2, s < 0 ? "-x" : "x"); }
    // ---- belt buckle, and the back of each fist
    socket("pelvis", [0, 20.4, -3.4], 1.7, "-z"); for (const s of s2) socket("hand_" + n(s), [s * 11.4, 13.8, 0], 1.8, s < 0 ? "-x" : "x");
    // ---- bones a module stands on where a turn about the upright axis is not enough: it stands along the bone's own +Y, its face to its -Z
    for (const s of s2) {
      const x = s * 3.6;
      bone("mount_shin_" + n(s), "shin_" + n(s), [x, 7.6, 3.4], [-40, 180, 0]); bone("mount_foot_" + n(s), "foot_" + n(s), [x, 1.9, 3.3], [-40, 180, 0]);
      bone("mount_fore_" + n(s), "fore_" + n(s), [s * 9.6, 18.8, -2.9], [-90, 0, 0]); bone("mount_hand_" + n(s), "hand_" + n(s), [s * 9.6, 12.8, -1.9], [-90, 0, 0]);
    }
    bone("mount_belt", "pelvis", [0, 20.5, -3.2], [-90, 0, 0]);
    bone("mount_crown", "helm", [0, 38.3, -0.3]);             // round the flat top of the helm, the comb standing through it
    bone("mount_trim", "chest", [0, 20.5, 0]);                // the chest's own axes, for trim made to lie on the cuirass (module/brass_trim)
    bone("mount_brow", "helm", [0, 37.8, -3.9], [-90, 0, 0]); // over the visor, for lamps: the crown has the flat top
  },
  anim: moves(tier),
  rig(m) {
    const at = (b, p, yaw, scale) => { const q = m.bones.find(o => o.name === b).pivot, d = p ? p.map((v, i) => v * F - q[i]) : [0, 0, 0], r = v => Math.round(v * 1e3) / 1e3 + 0; return { bone: b, offset: [r(d[0]), r(d[1]), r(-d[2])], yaw, scale: r(scale * F) }; };
    const id = m.id, side = { left: "l", right: "r" }, sockets = { head: ["helm"], back: ["pack"], pelvis: ["tasset_l", "tasset_r", "fauld_l", "fauld_r", "mount_belt"] };
    const mounts = { mount_cosmetic_1: at("mount_brow", null, 0, 0.8), pelvis__mount_cosmetic_1: at("mount_belt", null, 0, 0.75), back__mount_thruster_1: at("pack", [0, 28.6, 6.7], 180, 1.25), mount_utility_1: at("chest", [0, 31.2, 5.8], 180, 0.75) }; // the utility on the pack's top, behind the neck: the chest's own, so it stays with no pack
    [-1, 1].forEach((s, i) => { mounts["mount_storage_" + (i + 1)] = at("bag_" + (s < 0 ? "l" : "r"), [s * 7, 14.6, 4.7], s * -90, 1.15); mounts["head__mount_sensor_" + (i + 1)] = at("helm", [s * 4.4, 35.4, 0.6], s * -90, 0.7); });
    for (const n in side) {
      const e = side[n]; Object.assign(sockets, { [n + "_upper_arm"]: ["arm_" + e, "pauldron_" + e], [n + "_forearm"]: ["fore_" + e], [n + "_hand"]: ["hand_" + e], [n + "_thigh"]: ["thigh_" + e], [n + "_shin"]: ["shin_" + e], [n + "_foot"]: ["foot_" + e] });
      mounts[n + "_forearm__mount_tool_1"] = at("mount_fore_" + e, null, 0, 1.4); mounts[n + "_hand__mount_tool_1"] = at("mount_hand_" + e, null, 0, 1.5);
      mounts[n + "_shin__mount_thruster_1"] = at("mount_shin_" + e, null, 0, 1.05); mounts[n + "_foot__mount_thruster_1"] = at("mount_foot_" + e, null, 0, 0.75);
    }
    // Either cosmetic mount carries either trim: the crown on the helm, the brass on the breastplate, in its own units.
    const V = "void_reclaimer:"; for (const c of ["mount_cosmetic_1", "pelvis__mount_cosmetic_1"]) { mounts[`${c}/${V}cogwheel_crown`] = at("mount_crown", null, 0, 1.5); mounts[`${c}/${V}brass_trim`] = { ...at("mount_trim", null, 0, 1 / F), part: "brass_trim_mech" }; }
    // The Mech is the salvaged one until a Core Mk III (the owner, 2026-12-22): its own file holds that look and names the clean one.
    return { ...(m.tier === 1 && { file: "mech", looks: [{ min_core_tier: 3, rig: V + "knight_mk2" }] }), model: `${V}geo/entity/${id}.geo.json`, texture: `${V}textures/entity/${id}.png`, paint: `${V}textures/entity/${id}_paint.png`, animations: `${V}animations/entity/${id}.animation.json`, animation_prefix: `animation.void_reclaimer.${id}.`,
      grounded: true, lean: moves.LEAN, yaw: 180, first_person: { right: "arm_r", left: "arm_l", scale: 0.9 }, sockets, socket_parts: { pelvis: ["pelvis"] }, mounts, layers: { tool_arm: { module_work: "swing" } }, poses: moves.POSES };
  },
});
module.exports.F = F;
