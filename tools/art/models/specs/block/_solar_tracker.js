// The Solar Tracker, Mk I and Mk II, lying (shaft along Z, up +Y) and upright (shaft along Y, petals split round it).
// The drum is solid but for its ends: the turning cross of MachineRotorRenderer reaches 6.2 out from the shaft's line and runs inside it.
const END = require("./_shaft_end.js");
module.exports = (mk2, upright) => ({
  about: (mk2 ? "the Mk II sun-catcher: four gold-foiled petals in a V, copper edges, two yoke arms" : "the sun-catcher: two dark petals in brass frames on a leaning yoke") + (upright ? ", for a shaft that stands upright: the petals part round it" : ", over a drum round the shaft") + `. Part yoke (petals, arms, eye): a renderer may lean it a few degrees about z through 0,${upright ? 17 : 16},0`,
  particle: "andesite", json: { display: { gui: { rotation: [30, 225, 0], translation: [0, -1, 0], scale: [0.55, 0.55, 0.55] } } },
  build(m, P) {
    m.mat("foil", { ramp: ["#6E4B1C", "#96682A", "#E0B054", "#F7B955", "#FFE29A", "#FFF6D8"], b: 3 });
    const edge = mk2 ? "copper" : "brass";
    // cells: dark squares in a thin grid, one glint each; Mk II has a border of gold foil
    const cells = c => { for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) { const rim = mk2 && (u === 0 || v === 0 || u === c.w - 1 || v === c.h - 1), x = mk2 ? u - 1 : u, y = mk2 ? v - 1 : v; c.set(u, v, rim ? "foil:" + ((u + v) % 3 ? 3 : 4) : mk2 ? (u + v === 4 ? "glass:4" : u + v === 5 ? "glass:3" : "glass:2") : x % 3 === 2 || y % 3 === 2 ? "glass:0" : x % 3 === 0 && y % 3 === 0 ? "glass:4" : "glass:3"); } };
    /** A petal, its middle and size as if flat, leaned with its yoke. */
    const petal = (mid, w, d, o) => {
      m.c("yoke", edge, mid, [w, 0.9, d], { ...o, name: "petal" }); m.c("yoke", "glass", [mid[0], mid[1] + 0.4, mid[2]], [w - 1.6, 0.5, d - 1.6], { ...o, name: "cells", paint: { top: cells } });
      m.c("yoke", "iron", [mid[0], mid[1] - 0.6, mid[2]], [w - 3, 0.6, 1.4], { ...o, name: "petal rib", plain: true });
    };
    m.part("yoke");
    if (!upright) {
      m.box(null, "iron", [-7.5, 0, -6], [15, 2.6, 12], { name: "foot", plain: true, paint: { sides: P.rivets({ every: 5, inset: 0 }) } });
      m.drum(null, "andesite", [0, 8, 0], 6.9, 13, "z", { name: "drum", paint: { front: END(), back: END() } });
      for (const s of [-1, 1]) m.ring(null, [0, 8, s * 7.2], 6.9, 1.5, 1.2, "z", "brass", { name: "bearing" + s });
      if (mk2) for (const s of [-1, 1]) m.drum(null, "copper", [0, 8, s * 2.6], 7.15, 1.4, "z", { name: "band" + s, paint: { front: P.fill("copper:2"), back: P.fill("copper:2") } });
      else m.drum(null, "iron", [0, 8, 0], 7.15, 3.4, "z", { name: "band" });
      if (!mk2) {
        // one plane, leaned at the sun: low on the one side, high on the other
        const o = { about: [0, 16, 0], rot: [0, 0, 22.5] };
        m.c(null, "brass", [0, 15.2, 0], [4.4, 1.8, 3], { name: "saddle" });
        m.c("yoke", "brass", [0, 16.4, 0], [14, 1.2, 1.5], { ...o, name: "yoke arm" });
        for (const s of [-1, 1]) petal([0, 16.7, s * 4.4], 15.4, 6.6, o);
        m.c("yoke", "iron", [0, 17.3, 0], [2.6, 1.2, 1.9], { ...o, name: "eye seat", plain: true }); m.c("yoke", "cyan", [0, 18.1, 0], [1.6, 0.9, 1.2], { ...o, name: "eye" });
      } else {
        for (const s of [-1, 1]) m.c(null, "brass", [0, 15.2, s * 3.9], [4.4, 1.9, 2.2], { name: "saddle" + s });
        m.c("yoke", "brass", [0, 16.5, 0], [2, 1.2, 14.6], { name: "yoke spine" });
        for (const s of [-1, 1]) { const o = { about: [s * 0.8, 16.3, 0], rot: [0, 0, s * 22.5] };
          for (const t of [-1, 1]) { m.c("yoke", "brass", [s * 4, 15.4, t * 3.9], [6.4, 0.9, 1.6], { ...o, name: "yoke arm" }); petal([s * 4.5, 16.4, t * 3.95], 7.2, 7.4, o); } }
        m.c("yoke", "iron", [0, 17.4, 0], [1.9, 1.2, 2.4], { name: "eye seat", plain: true }); m.c("yoke", "cyan", [0, 18.4, 0], [1.4, 1.2, 1.4], { name: "eye" });
      }
    } else {
      m.drum(null, "andesite", [0, 8, 0], 6.9, 13, "y", { name: "drum", paint: { ends: END() } });
      for (const y of [0.8, 15.2]) m.ring(null, [0, y, 0], 6.9, 1.5, 1.2, "y", "brass", { name: "bearing" + y });
      if (mk2) for (const s of [-1, 1]) m.drum(null, "copper", [0, 8 + s * 2.6, 0], 7.15, 1.4, "y", { name: "band" + s, paint: { ends: P.fill("copper:2") } });
      else m.drum(null, "iron", [0, 8, 0], 7.15, 3.4, "y", { name: "band" });
      for (const s of [-1, 1]) {
        const o = { about: [s * 3, 17.6, 0], rot: [0, 0, s * 22.5] };
        for (const z of mk2 ? [-3.9, 3.9] : [0]) m.c(null, "brass", [s * 7.35, 13.8, z], [1.2, 11.2, 1.8], { name: "post", paint: { sides: P.bolt(0, 1) } });
        if (mk2) for (const t of [-1, 1]) petal([s * 5.35, 17.9, t * 3.95], 4.8, 7.4, o);
        else petal([s * 5.35, 17.9, 0], 4.8, 15, o);
        m.c("yoke", "brass", [0, 17.55, s * (mk2 ? 3.9 : 6.7)], [8.4, 0.8, 1.2], { name: "yoke bar" + s });
      }
      m.c("yoke", "iron", [0, 18.3, mk2 ? -3.9 : -6.7], [2, 1, 1.9], { name: "eye seat", plain: true }); m.c("yoke", "cyan", [0, 19.1, mk2 ? -3.9 : -6.7], [1.4, 1, 1.4], { name: "eye" });
    }
  },
});
