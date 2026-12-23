// What the Diver's packs share. Each is drawn as the owner approved it on the bodies page (2026-12-21): written in the page's own units and axes (the
// Diver's front -Z, so a pack stands out to +Z), with the page's own colours, texel for texel; build() turns it about for the file.
const { texel } = require("../entity/_diver_page.js");
const D = 180 / Math.PI, E = Math.tan(Math.PI / 8);
/** The page's middle of the hatch's face: 0 0 0 of the file. */
const HATCH = [0, 11.8, 5.8];
/** The number of a pack's first cube on the page: a cube's colours, and the hair it is grown by, come from its number. */
const FIRST = { runner: 563, waker: 701, lifter: 850, crew: 989 };
/** The page's point p in the spec's axes, turned half round about the hatch, and a turn (degrees about x, y, z) in them. */
const at = p => [HATCH[0] - p[0], p[1] - HATCH[1], HATCH[2] - p[2]].map(v => v + 0), turned = r => [-r[0], r[1], -r[2]].map(v => v + 0);
/** The page's hands. put: (cube) => {}. A material for each look is given as two, the salvaged one's first ("" = missing there). */
function hands(put) {
  const T1 = { tier: 1 }, T2 = { tier: 2 }, c = (bone, mat, mid, size, o = {}) => put({ bone, mat, mid, size, ...o });
  const two = (b, a, e, p, s, o) => { if (a) c(b, a, p, s, { ...o, ...T1 }); if (e) c(b, e, p, s, { ...o, ...T2 }); };
  // an eight-sided drum of four crossed slabs, standing on `axis`
  const drum = (b, mats, p, r, h, axis, o) => { for (let i = 0; i < 4; i++) { const w = 2 * r, e = 2 * r * E + 0.05, a = i * 45, mat = mats[i % mats.length];
    if (axis === "z") c(b, mat, p, [w, e, h], { ...o, rot: [0, 0, a] }); else if (axis === "x") c(b, mat, p, [h, e, w], { ...o, rot: [a, 0, 0] }); else c(b, mat, p, [w, h, e], { ...o, rot: [0, a, 0] }); } };
  const hoop = (b, p, r, w, t, axis, mats, o) => { const len = 2 * r * E + t * 0.4; for (let i = 0; i < 8; i++) { const mat = mats[i % mats.length], a = i * 45, q = a / D; if (!mat) continue;
    if (axis === "z") c(b, mat, [p[0] + Math.cos(q) * r, p[1] + Math.sin(q) * r, p[2]], [t, len, w], { rot: [0, 0, a], ...o }); else c(b, mat, [p[0] + Math.cos(q) * r, p[1], p[2] - Math.sin(q) * r], [t, w, len], { rot: [0, a, 0], ...o }); } };
  // a bar from one point to another, w thick; over: how far it runs past its ends, both together
  const bar = (b, mat, a, e, w, o, over = 0) => { const d = [0, 1, 2].map(i => e[i] - a[i]), L = Math.hypot(...d); c(b, mat, [0, 1, 2].map(i => (a[i] + e[i]) / 2), [w, w, L + over], { ...o, rot: [-Math.asin(d[1] / L) * D, Math.atan2(d[0], d[2]) * D, 0] }); };
  return { T1, T2, c, two, drum, hoop, bar };
}
const FACE = ["front", "back", "left", "right", "top", "bottom"], TURNED = [1, 0, 3, 2, 4, 5];
/**
 * The spec of a pack for a look. draw(hands, bone, tier) makes its cubes and its bones: bone(name, parent or null, the page's pivot, its turn at rest).
 * hair: by a cube's number in the pack, how much more it is grown, where its faces would share a plane with a neighbour's.
 */
module.exports = ({ page, about, apart, hair = {}, draw }) => tier => ({
  about, tier, ...(apart && { apart }),
  build(m) {
    const list = [];
    draw(hands(c => list.push(c)), (name, parent, p, rot = [0, 0, 0]) => m.bone(name, parent || m.root, at(p), turned(rot)), tier);
    list.forEach((c, n) => {
      if (c.tier && c.tier !== tier) return;
      const id = FIRST[page] + n, e = (id * 7 % 11) * 0.011 + (hair[n] || 0), paint = {};
      FACE.forEach((name, i) => { const f = TURNED[i]; paint[name] = cv => { for (let v = 0; v < cv.h; v++) for (let u = 0; u < cv.w; u++) { const t = texel(c.mat, u, cv.h - 1 - v, cv.w, cv.h, id * 6 + f); cv.t[v * cv.w + u] = { ...t, a: 255, k: ["cyan", "hot"].includes(c.mat) ? c.mat : t.r }; } }; });
      m.c(c.bone, c.mat, at(c.mid), c.size.map(v => v + 2 * e), { rot: c.rot && turned(c.rot), paint, name: `${c.bone} ${c.mat} ${n}`, ...(c.keep && { keep: true }) });
    });
  },
});
Object.assign(module.exports, { D, HATCH });
