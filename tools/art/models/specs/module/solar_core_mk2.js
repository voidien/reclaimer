const S = require("./_solar.js");
module.exports = {
  about: "Solar Core Mk II: two brass-framed sails spread like wings from a hot heart", tier: 2,
  build(m, P) {
    S.cells(m); const y = 2.2;
    m.c(null, "iron", [0, 0.25, 0.2], [2.3, 0.5, 1.9], { name: "foot" });
    m.c(null, "andesite", [0, 1.0, 0.5], [0.9, 1.3, 0.9], { name: "neck" });
    S.heart(m, P, [0, y, 0], 0.85, "brass");
    for (const s of [-1, 1]) {
      const b = "solar_core_mk2_" + (s > 0 ? "right" : "left"); m.bone(b, "solar_core_mk2_mount", [s * 0.8, y, 0.4], [0, s * 18, 0]);
      m.c(b, "copper", [s * 1.0, y, 0.45], [0.7, 0.5, 0.5], { name: "hinge" + s });
      S.sail(m, b, "brass", [s * 2.05, y + 0.1, 0.3], 1.7, 3.5, "sail" + s, { rot: [0, 0, s * -8] });
    }
  },
  anim: { idle: { length: 10, bones: { solar_core_mk2_right: { rot: { 0: [0, 0, 0], 5: [0, 10, 0], 10: [0, 0, 0] }, ease: "easeInOutSine" }, solar_core_mk2_left: { rot: { 0: [0, 0, 0], 5: [0, -10, 0], 10: [0, 0, 0] }, ease: "easeInOutSine" } } } },
};
