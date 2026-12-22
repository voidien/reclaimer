// The Solar Tracker for a shaft that stands upright (along Y): the lying one's (_solar_tracker.js) one leaning plane of two dark petals, held over the drum
// by a fork. The turning cross of MachineRotorRenderer reaches 6.2 out and to y = 17: the fork stands outside it, the petals' low edge stays over it.
const END = require("./_shaft_end.js"), Y = 21.4;
module.exports = {
  about: "the sun-catcher: two wide dark petals in brass frames, leaning on a fork over a drum round the upright shaft, the cyan eye in the middle between them. Part yoke (petals, axle, eye): a renderer may lean it a few degrees about z through 0,21.4,0",
  particle: "andesite", json: { display: { gui: { rotation: [30, 225, 0], translation: [0, -2, 0], scale: [0.44, 0.44, 0.44] } } },
  build(m, P) {
    const cells = c => { for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) c.set(u, v, u % 4 === 3 || v % 3 === 2 ? "glass:0" : u % 4 === 0 && v % 3 === 0 ? "glass:4" : "glass:3"); };
    // the drum: slotted andesite between brass bearings, an iron waist
    const slots = c => { if (c.h < 8) return; for (const v0 of [1, 9]) for (const u of [1, 3]) for (let v = 0; v < 3; v++) c.set(u + (c.w > 8 ? 4 : 0), v0 + v, "pit:1"); };
    m.drum(null, "andesite", [0, 8, 0], 6.7, 13, "y", { name: "drum", paint: { sides: slots, ends: END() } });
    for (const y of [0.9, 15.1]) m.drum(null, "brass", [0, y, 0], 7.3, 1.5, "y", { name: "bearing" + y, paint: { ends: END(6.4) } });
    m.drum(null, "iron", [0, 8, 0], 7.2, 3, "y", { name: "waist" });
    m.part("yoke");
    for (const s of [-1, 1]) {
      m.c(null, "brass", [0, 13.6, s * 7.7], [4, 13.6, 1.4], { name: "fork", plain: true, paint: { [s < 0 ? "front" : "back"]: [P.bolt(1, 2, "iron"), P.bolt(1, -4, "iron")] } });
      const o = { about: [0, Y, 0], rot: [0, 0, 22.5] };
      m.c("yoke", "brass", [0, Y + 0.6, s * 6.2], [20, 1, 8.4], { ...o, name: "petal", paint: { bottom: [P.fill("iron:3"), P.grille({ u: 1, v: 1, dir: "v", step: 3, mat: "iron:2" })] } });
      m.c("yoke", "glass", [0, Y + 1, s * 6.2], [18.4, 0.5, 6.8], { ...o, name: "cells", paint: { top: cells } });
      m.c("yoke", "iron", [0, Y - 0.1, s * 6.2], [16, 0.8, 1.6], { ...o, name: "petal rib", plain: true });
    }
    m.c("yoke", "iron", [0, Y - 0.6, 0], [2.4, 1.6, 17], { name: "axle", plain: true });
    const o = { about: [0, Y, 0], rot: [0, 0, 22.5] };
    m.c("yoke", "brass", [0, Y + 0.5, 0], [6, 1.5, 4.2], { ...o, name: "eye seat", plain: true });
    m.c("yoke", "cyan", [0, Y + 1.7, 0], [2.4, 1.3, 2.4], { ...o, name: "eye" });
  },
};
