// The Quantum Receiver for a shaft that stands upright (along Y). The same drum, windings and dish as the lying one (_quantum_receiver.js), the dish aimed
// straight up. The turning cross of MachineRotorRenderer reaches 6.2 out and to y = 17: the posts stand outside it and the dish starts over it.
const END = require("./_shaft_end.js");
module.exports = {
  about: "the grand dish aimed straight up: a generator drum with copper windings round the upright shaft, four brass posts, a wide shallow dish with a brass rim, and a feed mast in its middle with one cyan focus, stayed by four struts. Part dish turns about y through 0,18,0; part focus moves with it (its light may follow the power)",
  particle: "andesite", json: { display: { gui: { rotation: [30, 225, 0], translation: [0, -2.6, 0], scale: [0.36, 0.36, 0.36] } } },
  build(m, P) {
    const wound = c => { for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) c.set(u, v, v === 5 || v === 7 ? "iron:2" : v === 6 ? "iron:4" : "copper:" + [3, 1, 4][v % 3]); };
    m.drum(null, "copper", [0, 8, 0], 6.9, 13, "y", { name: "winding", paint: { sides: wound } });
    for (const t of [-1, 1]) m.drum(null, "andesite", [0, 8 + t * 6.8, 0], 7.5, 1.9, "y", { name: "end" + t, paint: { ends: END(6.4) } });
    for (const s of [-1, 1]) { m.c(null, "brass", [s * 7.6, 13, 0], [1.3, 10.4, 3], { name: "post x" }); m.c(null, "brass", [0, 13, s * 7.6], [3, 10.4, 1.3], { name: "post z" }); }
    // the dish: a dark floor, two narrow steps, each higher and paler, and a thin brass lip
    m.part("dish"); m.part("focus");
    const under = P.fill("iron:3"), flat = i => ({ bottom: under, sides: P.fill("andesite:" + (i - 1)), top: P.fill("andesite:" + i) });
    m.drum("dish", "iron", [0, 18, 0], 8.2, 1.4, "y", { name: "floor", paint: { bottom: under, sides: P.fill("iron:2"), top: c => { const x = (c.w - 1) / 2, y = (c.h - 1) / 2; for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) { const d = Math.hypot(u - x, v - y); c.set(u, v, d < 3.4 ? "copper:2" : "andesite:1"); } } } });
    m.ring("dish", [0, 19.1, 0], 9.2, 1.6, 3.8, "y", "andesite", { name: "step 1", plain: true, paint: flat(2) });
    m.ring("dish", [0, 20.4, 0], 12.7, 1.6, 3.8, "y", "andesite", { name: "step 2", plain: true, paint: flat(3) });
    m.ring("dish", [0, 21.4, 0], 14.9, 2.4, 1, "y", "brass", { name: "lip", plain: true, paint: { sides: P.fill("brass:3"), top: P.fill("brass:4"), bottom: P.fill("brass:2") } });
    // the feed mast, its focus and the struts
    m.c("dish", "copper", [0, 19.2, 0], [4.4, 1.6, 4.4], { name: "mast foot", plain: true });
    m.c("dish", "brass", [0, 23.6, 0], [1.9, 8, 1.9], { name: "mast", plain: true });
    m.c("focus", "cyan", [0, 28.9, 0], [3.4, 3.2, 3.4], { name: "focus" });
    m.c("dish", "iron", [0, 31, 0], [2.4, 1.2, 2.4], { name: "focus cap", plain: true });
    m.c("dish", "iron", [0, 27.1, 0], [4.2, 0.9, 4.2], { name: "focus seat", plain: true });
    for (const s of [-1, 1]) {
      m.c("dish", "brass", [s * 6.4, 23.4, 0], [0.9, 11.6, 0.9], { rot: [0, 0, s * 45], name: "strut x", plain: true });
      m.c("dish", "brass", [0, 23.4, s * 6.4], [0.9, 11.6, 0.9], { rot: [s * -45, 0, 0], name: "strut z", plain: true });
    }
  },
};
