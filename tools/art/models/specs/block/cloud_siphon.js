// The drum hides the turning cross of MachineRotorRenderer (6.2 round the middle); it shows at both ends only, over the bearings.
module.exports = {
  about: "a dust vacuum: two wide copper horns on +X and -X, each a deep funnel from a bright lip down to a dark throat with a fan in it, on a ribbed andesite filter drum; a brass cyclone cap on top, a dust drawer below. Shaft along Z through a copper bearing at both ends",
  particle: "copper", json: { display: { gui: { rotation: [30, 225, 0], translation: [0, 0, 0], scale: [0.52, 0.52, 0.52] } } },
  build(m, P) {
    const { hash } = require("../../kit/kit.js"), T = 0.9, A = 4.8, B = 7.4, X = 6.3, D = B - A;     // half of the throat, half of the lip, where the horn starts, how deep
    // inside a horn: from copper at the lip to black at the throat, dust streaks drawn inward. from: the side of the face that is the lip
    const inside = from => c => { for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) { const n = from === "right" || from === "left" ? c.w : c.h, d = { right: c.w - 1 - u, left: u, top: v, bottom: c.h - 1 - v }[from], k = from === "right" || from === "left" ? v : u, i = Math.floor(d * 4 / n);
      c.set(u, v, hash(k, 3, 9) > 0.7 && d > 0 && d < n - 1 ? "dust:" + (3 - Math.min(3, i)) : ["copper:3", "copper:2", "copper:1", "iron:1"][Math.min(3, i)]); } };
    // the drum's end: dark iron, a copper bolt at both ends of each bar, so eight go round the bearing
    const end = c => { const lies = c.w > c.h, k = ((lies ? c.h : c.w) >> 1) - 1, n = lies ? c.w : c.h; c.rect(0, 0, c.w, c.h, "iron:4"); for (const e of [1, n - 2]) for (const i of [0, 1]) lies ? c.set(e, k + i, "copper:" + (4 - 2 * i)) : c.set(k + i, e, "copper:" + (4 - 2 * i)); };
    m.drum(null, "andesite", [0, 8, 0], 6.7, 13, "z", { name: "filter drum", paint: { left: P.coil(3, "v"), right: P.coil(3, "v"), top: P.coil(3), bottom: P.coil(3), front: end, back: end } });
    for (const s of [-1, 1]) {
      const f = s < 0 ? "front" : "back";
      m.drum(null, "copper", [0, 8, 6.7 * s], 3.8, 1.2, "z", { name: "bearing", paint: { [f]: P.fill("copper:3") } });
      m.c(null, "pit", [0, 8, 7.1 * s], [4.4, 4.4, 0.8], { name: "shaft hole", plain: true, paint: { [f]: P.fill("iron:0") } });
      m.c(null, "andesite", [0, 8, 7.4 * s], [2.6, 2.6, 0.7], { name: "shaft", plain: true }); // inside the turning cross; seen on the item
    }
    const L = D * Math.SQRT2 + 0.4, mid = (A + B) / 2 + T * 0.35, out = X + D / 2 - T * 0.35;
    const skin = P.fill("copper:2");
    for (const s of [-1, 1]) {
      const lip = s > 0 ? "left" : "right", f = s > 0 ? "right" : "left";
      // the throat: a dark round with fan blades
      m.c(null, "pit", [s * 6.6, 8, 0], [0.6, 2 * A + 1.4, 2 * A + 1.4], { name: "throat", plain: true, paint: { [f]: c => { const k = (c.w - 1) / 2; for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) { const x = u - k, y = v - k, d = Math.hypot(x, y), a = Math.atan2(y, x) + d * 0.25; c.set(u, v, d < 1 ? "brass:4" : d < 4 && Math.floor((a + 7) / (Math.PI / 4)) % 2 ? "iron:4" : "iron:0"); } } } });
      // the horn: four plates leaned at 45 degrees
      m.c(null, "copper", [s * out, 8 + mid, 0], [L, T, 2 * B - 0.8], { rot: [0, 0, s * 45], name: "horn top", plain: true, paint: { all: skin, bottom: inside(lip) } });
      m.c(null, "copper", [s * out, 8 - mid, 0], [L, T, 2 * B - 0.8], { rot: [0, 0, s * -45], name: "horn low", plain: true, paint: { all: skin, top: inside(lip) } });
      for (const k of [-1, 1]) m.c(null, "copper", [s * out, 8, k * mid], [L, 2 * B - 1.4, T], { rot: [0, s * k * -45, 0], name: "horn side", plain: true, paint: { all: skin, [k > 0 ? "front" : "back"]: inside(k > 0 ? lip : lip === "right" ? "left" : "right") } });
      // the lip
      const x = X + D + 0.3;
      for (const k of [-1, 1]) { m.c(null, "copper", [s * x, 8 + k * (B + 0.1), 0], [1.2, 1, 2 * B + 1.2], { name: "lip", plain: true, paint: { all: P.fill("copper:4"), bottom: P.fill("copper:2") } });
        m.c(null, "copper", [s * x, 8, k * (B + 0.04)], [1, 2 * B - 0.75, 1], { name: "lip side", plain: true, paint: { all: P.fill("copper:4") } }); }
    }
    // the drawer that holds what it caught, and the cyclone cap
    m.box(null, "iron", [-4.4, 0, -6], [8.8, 3, 12], { name: "drawer", plain: true, paint: { front: P.window(2, 0, 5, 2, "dust"), back: P.window(2, 0, 5, 2, "dust") } });
    m.drum(null, "brass", [0, 15, 0], 3, 1.2, "y", { name: "cyclone", paint: { sides: P.fill("brass:2") } });
    m.c(null, "brass", [0, 15.6, 0], [2.6, 0.7, 2.6], { name: "cyclone tip", plain: true, paint: { top: P.fill("iron:1") } });
  },
};
