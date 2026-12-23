// The Diver's first pack as the owner approved it on the bodies page (2026-12-21): a little flyer built like the suit's own helmet, sitting in a forked
// cradle with its crate on a tray. Written in the page's own units and axes (the Diver's front -Z, so the pack stands out to +Z), with the page's own
// colours, texel for texel; build() turns it about for the file. Left and right in the names are the bot's own: it looks out behind the Diver.
const { diver, texel } = require("../entity/_diver_page.js");
const D = 180 / Math.PI, E = Math.tan(Math.PI / 8);
/** The page's middle of the hatch's face: 0 0 0 of the file. */
const HATCH = [0, 11.8, 5.8];
/** Pieces whose faces would share a plane with a neighbour's: grown a hair more. By their number in the pack. */
const APART = { 0: 0.075, 1: 0.06, 11: 0.03, 27: 0.06, 35: 0.06, 39: -0.045, 43: 0.06, 47: -0.045, 59: 0.03, 71: 0.06, 118: 0.06, 123: 0.06, 126: -0.03 };
/** The page's point p in the spec's axes: turned half round about the hatch. */
const at = p => [HATCH[0] - p[0], p[1] - HATCH[1], HATCH[2] - p[2]].map(v => v + 0);

function cubes(bone) {
  const out = [], T1 = { tier: 1 }, T2 = { tier: 2 }, c = (b, mat, mid, size, o = {}) => out.push({ bone: b, mat, mid, size, ...o });
  // one metal on the salvaged one, another on the clean one ("" = missing)
  const two = (b, a, e, p, s, o) => { if (a) c(b, a, p, s, { ...o, ...T1 }); if (e) c(b, e, p, s, { ...o, ...T2 }); };
  const drum = (b, mats, p, r, h, o) => { for (let i = 0; i < 4; i++) c(b, mats[i % mats.length], p, [2 * r, h, 2 * r * E + 0.05], { ...o, rot: [0, i * 45, 0] }); };
  const hoop = (b, p, r, w, t, axis, mats, o) => { const len = 2 * r * E + t * 0.4; for (let i = 0; i < 8; i++) { const mat = mats[i % mats.length], a = i * 45, q = a / D; if (!mat) continue;
    if (axis === "z") c(b, mat, [p[0] + Math.cos(q) * r, p[1] + Math.sin(q) * r, p[2]], [t, len, w], { rot: [0, 0, a], ...o }); else c(b, mat, [p[0] + Math.cos(q) * r, p[1], p[2] - Math.sin(q) * r], [t, w, len], { rot: [0, a, 0], ...o }); } };
  const bar = (b, mat, a, e, w) => { const d = [0, 1, 2].map(i => e[i] - a[i]), L = Math.hypot(...d); c(b, mat, [0, 1, 2].map(i => (a[i] + e[i]) / 2), [w, w, L], { rot: [-Math.asin(d[1] / L) * D, Math.atan2(d[0], d[2]) * D, 0] }); };
  const BY = 15.8, BZ = 10.4, CY = BY - 4.5;                        // the bot docked: its body's middle, its crate's middle

  // the cradle, which stays: a back plate, a tray for the crate, a fork that takes the bot by the waist
  bone("cradle", null, HATCH);
  two("cradle", "rusty", "andesite", [0, 11.8, 6.4], [4.6, 7.6, 1.3]); two("cradle", "scrap", "iron", [0, 11.8, 6.3], [6, 4.4, 1]);
  two("cradle", "copper", "brass", [0, 15.3, 6.6], [5.2, 1.1, 1.8]); two("cradle", "scrap", "brass", [0, 8.3, 6.6], [5.2, 1.1, 1.8]);
  for (const y of [10.6, 12.2]) c("cradle", "copper", [0, y, 7.2], [2.4, 0.7, 0.7]);                 // the contacts it charges from
  c("cradle", "iron", [0, 8.7, 9.8], [4.6, 0.8, 5.6]); two("cradle", "scrap", "brass", [0, 9.1, 12.7], [5, 1.4, 0.7]);
  for (const s of [-1, 1]) { two("cradle", s < 0 ? "copper" : "scrap", "brass", [s * 2.55, 9.1, 9.9], [0.6, 1.3, 5.4]); bar("cradle", "iron", [s * 1.8, 8.2, 11.2], [s * 1.8, 7.7, 6.8], 0.8); }
  // two prongs, flared at the tips to guide it in; one of the salvaged ones is bent away
  two("cradle", "copper", "brass", [-3.15, 14.2, 9.2], [0.7, 1.2, 5]); two("cradle", "copper", "brass", [-3.4, 14.2, 12.1], [0.7, 1.2, 1.5], { rot: [0, -24, 0] });
  c("cradle", "brass", [3.15, 14.2, 9.2], [0.7, 1.2, 5], T2); c("cradle", "brass", [3.4, 14.2, 12.1], [0.7, 1.2, 1.5], { ...T2, rot: [0, 24, 0] });
  c("cradle", "scrap", [3.15, 14.2, 7.9], [0.7, 1.2, 2.4], T1); c("cradle", "scrap", [3.3, 13.7, 10], [0.7, 1.2, 2.6], { ...T1, rot: [24, 8, 0] });

  // the bot, turned and moved about its body's middle
  bone("bot", null, [0, BY, BZ]);
  drum("bot", ["andesite"], [0, BY, BZ], 2.45, 3.2, T2); drum("bot", ["rusty", "primer", "scrap", "rusty"], [0, BY, BZ], 2.45, 3.2, T1);
  drum("bot", ["brass"], [0, BY - 1.75, BZ], 2.1, 0.8, T2); drum("bot", ["copper"], [0, BY - 1.75, BZ], 2.1, 0.8, T1);
  drum("bot", ["brass"], [0, BY + 1.85, BZ], 1.9, 0.9, T2); drum("bot", ["scrap", "rusty"], [0, BY + 1.85, BZ], 1.9, 0.9, T1);
  // its eye: a porthole like the suit's
  hoop("bot", [0, BY + 0.1, BZ + 2.5], 1.55, 1.2, 0.65, "z", ["brass"], T2); hoop("bot", [0, BY + 0.1, BZ + 2.5], 1.55, 1.2, 0.65, "z", ["brass", "copper", "scrap", "brass", "", "copper", "brass", "copper"], T1);
  c("bot", "cyan", [0, BY + 0.1, BZ + 2.2], [2.3, 2.3, 1.2]); c("bot", "hot", [0, BY + 0.1, BZ + 2.75], [1, 1, 0.4]);
  // the winding key on its back, and a lifting loop on the crown
  c("bot", "iron", [0, BY + 0.2, BZ - 2.6], [0.6, 0.6, 0.8]); two("bot", "copper", "brass", [0, BY + 0.2, BZ - 2.9], [2.2, 1, 0.4]);
  two("bot", "", "iron", [0, BY + 3.2, BZ], [1.8, 0.5, 0.6]); for (const s of [-1, 1]) two("bot", s < 0 ? "scrap" : "", "iron", [s * 0.75, BY + 2.7, BZ], [0.5, 1, 0.6]);
  // two fans, each in a shroud on a stub arm; one of the salvaged ones has lost half its shroud
  for (const s of [-1, 1]) {
    const q = [s * 4.7, BY + 2.7, BZ], f = bone(s < 0 ? "fan_r" : "fan_l", "bot", q);
    bar("bot", "iron", [s * 1.4, BY + 1.5, BZ], [s * 4.7, BY + 2, BZ], 0.9);
    c("bot", "iron", [s * 4.7, BY + 2.2, BZ], [1, 0.9, 1]); c("bot", "iron", [s * 4.7, BY + 2, BZ], [0.5, 0.5, 4]);
    hoop("bot", q, 2, 1.3, 0.45, "y", ["copper"], T2);
    hoop("bot", q, 2, 1.3, 0.45, "y", s < 0 ? ["copper", "scrap", "copper", "copper"] : ["copper", "", "", "scrap", "copper", "copper", "scrap", ""], T1);
    c(f, "brass", [q[0], q[1] + 0.2, q[2]], [0.8, 0.9, 0.8]); for (const a of [25, 115]) c(f, "iron", q, [3.3, 0.3, 0.8], { rot: [0, a, 0] });
  }
  // hook arms, each turning at its shoulder, and the crate they hold
  for (const s of [-1, 1]) {
    const a = bone(s < 0 ? "arm_r" : "arm_l", "bot", [s * 2.1, BY - 1.6, BZ]), M = s < 0 ? "copper" : "scrap";
    c(a, "iron", [s * 2.1, BY - 1.8, BZ], [1, 1, 1.4]); two(a, M, "brass", [s * 2.15, CY + 0.7, BZ], [0.5, 4.2, 1]); two(a, M, "brass", [s * 1.7, CY - 1.65, BZ], [1.3, 0.5, 1]);
  }
  bone("crate", "bot", [0, CY, BZ]);
  c("crate", "tan", [0, CY, BZ], [3.5, 3, 3.5]);
  for (const x of [-1, 1]) for (const z of [-1, 1]) two("crate", "scrap", "iron", [x * 1.5, CY, BZ + z * 1.5], [0.8, 3.1, 0.8]);
  two("crate", "scrap", "iron", [0, CY + 1.4, BZ], [1, 0.5, 3.8]); c("crate", "copper", [0, CY + 0.3, BZ], [1.1, 1.1, 3.9]);
  return out;
}

