// Landing Module: a utility mount. No fall damage, and a brake near the ground.
module.exports = {
  about: "one sprung landing leg: a fat andesite sleeve hung from a brass hip, a bright piston in a copper spring, an ankle and four splayed toes; a dark arm carries the hip from behind",
  tier: 2,
  build(m, P) {
    const L = "landing_module_leg", Z = -0.7;
    m.c(null, "iron", [0, 0.25, 1.35], [2.0, 0.5, 1.5], { name: "foot" });
    m.c(null, "iron", [0, 2.2, 0.75], [0.8, 4.0, 0.7], { rot: [-15, 0, 0], name: "arm" });
    m.drum(null, "brass", [0, 4.05, Z + 0.45], 0.56, 1.72, "x", { name: "hip" });
    m.drum(null, "andesite", [0, 3.52, Z], 0.74, 1.1, "y", { name: "sleeve", plain: true });
    m.drum(null, "brass", [0, 2.98, Z], 0.88, 0.28, "y", { name: "sleeve lip" });
    m.bone(L, "landing_module_mount", [0, 3, Z]);
    m.c(L, "metallic", [0, 2.2, Z], [0.5, 2.8, 0.5], { name: "piston" });
    for (let i = 0; i < 3; i++) m.drum(L, "copper", [0, 1.6 + i * 0.47, Z], 0.72, 0.1, "y", { name: "spring" + i });
    m.drum(L, "brass", [0, 1.05, Z], 0.76, 0.5, "y", { name: "ankle" });
    // four toes, splayed: each runs out and down from the ankle to a pad flat on the ground
    for (const [i, a] of [45, 135, 225, 315].entries()) {
      const q = a * Math.PI / 180, at = (r, y) => [Math.sin(q) * r, y, Z + Math.cos(q) * r];
      m.c(L, "andesite", at(1.15, 0.72), [0.7, 0.42, 1.9], { rot: [20, a, 0], name: "toe " + i, plain: true });
      m.c(L, "brass", at(2.05, 0.26), [1.0, 0.4, 0.9], { rot: [0, a, 0], name: "pad " + i });
    }
  },
  anim: { land: { length: 2, loop: false, bones: { landing_module_leg: { move: { 0: [0, 0, 0], 0.4: [0, 0.35, 0], 2: [0, 0, 0] }, ease: "easeInOutSine" } } } },
};
