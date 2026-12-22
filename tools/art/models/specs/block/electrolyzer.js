module.exports = {
  about: "two gas bells side by side on a copper water trough: brass cap for oxygen, iron cap for hydrogen, a brass busbar across. Shaft along Z through a brass bearing in a bolted cap at both ends; the bells and the divider hide the turning cross, which sweeps 6.2 round the middle",
  particle: "copper",
  build(m, P) {
    // trough and its frame
    m.box(null, "copper", [-7.9, 1, -6.4], [15.8, 3.8, 12.8], { name: "trough", plain: true, paint: { left: P.window(1, 1, 11, 2, "ice"), right: P.window(1, 1, 11, 2, "ice") } });
    m.box(null, "andesite", [-8, 0, -8], [16, 1.4, 16], { name: "foot", plain: true });
    // ends: a brass rim, a bolted andesite cap on it, a brass bearing round the shaft hole. Each bar of the cap has a bolt at both its ends, so eight go round
    const cap = c => { const lies = c.w > c.h, k = ((lies ? c.h : c.w) >> 1) - 1, n = lies ? c.w : c.h; c.rect(0, 0, c.w, c.h, "andesite:3"); for (const e of [1, n - 3]) for (const [i, j, t] of [[0, 0, 5], [1, 0, 4], [0, 1, 4], [1, 1, 1]]) lies ? c.set(e + i, k + j, "brass:" + t) : c.set(k + i, e + j, "brass:" + t); };
    for (const s of [-1, 1]) {
      const f = s < 0 ? "front" : "back";
      m.drum(null, "brass", [0, 8, 6.3 * s], 7.2, 1.6, "z", { name: "rim", paint: { [f]: P.fill("brass:3") } });
      m.drum(null, "andesite", [0, 8, 6.6 * s], 6.2, 1.4, "z", { name: "end cap", paint: { [f]: cap } });
      m.c(null, "andesite", [0, 3, 6.3 * s], [13, 4, 1.4], { name: "end foot", plain: true });
      m.drum(null, "brass", [0, 8, 7 * s], 3.4, 1.2, "z", { name: "bearing", paint: { [f]: P.fill("brass:4") } });
      m.drum(null, "pit", [0, 8, 7.42 * s], 2.2, 0.7, "z", { name: "shaft hole", paint: { [f]: P.fill("iron:0") } });
      m.c(null, "andesite", [0, 8, 7.65 * s], [2.6, 2.6, 0.7], { name: "shaft", plain: true }); // inside the turning cross; seen on the item
    }
    // the bells: gas over an electrode rod, bubbles rising
    const glass = c => {
      for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) c.set(u, v, v > 5 ? "ice:1" : "glass:3");
      for (let v = 0; v < c.h; v++) c.set(2, v, v < 9 ? "metallic:4" : "metallic:2");
      for (let v = 1; v < c.h - 1; v++) c.set(0, v, v > 5 ? "ice:3" : "ice:1");
      for (const [u, v] of [[3, 6], [1, 7], [4, 8], [3, 3], [4, 4]]) c.set(u, v, v > 5 ? "ice:4" : "ice:2");
    };
    for (const [z, cap] of [[-3.5, "brass"], [3.5, "iron"]]) {
      m.c(null, "glass", [0, 9.7, z], [15, 9.6, 5], { name: "bell", plain: true, paint: { left: glass, right: glass } });
      m.c(null, cap, [0, 14.8, z], [15.4, 1, 5.4], { name: "cap", plain: true });
      m.c(null, cap, [0, 15.5, z], [9, 0.9, 4], { name: "crown", plain: true });
    }
    m.c(null, "iron", [0, 9.6, 0], [14.2, 9.8, 2.1], { name: "divider", plain: true });
    m.c(null, "brass", [0, 15.45, 0], [2.4, 1.1, 9], { name: "busbar", plain: true });
  },
};
