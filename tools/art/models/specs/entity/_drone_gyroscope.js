// The Drone's nested gyroscope for the game, made from the owner's approved page model (shells-1221/bodies/drone.js) with its own colours, texel for texel.
const fs = require("fs"), vm = require("vm"), S = "/home/void/Projects/reclaimer-audit/shells-1221/";
const F = 0.51 / 0.4;                                              // the page's scale over the Drone size class's
const POD = { 45: "fr", 135: "fl", 225: "bl", 315: "br" }, POD_AT = 14, Y = 17;
/** Pieces whose faces would share a plane with a neighbour's in the game's coarser depth: grown a hair more. */
const APART = { 67: 0.075, 115: 0.035, 116: 0.035, 169: 0.035, 171: 0.035, 175: 0.035, 192: 0.06, 199: 0.035, 200: 0.035 };
const box = vm.createContext({ Math, Object, module: {} });
vm.runInContext(fs.readFileSync(S + "base.js", "utf8") + "\nconst MODULES = new Proxy({}, { get: () => [] });\n" + fs.readFileSync(S + "bodies/drone.js", "utf8") + "\nthis.K = { drone, texel };", box);
const { drone, texel } = box.K, hex = c => "#" + c.map(v => Math.round(v * 255).toString(16).padStart(2, "0")).join("").toUpperCase();
module.exports = tier => {
  const src = drone(), v3 = v => v.map(q => q * F);
  const nameOf = n => n.startsWith("pod") ? "pod_" + POD[n.slice(3)] : n;
  return {
    about: "the Drone's body: a gyroscope, five things turning about one core", tier, density: 1 / F,
    build(m) {
      for (const b of src.bones) m.bone(b.name === "root" ? "body" : nameOf(b.name), b.parent < 0 ? "root" : src.bones[b.parent].name === "root" ? "body" : nameOf(src.bones[b.parent].name), v3(b.pivot), [...b.rot]);
      m.bone("sensor", "yoke", v3([15.3, Y + 1.3, 0]));          // the bracket goes with the sensor section
      // where modules stand: a bone each, so one can lie or hang
      for (const a in POD) { const q = a * Math.PI / 180; m.bone("mount_pod_" + POD[a], "pod_" + POD[a], v3([Math.cos(q) * POD_AT, Y - 1.3, -Math.sin(q) * POD_AT]), [-90, +a, 0]); }
      m.bone("mount_storage", "yoke", v3([-15.3, Y + 1.3, 0]));
      m.bone("mount_lamps", "yoke", v3([0, Y - 11.7, -2]), [-90, 0, 0]);
      m.bone("mount_tool", "arm", v3([0, Y - 17.35, -2.2]));
      m.bone("mount_tool_2", "arm", v3([1.85, Y - 13.9, 0]), [0, 0, -90]); // the claw's second tool lies on the arm's side
      src.cubes.forEach((c, id) => {
        if (c.tex || c.tier && c.tier !== tier || c.fit > 0) return;
        const e = (id * 7 % 11) * 0.011 + (APART[id] || 0), o = c.o.map(v => (v - e) * F), size = c.size.map(v => (v + 2 * e) * F), bone = src.bones[c.bone].name, mid = c.o[0] + c.size[0] / 2;
        // each face's colours as the page paints them: its rows run from the bottom up
        const face = f => cv => { for (let v = 0; v < cv.h; v++) for (let u = 0; u < cv.w; u++) cv.t[v * cv.w + u] = { hex: hex([...texel(c.mat, u, cv.h - 1 - v, cv.w, cv.h, id * 6 + f)]), lit: !!box.K && ["cyan", "hot"].includes(c.mat) }; };
        const paint = {}; ["front", "back", "left", "right", "top", "bottom"].forEach((n, f) => { paint[n] = c2 => { face(f)(c2); own(m, c2, c.mat); if (PLATES.some(q => q(bone, c.mat))) coat(c2); }; });
        m.box(bone === "yoke" && mid > 13.5 ? "sensor" : bone === "root" ? "body" : nameOf(bone), c.mat, o, size, { rot: c.rot && [...c.rot], paint, name: `${bone} ${c.mat} ${id}`, free: "a gyroscope's rings hang by pins" });
      });
    },
    anim: { idle: idle(tier), thrust: thrust(tier) },
  };
};
/** What takes the player's paint: the outer ring's bars, the four pods and the yoke's bars, near three tenths of what is seen. Never a pin, a pipe, the claw, the inner rings or a light. */
const PLATES = [(b, m) => b === "outer" && ["iron", "scrap", "rusty", "primer"].includes(m), (b, m) => b.startsWith("pod") && ["andesite", "rusty", "primer"].includes(m),
  (b, m) => b === "yoke" && ["andesite", "scrap", "rusty", "primer"].includes(m)];
