// RCS Jets: a thruster mount. Small jets that swing the drift onto the nose. Set on its axis, as thruster_mk2 is.
const { spoke } = require("./_tools_drives.js");
module.exports = {
  about: "a square brass valve block with four small jets out of its corners",
  tier: 2,
  build(m, P) {
    m.c(null, "iron", [0, 0, 0.35], [2.4, 0.5, 1.9], { name: "mount plate" });
    m.c(null, "iron", [0, 0, 0], [1.3, 1.3, 1], { name: "stem" });
    m.c(null, "brass", [0, 0, -1], [2.2, 2.2, 1.6], { name: "valve block", paint: { front: [P.panel(2, 2, 5, 5, "iron", true)] } });
    m.drum(null, "andesite", [0, 0, -1.85], 0.62, 0.3, "z", { name: "valve cap" });
    m.c(null, "cyan", [0, 0, -2], [0.4, 0.4, 0.3], { name: "lamp" });
    for (let i = 0; i < 4; i++) {
      const a = 45 + i * 90, O = [0, 0, -1];
      spoke(m, null, "iron", O, a, 1.6, [0.7, 0.7, 0.7], { name: "neck" + i });
      spoke(m, null, "copper", O, a, 2.15, [1.15, 0.6, 1.15], { name: "jet" + i });
      spoke(m, null, "cyan", O, a, 2.42, [0.7, 0.16, 0.7], { name: "mouth" + i });
    }
  },
};
