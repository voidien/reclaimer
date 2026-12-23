const T = require("./_tools_drives.js");
// Tool. The first drill: a stepped steel bit with a twisted cutting edge out of a brass chuck.
module.exports = {
  about: "a stepped steel bit with a twisting edge, a toothed brass chuck, a worn andesite motor with a side gauge", tier: 1,
  build(m, P) {
    const y = 1.95;
    m.c(null, "iron", [0, 0.25, 0.7], [2.6, 0.5, 2.6], { name: "foot" });
    m.c(null, "andesite", [0, y - 0.1, 0.85], [2.4, 2.8, 1.9], { name: "motor", paint: { back: [P.panel(2, 2, 6, 6, "iron", true), P.grille({ u: 3, v: 3, w: 4, h: 4 })], top: P.seam("h", 0.5), left: [P.dial(2, 2, 2.5, { turn: 40, rim: "brass", face: "iron", needle: "amber" })] } });
    m.c(null, "copper", [0, y + 1.4, 0.9], [1.1, 0.5, 1.4], { name: "coil", paint: { top: P.coil(2), sides: P.coil(2) } });
    m.drum(null, "brass", [0, y, -0.4], 1.15, 0.6, "z", { name: "chuck" });
    for (let i = 0; i < 8; i++) T.spoke(m, null, "brass", [0, y, -0.42], i * 45, 1.2, [0.4, 0.45, 0.4 + (i % 2) * 0.05], { name: "jaw" + i, plain: true });
    // the bit: bright steel worn clean by rock, a square stepped down and turned a little at each step, so its corners run round it as a thread
    m.mat("steel", { ramp: ["#3A4048", "#59616B", "#7C8690", "#A0AAB3", "#C5CDD3", "#E9EEF0"], b: 3 });
    [[1.7, -0.95], [1.4, -1.5], [1.1, -2.05], [0.82, -2.6], [0.54, -3.15], [0.28, -3.65]].forEach(([w, z], i) =>
      m.c(null, "steel", [0, y, z], [w, w, 0.62], { name: "bit" + i, rot: [0, 0, i * 24], plain: true, paint: { sides: c => { for (let u = 0; u < c.w; u++) c.set(u, c.h - 1, "steel:1"); }, front: c => { c.rect(0, 0, c.w, c.h, "steel:4"); } } }));
    m.c(null, "cyan", [0.75, y + 1.32, 0.05], [0.4, 0.3, 0.4], { name: "lamp" });
  },
};
