// The Steam Turbine, lying (shaft along Z, up +Y) and upright (shaft along Y). Boiler and casing are solid to 6.6 or more from the shaft's
// line, so the turning cross shows only at the two ends.
const END = require("./_shaft_end.js");
const { P: Q } = require("../../kit/kit.js"), DIAL = Q.pixels(0, 0, ["bbbbb", "bwwrd", "bwrwd", "bwwwd", "bdddd"], { b: "brass:4", d: "brass:2", w: "metallic:5", r: "red:1" });
module.exports = upright => ({
  about: "a steam turbine: a copper boiler with brass bands on an iron firebox, a stepped andesite turbine casing with blade fins, a steam pipe over the top, a hopper mouth and an exhaust stack, a pressure dial" + (upright ? "; for a shaft that stands upright: boiler below, turbine above, pipe, hopper and stack on the sides" : "") + ". Static; the ember is part fire, so it can be shown only while it burns",
  particle: "copper", json: { display: { gui: { rotation: [30, 225, 0], translation: [0, -0.8, 0], scale: [0.56, 0.56, 0.56] } } },
  build(m, P) {
    const ax = upright ? "y" : "z", A = t => upright ? [0, 8 - t, 0] : [0, 8, t], dark = upright ? { ends: P.fill("copper:1") } : { front: P.fill("copper:1"), back: P.fill("copper:1") }, end = upright ? { ends: END(6.4) } : { front: END(6.4), back: END(6.4) };
    // t runs along the shaft: the boiler on t < 0 (front when lying, top when upright), so turned over for the upright one
    const s = upright ? -1 : 1, at = t => A(t * s);
    m.drum(null, "copper", at(-4), 7.2, 6.6, ax, { name: "boiler", paint: dark });
    m.drum(null, "brass", at(-7.2), 7.5, 1.2, ax, { name: "boiler end", paint: end }); m.drum(null, "brass", at(-1.4), 7.5, 1, ax, { name: "band", paint: dark });
    // the casing: three steps, blades standing in the gap between the first two
    m.drum(null, "iron", at(0.9), 6.7, 4.4, ax, { name: "rotor case", plain: true, paint: upright ? { ends: P.fill("pit") } : {} });
    m.cog(null, "metallic", at(1), 7.5, 1.5, ax, { fine: true, tooth: 0.9, name: "blades" });
    m.drum(null, "andesite", at(3.6), 7.8, 2.4, ax, { name: "casing 1" });
    m.drum(null, "andesite", at(5.6), 7.3, 2.4, ax, { name: "casing 2" });
    m.drum(null, "brass", at(7.2), 7, 1.2, ax, { name: "turbine end", paint: end });
    m.part("fire");
    if (!upright) {
      m.box(null, "iron", [-7.8, 0, -6.5], [15.6, 5, 6], { name: "firebox", plain: true, paint: { sides: P.rivets({ every: 7 }) } });
      m.box(null, "andesite", [-6.5, 0, 1.8], [13, 2.4, 4.8], { name: "turbine foot", plain: true });
      for (const x of [-1, 1]) {
        m.c(null, "brass", [x * 7.6, 2.7, -3.5], [0.7, 3.8, 5.4], { name: "door" + x, paint: { sides: P.pit(1, 1, 3, 2) } });
        m.c("fire", "ember", [x * 7.7, 2.7, -3.5], [0.6, 1.9, 3.4], { name: "ember" + x, paint: { sides: c => { for (let u = 0; u < c.w; u += 2) for (let v = 0; v < c.h; v++) c.set(u, v, "ember:" + (v ? 2 : 1)); for (let u = 1; u < c.w; u += 2) for (let v = 0; v < c.h; v++) c.set(u, v, "iron:1"); } } });
      }
      // on top: hopper over the boiler, stack over the turbine, the steam pipe beside them
      m.box(null, "iron", [-3.5, 14.4, -7.2], [6, 2.4, 6], { name: "hopper", plain: true, paint: { top: P.pit(1, 1, 4, 4) } });
      m.box(null, "brass", [-3.9, 16.2, -7.6], [6.8, 0.9, 1.3], { name: "lip front" }); m.box(null, "brass", [-3.9, 16.2, -2.1], [6.8, 0.9, 1.3], { name: "lip back" });
      m.box(null, "brass", [-3.85, 16.25, -6.4], [1.3, 0.8, 4.4], { name: "lip left" }); m.box(null, "brass", [1.55, 16.25, -6.4], [1.3, 0.8, 4.4], { name: "lip right" });
      m.box(null, "iron", [-3.2, 14, 2.6], [3.6, 5.2, 3.6], { name: "stack", plain: true, paint: { sides: P.scorch("top", 2), top: P.pit(1, 1, 2, 2) } });
      m.box(null, "brass", [-3.6, 17, 2.2], [4.4, 1, 4.4], { name: "stack band" });
      m.pipe(null, "copper", [[5, 12.4, -4], [5, 16.4, -4], [5, 16.4, 4.6], [5, 12.4, 4.6]], 2.2, { collar: "brass", name: "steam pipe" });
      m.c(null, "brass", [6.4, 16.4, 0.3], [1.1, 5, 5], { name: "dial", paint: { right: DIAL, left: P.fill("brass:2") } });
    } else {
      m.box(null, "iron", [-7.8, 0, -7.8], [15.6, 1.6, 15.6], { name: "sole", plain: true, paint: { ends: c => { const mid = (c.w - 1) / 2; for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) if (Math.hypot(u - mid, v - mid) < 6.6) c.set(u, v, "pit"); } } });
      for (const x of [-1, 1]) {
        m.box(null, "iron", [x > 0 ? 4 : -7.7, 1.4, -4], [3.7, 6.3, 8], { name: "firebox" + x, plain: true });
        m.c(null, "brass", [x * 7.55, 4.2, 0], [0.7, 3.8, 5.4], { name: "door" + x, paint: { sides: P.pit(1, 1, 3, 2) } });
        m.c("fire", "ember", [x * 7.7, 4.2, 0], [0.58, 1.9, 3.4], { name: "ember" + x, paint: { sides: c => { for (let u = 0; u < c.w; u++) for (let v = 0; v < c.h; v++) c.set(u, v, u % 2 ? "iron:1" : "ember:" + (v ? 2 : 1)); } } });
      }
      // in the four corners: steam pipe and stack; the hopper stands at the front, open to the top
      m.pipe(null, "copper", [[4.4, 4.4, -6.6], [6.6, 4.4, -6.6], [6.6, 12, -6.6], [4.4, 12, -6.6]], 1.9, { collar: "brass", name: "steam pipe" });
      m.box(null, "iron", [-7.9, 1.4, 4.7], [3.2, 18, 3.2], { name: "stack", plain: true, paint: { sides: P.scorch("top", 3), top: P.pit(1, 1, 1, 1) } });
      m.box(null, "brass", [-7.98, 16.8, 4.4], [3.7, 1, 3.55], { name: "stack band" });
      m.box(null, "iron", [-7.8, 6.6, -7.8], [5, 3.4, 5], { name: "hopper", plain: true, paint: { top: P.pit(1, 1, 3, 3) } }); m.box(null, "brass", [-7.95, 9.2, -7.95], [5.3, 0.9, 1.2], { name: "hopper lip" }); m.box(null, "brass", [-7.9, 9.15, -6.8], [1.2, 0.9, 4.1], { name: "hopper lip side" });
      m.c(null, "brass", [0, 10.4, 7.4], [5, 5, 1], { name: "dial", paint: { back: DIAL } });
    }
  },
});
