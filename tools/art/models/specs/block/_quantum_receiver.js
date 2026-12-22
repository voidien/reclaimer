// The Quantum Receiver, lying (shaft along Z, up +Y) and upright (shaft along Y, an open-hearted dish round it).
const END = require("./_shaft_end.js");
module.exports = upright => ({
  about: "the grand dish: a generator drum with copper windings round the shaft, a brass fork, a wide stepped dish, a cyan focus on four struts" + (upright ? "; for a shaft that stands upright: a level dish with an open heart round it and four focus beads. Part dish turns about y through 0,18,0" : ". Parts dish (nods about x through 0,20,0; turns with mount about y) , focus (moves with dish; its light may follow the power) and mount (the fork, turns about y through 0,17,0)"),
  particle: "andesite", json: { display: { gui: { rotation: [30, 225, 0], translation: [0, -2.6, 0], scale: [0.36, 0.36, 0.36] } } },
  build(m, P) {
    const ax = upright ? "y" : "z", at = t => upright ? [0, 8 + t, 0] : [0, 8, t];
    m.drum(null, "iron", [0, 8, 0], 6.7, 13, ax, { name: "drum", plain: true });
    for (const t of [-1, 1]) {
      m.drum(null, "copper", at(t * 3.3), 7.3, 3.4, ax, { name: "winding" + t, paint: { all: c => { for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) { const k = (upright || c.face === "front" || c.face === "back" ? v : (c.face === "left" || c.face === "right" ? u : v)) % 3; c.set(u, v, "copper:" + [4, 3, 1][k]); } } } });
      m.drum(null, "andesite", at(t * 7), 7.5, 1.7, ax, { name: "end" + t, paint: upright ? { ends: END(6.4) } : { front: END(6.4), back: END(6.4) } });
    }
    m.drum(null, "andesite", [0, 8, 0], 7.7, 1.8, ax, { name: "belt" });
    if (!upright) {
      m.box(null, "iron", [-7.6, 0, -6], [15.2, 2.4, 12], { name: "foot", plain: true, paint: { sides: P.rivets({ every: 5, inset: 0 }) } });
      m.box(null, "andesite", [-4.5, 14.6, -4.5], [9, 1.5, 9], { name: "turntable" });
      m.part("mount"); m.part("dish"); m.part("focus");
      m.box("mount", "brass", [-5.6, 15.8, -2.5], [11.2, 1.5, 5], { name: "fork base" });
      for (const s of [-1, 1]) { m.c("mount", "brass", [s * 4.9, 18.6, 0], [1.6, 4.6, 3.2], { name: "fork" + s }); m.c("mount", "iron", [s * 5.4, 20, 0], [1.6, 2, 2], { name: "pin" + s, plain: true }); }
      const o = { about: [0, 20, 0], rot: [-22.5, 0, 0] }, D = (mat, mid, size, opt) => m.c("dish", mat, mid, size, { ...o, plain: true, ...opt });
      D("iron", [0, 20.2, 0], [7.8, 3, 5], { name: "hub" });
      // three steps, each higher and wider, lighter toward the rim; the outermost edge is brass
      D("iron", [0, 21.9, 0], [15, 1.2, 15], { name: "step 1", paint: { top: c => { const k = (c.w - 1) / 2; for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) { const d = Math.hypot(u - k, v - k); c.set(u, v, d < 1.5 ? "copper:4" : d < 3 ? "copper:2" : u === k || v === k ? "iron:1" : "iron:3"); } } } });
      const step = (y, out, inn, half, cor, i, rim) => {
        const w = out - inn, r = out - w / 2, tone = "andesite:" + i, edge = rim ? P.fill("brass:3") : P.fill("andesite:" + (i - 1)), under = P.fill("iron:3");
        const face = side => ({ sides: edge, bottom: under, top: c => { c.rect(0, 0, c.w, c.h, tone); for (let u = 0; u < c.w; u++) for (let v = 0; v < c.h; v++) { const lies = side === "n" || side === "s", e = { n: c.h - 1 - v, s: v, e: u, w: c.w - 1 - u }[side], k = lies ? u : v, n = lies ? c.w : c.h; if (rim && e === 0) c.set(u, v, "brass:4"); else if (k === n >> 1) c.add(u, v, -2); } } });
        for (const s of [-1, 1]) { D("andesite", [0, y, s * r], [2 * half, 1.8, w], { name: "step z", paint: face(s < 0 ? "n" : "s") }); D("andesite", [s * r, y, 0], [w, 1.8, 2 * half], { name: "step x", paint: face(s < 0 ? "w" : "e") });
          for (const t of [-1, 1]) D("andesite", [s * cor[0], y - 0.05, t * cor[0]], [cor[1], 1.75, cor[1]], { name: "step corner", paint: { sides: edge, bottom: under, top: [P.fill(tone), rim ? c => { for (let j = 0; j < c.w; j++) { c.set(s > 0 ? 0 : -1, j, "brass:4"); c.set(j, t > 0 ? 0 : -1, "brass:4"); } } : () => {}] } }); }
      };
      step(23.2, 10.6, 6.6, 6, [7.3, 3.6], 3, false);
      step(24.7, 14, 10, 7.2, [9.4, 4.6], 4, true);
      // the focus, held by four bent struts (a block's cube turns about one axis only, and the lean of the dish takes it)
      for (const s of [-1, 1]) {
        D("brass", [s * 8.4, 26.2, 0], [1.2, 5.4, 1.2], { name: "strut x" }); D("brass", [s * 5, 28.5, 0], [6.8, 1, 1.1], { name: "strut arm x" });
        D("brass", [0, 26.2, s * 8.4], [1.2, 5.4, 1.2], { name: "strut z" }); D("brass", [0, 28.55, s * 5], [1.1, 1, 6.8], { name: "strut arm z" });
      }
      m.c("dish", "iron", [0, 30.5, 0], [2.6, 1, 2.6], { ...o, plain: true, name: "focus cap" });
      m.c("focus", "cyan", [0, 28.5, 0], [4.4, 3.4, 4.4], { ...o, name: "focus" });
    } else {
      m.part("dish"); m.part("focus");
      for (const s of [-1, 1]) { m.c(null, "brass", [s * 7.35, 13, 0], [1.2, 9.4, 3], { name: "fork x" }); m.c(null, "brass", [0, 13, s * 7.35], [3, 9.4, 1.2], { name: "fork z" }); }
      const flat = (k, rim) => ({ all: P.fill("andesite:" + k), sides: rim ? P.fill("brass:3") : [] });
      m.ring("dish", [0, 18, 0], 6, 1.2, 4, "y", "iron", { name: "step 1", plain: true });
      m.ring("dish", [0, 19.2, 0], 9.2, 1.6, 3.4, "y", "andesite", { name: "step 2", paint: flat(3) });
      m.ring("dish", [0, 20.6, 0], 12.3, 1.6, 3.4, "y", "andesite", { name: "step 3", paint: flat(4, true) });
      for (const s of [-1, 1]) {
        m.c("dish", "brass", [s * 7.2, 23, 0], [1.2, 8, 1.2], { rot: [0, 0, s * 22.5], name: "strut x" }); m.c("dish", "brass", [0, 23, s * 7.2], [1.2, 8, 1.2], { rot: [s * -22.5, 0, 0], name: "strut z" });
        m.c("focus", "cyan", [s * 5, 26.8, 0], [2.4, 2.4, 2.4], { name: "focus x" }); m.c("focus", "cyan", [0, 26.8, s * 5], [2.4, 2.4, 2.4], { name: "focus z" });
      }
    }
  },
});
