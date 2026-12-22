// Mag Boots: a utility mount. They hold a body to iron and hull with its thrusters off.
module.exports = {
  about: "a pair of heavy boots on a bracket: brass ankle bands, wound magnets under the soles, violet pole pads",
  tier: 2,
  build(m, P) {
    m.mat("pole", { ramp: "carbon", b: 4 });
    for (const s of [-1, 1]) {
      const X = s * 1.12, n = k => k + s;
      m.c(null, "pole", [X, 0.2, -0.25], [1.7, 0.4, 3.5], { name: n("pole pad") });
      m.c(null, "copper", [X, 0.6, -0.25], [1.5, 0.45, 3.2], { name: n("winding"), paint: { sides: P.coil(2, "v") } });
      m.c(null, "iron", [X, 0.95, -0.25], [1.85, 0.35, 3.6], { name: n("sole") });
      m.c(null, "andesite", [X, 1.55, -1], [1.6, 0.95, 1.9], { name: n("toe") });
      m.c(null, "andesite", [X, 2.2, 0.55], [1.55, 2.3, 1.6], { name: n("shaft") });
      m.c(null, "brass", [X, 2.35, 0.55], [1.75, 0.45, 1.8], { name: n("ankle band") });
      m.c(null, "iron", [X, 3.5, 0.55], [1.8, 0.5, 1.85], { name: n("cuff"), paint: { top: P.pit(1, 1, 5, 5) } });
      m.c(null, "iron", [X, 1.45, -1.9], [1.3, 0.62, 0.42], { name: n("toe cap") });
    }
    m.c(null, "iron", [0, 2.9, 1.3], [2.4, 0.6, 0.5], { name: "bracket" });
  },
};
