const F = require("./_cores.js");
module.exports = {
  about: "Core Mk II: a steel gear behind a smaller brass one, turning against each other round an open cyan eye", tier: 2,
  build(m, P) {
    const y = 2.15;
    m.c(null, "iron", [0, 0.25, 0.3], [2.4, 0.5, 1.9], { name: "foot" });
    m.c(null, "iron", [0, y, 0.95], [2.1, 2.1, 0.8], { name: "case", paint: { back: [P.panel(1, 1, 6, 6, "andesite", true), P.grille({ u: 3, v: 3, w: 2, h: 3 })] } });
    m.c(null, "copper", [0, y + 1.2, 0.95], [0.8, 0.5, 0.6], { name: "terminal" });
    m.bone("core_mk2_ring", "core_mk2_mount", [0, y, 0.25]);
    m.drum("core_mk2_ring", "andesite", [0, y, 0.25], 1.6, 0.65, "z", { name: "steel" });
    F.teeth(m, "core_mk2_ring", "andesite", [0, y, 0.25], 4.1, 0.72, 0.38, 0, "steel");
    m.bone("core_mk2_gear", "core_mk2_mount", [0, y, -0.4]);
    m.drum("core_mk2_gear", "brass", [0, y, -0.4], 1.12, 0.55, "z", { name: "brass" });
    F.teeth(m, "core_mk2_gear", "brass", [0, y, -0.34], 2.95, 0.5, 0.32, 22.5, "brass");
    m.c(null, "iron", [0, y, -0.62], [1.4, 1.4, 0.45], { name: "seat", plain: true });
    m.c(null, "cyan", [0, y, -0.85], [1.05, 1.05, 0.4], { name: "eye" });
  },
  anim: { idle: { length: 20, bones: { core_mk2_ring: { rot: { 0: [0, 0, 0], 20: [0, 0, 360] } }, core_mk2_gear: { rot: { 0: [0, 0, 0], 20: [0, 0, -360] } } } } },
};