/** Neutral grey as light as the metal under it; where rust shows on a salvaged plate the paint has flaked off. */
function coat(cv) { for (const t of cv.t) if (t.r !== "copper") t.coat = [120, 150, 178, 204, 228, 250][t.i]; }
/** The page's colours are the kit's own ramps: find each one's step, so the kit writes the same colour. */
const R = require("../../kit/kit.js").RAMP, STEP = {}; for (const r of ["andesite", "iron", "brass", "copper", "tan", "cyan", "flame"]) R[r].forEach((h, i) => { STEP[h] = STEP[h] || { r, i }; });
function own(m, cv, mat) { cv.t = cv.t.map(t => { const s = STEP[t.hex]; if (!s) throw new Error("no ramp has " + t.hex); return { ...s, a: 255, k: t.lit ? mat : s.r === "cyan" ? "cyan" : s.r }; }); }
const sway = (L, n, amp, ph = 0) => t => amp * Math.sin(2 * Math.PI * n * t / L + ph), r2 = v => Math.round(v * 1e3) / 1e3;
/** n whole turns in L seconds about an axis (0 x, 1 y), from `from` degrees; each turn starts again, so a change of pose never unwinds more than one. ticks: so many clockwork ticks a turn. */
function spin(L, n, axis, from, ticks) {
  const k = {}, T = L / n, at = (t, a) => { const v = [0, 0, 0]; v[axis] = r2(from + a); k[r2(t)] = v; };
  for (let i = 0; i < n; i++) {
    const t0 = i * T, first = i ? t0 + 0.001 : 0;
    if (!ticks) { at(first, 0); at(t0 + T, 360); continue; }
    at(first, 0);
    for (let j = 0; j < ticks; j++) { const d = T / ticks, a = 360 / ticks; for (const [q, w] of [[0.55, 0.09], [0.8, 0.41], [1, 1]]) at(t0 + (j + q) * d, (j + w) * a); }
  }
  return { rot: k };
}
function idle(tier) {
  const L = 20, one = tier === 1, s = sway.bind(null, L);
  return { length: L, bones: {
    body: { move: t => [0, r2(s(4, 0.8 * F)(t)), 0], step: 0.5 },
    core: { rot: t => [r2(s(3, 4)(t)), r2(s(1, 12)(t)), 0], step: 0.5 },
    yoke: { rot: t => [0, 0, r2(s(2, 5, 1)(t))], step: 0.5 },
    outer: { rot: t => [r2(s(3, 7)(t) - 8), 0, 0], step: 0.5 },
    middle: spin(L, 1, 0, 24, one && 12), inner: spin(L, 2, 1, 35, one && 8), wheel: spin(L, one ? 5 : 8, 1, 0),
    arm: { rot: t => [r2(s(3, 6)(t)), 0, 0], step: 0.5 },
    claw_l: { rot: t => [0, 0, r2(s(5, 6)(t) - 8)], step: 0.4 }, claw_r: { rot: t => [0, 0, r2(8 - s(5, 6)(t))], step: 0.4 },
  } };
}
function thrust(tier) {
  const L = 10, one = tier === 1, s = sway.bind(null, L), still = v => ({ rot: { 0: v, [L]: v } });
  return { length: L, bones: {
    body: { rot: { 0: [8, 0, 0], [L]: [8, 0, 0] }, move: { 0: [0, 0, 0], [L]: [0, 0, 0] } },
    core: still([-8, 0, 0]),
    yoke: { rot: t => [0, 0, r2(s(3, 7)(t))], step: 0.25 },
    outer: { rot: t => [r2(s(2, 5)(t) - 30), 0, 0], step: 0.25 },
    middle: spin(L, 2, 0, 24, one && 12), inner: spin(L, 4, 1, 35, one && 8), wheel: spin(L, one ? 10 : 16, 1, 0),
    arm: still([24, 0, 0]), claw_l: still([0, 0, 10]), claw_r: still([0, 0, -10]),
  } };
}
