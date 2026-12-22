const F = require("./_cores.js");
module.exports = {
  about: "Core Mk III: three toothed rings, dark, steel and brass, stepped down to a bright eye", tier: 3,
  build(m, P) {
    const y = 2.25;
    m.c(null, "iron", [0, 0.25, 0.3], [2.4, 0.5, 1.9], { name: "foot" });
    m.drum(null, "iron", [0, y, 0.75], 1.7, 0.7, "z", { name: "back" });
    F.teeth(m, null, "iron", [0, y, 0.72], 4.4, 0.85, 0.4, 0, "back");
    m.c(null, "andesite", [0, y, 1.2], [1.75, 1.75, 0.3], { name: "back plate" });
    m.c(null, "brass", [0, y, 1.35], [0.75, 0.75, 0.35], { name: "axle nut", rot: [0, 0, 45] });
    m.bone("core_mk3_ring", "core_mk3_mount", [0, y, 0.1], [0, 0, 22.5]);
    m.drum("core_mk3_ring", "andesite", [0, y, 0.1], 1.45, 0.7, "z", { name: "steel" });
    F.teeth(m, "core_mk3_ring", "andesite", [0, y, 0.1], 3.7, 0.62, 0.36, 0, "steel");
    m.bone("core_mk3_gear", "core_mk3_mount", [0, y, -0.55]);
    m.drum("core_mk3_gear", "brass", [0, y, -0.55], 1.0, 0.6, "z", { name: "gear" });
    F.teeth(m, "core_mk3_gear", "brass", [0, y, -0.5], 2.7, 0.42, 0.3, 0, "gear");
    m.c(null, "iron", [0, y, -0.75], [1.35, 1.35, 0.5], { name: "seat", plain: true });
    m.c(null, "hot", [0, y, -1.0], [1.0, 1.0, 0.4], { name: "eye" });
  },
  anim: { idle: { length: 16, bones: { core_mk3_ring: { rot: { 0: [0, 0, 0], 16: [0, 0, 360] } }, core_mk3_gear: { rot: { 0: [0, 0, 0], 16: [0, 0, -720] } } } } },
};