const FACE = ["front", "back", "left", "right", "top", "bottom"], TURNED = [1, 0, 3, 2, 4, 5];
module.exports = tier => ({
  about: "the Runner, the Diver's first pack: a small flying bot in a cradle, with the crate it carries", tier,
  apart: ["bot", "crate"],                                           // hidden while it is out, and while it carries nothing
  build(m) {
    const first = diver().cubes.length, list = cubes((name, parent, p) => m.bone(name, parent || m.root, at(p)));
    list.forEach((c, n) => {
      if (c.tier && c.tier !== tier) return;
      const id = first + n, e = (id * 7 % 11) * 0.011 + (APART[n] || 0), paint = {};   // the page's own hair and colours come from the page's number
      FACE.forEach((name, i) => { const f = TURNED[i]; paint[name] = cv => { for (let v = 0; v < cv.h; v++) for (let u = 0; u < cv.w; u++) { const t = texel(c.mat, u, cv.h - 1 - v, cv.w, cv.h, id * 6 + f); cv.t[v * cv.w + u] = { ...t, a: 255, k: ["cyan", "hot"].includes(c.mat) ? c.mat : t.r }; } }; });
      m.c(c.bone, c.mat, at(c.mid), c.size.map(v => v + 2 * e), { rot: c.rot && [-c.rot[0], c.rot[1], -c.rot[2]].map(v => v + 0), paint, name: `${c.bone} ${c.mat} ${n}` });
    });
  },
});
module.exports.APART = APART;
