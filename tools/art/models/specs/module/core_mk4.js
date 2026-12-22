const F = require("./_cores.js");
module.exports = {
  about: "Core Mk IV: a dense dark core, light between its long teeth like a corona, a blazing round middle on a brass star", tier: 3,
  build(m, P) {
    const y = 2.7;
    m.c(null, "iron", [0, 0.3, 0.3], [3.0, 0.6, 2.3], { name: "foot" });
    m.c(null, "brass", [0, 0.72, 0.3], [2.3, 0.3, 1.6], { name: "collar" });
    m.drum(null, "iron", [0, y, 0.75], 1.8, 0.9, "z", { name: "back" });
    F.teeth(m, null, "iron", [0, y, 0.75], 5.3, 0.8, 0.6, 0, "back");
    F.teeth(m, null, "cyan", [0, y, 0.7], 4.9, 0.3, 0.26, 22.5, "ray");
    m.c(null, "cyan", [0, y, 1.2], [1.0, 1.0, 0.4], { name: "back light", rot: [0, 0, 45] });
    m.bone("core_mk4_ring", "core_mk4_mount", [0, y, 0], [0, 0, 22.5]);
    m.drum("core_mk4_ring", "iron", [0, y, 0], 1.5, 0.8, "z", { name: "ring" });
    F.teeth(m, "core_mk4_ring", "brass", [0, y, 0], 3.7, 0.5, 0.4, 0, "ring");
    m.bone("core_mk4_gear", "core_mk4_mount", [0, y, -0.6]);
    for (const [i, a] of [0, 45].entries()) m.c("core_mk4_gear", "brass", [0, y, -0.5 - i * 0.06], [2.05, 2.05, 0.4], { name: "star" + i, rot: [0, 0, a], plain: true });
    m.drum(null, "hot", [0, y, -0.8], 0.85, 0.35, "z", { name: "eye", paint: { front: P.fill("hot:2"), sides: P.fill("hot:3") } });
    m.c(null, "hot", [0, y, -1.05], [0.9, 0.9, 0.4], { name: "eye heart", paint: { all: P.fill("hot:5") } });
  },
  anim: { idle: { length: 16, bones: { core_mk4_ring: { rot: { 0: [0, 0, 0], 16: [0, 0, 360] } }, core_mk4_gear: { rot: { 0: [0, 0, 0], 16: [0, 0, -360] } } } } },
};
