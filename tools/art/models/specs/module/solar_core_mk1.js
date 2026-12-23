const S = require("./_solar.js");
module.exports = {
  about: "Solar Core Mk I: one small patched sail on a bent pipe over a little hot heart", tier: 1,
  build(m, P) {
    S.cells(m);
    m.c(null, "iron", [0, 0.25, 0.2], [2.3, 0.5, 1.9], { name: "foot" });
    m.c(null, "andesite", [0, 0.95, 0.35], [1.9, 1.1, 1.3], { name: "case", paint: { back: P.grille({ u: 2, v: 1, w: 4, h: 2 }) } });
    m.c(null, "hot", [0, 1.0, -0.35], [0.9, 0.6, 0.3], { name: "heart" });
    m.c(null, "iron", [0, 1.45, -0.32], [1.3, 0.3, 0.3], { name: "lid" });
    m.pipe(null, "copper", [[0.6, 1.4, 0.7], [0.6, 2.9, 0.7], [-0.1, 2.9, 0.7]], 0.4, { collar: "brass", name: "mast" });
    S.sail(m, null, "rusty", [0, 2.9, 0.25], 3.6, 2.3, "sail", { rot: [-14, 0, 5] });
    m.c(null, "tan", [1.0, 2.35, 0.0], [0.9, 0.7, 0.2], { name: "patch", rot: [-14, 0, 14] });
  },
};
