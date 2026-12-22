// The Lifter: two arms on a hinge block that hold one block over the Diver's head. Left and right in the names are the Diver's own.
// The page draws it with a crate in its hands. That is the block it will carry and no part of the model: an empty bone, `load`, stands at its middle.
const pack = require("./_pack.js"), G = require("../../kit/geom.js"), { D } = pack;
/** Pieces whose faces would share a plane with a neighbour's: grown a hair more. By their number in the pack. */
const HAIR = { 3: 0.045, 7: -0.03, 18: 0.12, 19: 0.12, 20: 0.12, 21: 0.12, 36: 0.045, 49: -0.03, 53: 0.045, 61: 0.045, 65: 0.075, 69: -0.03, 76: -0.045, 80: -0.03, 86: 0.045, 90: -0.03, 94: -0.03, 98: 0.075, 105: -0.045, 106: -0.045 };
/** The load: its side, and its middle at rest. */
const C = 9, H = C / 2, UP = [0, 32.4, 14.2];
/** The shoulder (the right one's; the left mirrors it), the two lengths of an arm, how far out from the load's middle a wrist sits. */
const SH = [5.3, 20.8, 9.4], L1 = 8.4, L2 = 9.6, WR = H + 2;
const unit = a => a.map(v => v / G.len(a));
/** How a part that is built standing up is turned to point along d. */
const aim = d => { const [x, y, z] = unit(d); return [Math.asin(z) * D, 0, Math.atan2(-x, y) * D]; };
/** A turn b (degrees), seen from inside a turn a: what a bone under one turned by a has to be turned by to stand as b. */
const within = (a, b) => { const A = G.turn([0, 0, 0], a), B = G.turn([0, 0, 0], b), m = (i, j) => A[i] * B[j] + A[4 + i] * B[4 + j] + A[8 + i] * B[8 + j]; return [Math.atan2(m(2, 1), m(2, 2)) * D, -Math.asin(m(2, 0)) * D, Math.atan2(m(1, 0), m(0, 0)) * D]; };
/** The page's bend at rest: the load is put first (the salvaged pack holds it askew), then each arm bends outward to reach its side. */
function reach(side, tilt) {
  const S = [side * SH[0], SH[1], SH[2]], W = G.dir(G.turn([0, 0, 0], tilt), [side * WR, 0, 0]).map((v, i) => v + UP[i]), d = G.sub(W, S), L = G.len(d), u = unit(d);
  if (L > L1 + L2) throw new Error("the arm is too short to reach its load");
  const a = (L1 * L1 - L2 * L2 + L * L) / (2 * L), h = Math.sqrt(Math.max(0, L1 * L1 - a * a)), pole = [side, -0.1, -0.15], out = unit(pole.map((v, i) => v - G.dot(pole, u) * u[i])), J = S.map((v, i) => v + u[i] * a + out[i] * h);
  const arm = aim(G.sub(J, S)), fore = aim(G.sub(W, J));
  return { arm, fore: within(arm, fore), hand: within(fore, tilt) };
}
function draw({ T1, T2, c, two, drum, bar }, bone, tier) {
  const disc = (b, mat, p, r, h, axis, o) => drum(b, [mat], p, r, h, axis, o), pipe = (a, e, o) => bar("hinge", "copper", a, e, 0.9, o, 0.27), tilt = [0, 0, tier === 1 ? 7 : 0];

  // the hinge block, which stays: a round plate in the hatch, a heavy box, a counterweight under it, a yoke across its top
  bone("hinge", null, pack.HATCH);
  disc("hinge", "iron", [0, 11.8, 6.2], 3.3, 1, "z");
  two("hinge", "rusty", "andesite", [0, 13, 8.3], [6.4, 6.6, 3.8]);
  two("hinge", "copper", "brass", [0, 10, 8.4], [6.7, 0.9, 4.2]); two("hinge", "scrap", "brass", [0, 16.1, 8.65], [6.7, 0.9, 3.7]);
  for (const [i, y] of [[0, 9], [1, 8.1]]) c("hinge", "iron", [0, y, 8.6], [5.8 - i * 0.8, 0.8, 4.4 - i * 0.6]);
  c("hinge", "iron", [0, 17.8, 8.9], [4.6, 3.4, 3]);
  two("hinge", "scrap", "andesite", [0, 20.8, 9.4], [9, 2.8, 2.8]); two("hinge", "rusty", "brass", [0, 20.8, 9.4], [2.2, 3.3, 3.3]);
  // the winding cog that lifts: a face a player reads from behind; the salvaged one has lost a tooth
  bone("cog", null, [0, 13, 10.5]);
  disc("cog", "brass", [0, 13, 10.5], 2.2, 0.8, "z", T2); disc("cog", "copper", [0, 13, 10.5], 2.2, 0.8, "z", T1);
  for (let i = 0; i < 8; i++) { const a = (i * 45 + 22.5) / D, p = [Math.cos(a) * 2.5, 13 + Math.sin(a) * 2.5, 10.5], o = { rot: [0, 0, i * 45 + 22.5] }; if (i !== 2) c("cog", "copper", p, [0.9, 0.9, 0.7], { ...o, ...T1 }); c("cog", "brass", p, [0.9, 0.9, 0.7], { ...o, ...T2 }); }
  c("cog", "iron", [0, 13, 11], [1.4, 1.4, 0.8], { rot: [0, 0, 45] });
  // the pressure hoses up to the shoulders; the salvaged left one is torn off short
  for (const s of [-1, 1]) { const o = s < 0 ? T2 : {}; pipe([s * 2.7, 14.6, 10.4], [s * 2.7, 18, 11], o); pipe([s * 2.7, 18, 11], [s * 3, 20.4, 10.9], o); }
  c("hinge", "copper", [-2.8, 15.2, 10.7], [0.9, 2.4, 0.9], { ...T1, rot: [24, 0, 12] });

  // the arms: each part is built standing up from its joint, one over the other, and turned at the joint to reach the load
  for (const s of [-1, 1]) {
    const n = s < 0 ? "l" : "r", x = s * SH[0], [, y, z] = SH, ey = y + L1, wy = ey + L2, at = reach(s, tilt);
    const u = bone("arm_" + n, null, [x, y, z], at.arm), f = bone("fore_" + n, u, [x, ey, z], at.fore), k = bone("hand_" + n, f, [x, wy, z], at.hand);
    disc(u, "brass", [x, y, z], 2.4, 3.6, "z", T2); disc(u, s < 0 ? "rusty" : "brass", [x, y, z], 2.4, 3.6, "z", T1); c(u, "iron", [x, y, z], [1.8, 1.8, 4.4], { rot: [0, 0, 45] });
    c(u, "iron", [x, y + L1 / 2, z], [2.4, L1, 2.6]); two(u, s < 0 ? "primer" : "rusty", "andesite", [x, y + L1 / 2 + 0.2, z], [3.4, L1 - 4, 3.4]);
    disc(f, "brass", [x, ey, z], 2.1, 3.8, "z", s > 0 ? {} : T2); if (s < 0) disc(f, "copper", [x, ey, z], 2.1, 3.8, "z", T1); c(f, "iron", [x, ey, z], [1.5, 1.5, 4.6], { rot: [0, 0, 45] });
    // the salvaged left fore arm has lost its casing: two bare rails and their rungs are left
    const o = s < 0 ? T2 : {};
    c(f, "iron", [x, ey + L2 / 2, z], [2, L2 - 1, 2.2], o); c(f, "andesite", [x, ey + 4.4, z], [3, 3.6, 3], T2); if (s > 0) c(f, "rusty", [x, ey + 4.4, z], [3, 3.6, 3], T1); c(f, "brass", [x, ey + 6.6, z], [2.8, 0.9, 2.8], o);
    if (s < 0) { for (const e of [-1, 1]) c(f, "scrap", [x + e * 0.9, ey + L2 / 2, z], [0.9, L2 - 1, 1.6], T1); for (const e of [3, 5, 7]) c(f, "copper", [x, ey + e, z], [1.6, 0.7, 1], { ...T1, rot: [0, 0, e === 5 ? 20 : 0] }); }
    // the hand: a broad plate on a knuckle, its lips hooked round the load's front and back
    const px = x - s * (WR - H - 0.5);
    c(k, "iron", [x, wy, z], [1.9, 2.6, 2.6]); two(k, s < 0 ? "copper" : "scrap", "brass", [px + s * 0.1, wy, z], [1.1, 5.4, C + 1.4]); c(k, "iron", [px + s * 0.5, wy, z], [1, 3.6, 6.4]);
    for (const q of [-1, 1]) { const p = [px - s * 0.7, wy, z + q * (H + 0.45)]; c(k, s < 0 ? "copper" : "scrap", p, [2.2, 5.4, 0.8], { ...T1, ...(s < 0 && q > 0 && { rot: [0, -28, 0] }) }); c(k, "brass", p, [2.2, 5.4, 0.8], T2); }
  }
  bone("load", null, UP, tilt);
}

module.exports = pack({ page: "lifter", about: "the Lifter, a pack of the Diver's: two arms on a hinge block that carry one block over its head", hair: HAIR, draw });
