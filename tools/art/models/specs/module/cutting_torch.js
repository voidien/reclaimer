// Cutting Torch: a tool mount; an old part found in wrecks. Fast on rock, wears fast.
module.exports = {
  about: "an old gas torch: two bottles at the back, a long twin-pipe lance, a hooked head with a blue flame",
  tier: 1,
  build(m, P) {
    const L = "cutting_torch_lance", Y = 3.05;
    m.c(null, "iron", [0, 0.25, 0.6], [3, 0.5, 2.6], { name: "foot" });
    for (const [s, mat] of [[-1, "copper"], [1, "andesite"]]) {
      m.drum(null, mat, [s * 0.72, 1.75, 1.15], 0.62, 2.6, "y", { name: "bottle" + s });
      m.c(null, "brass", [s * 0.72, 3.25, 1.15], [0.66, 0.5, 0.66], { name: "valve" + s });
    }
    m.c(null, "iron", [0, 1.9, 1.15], [2.9, 0.4, 1.45], { name: "strap" });
    m.c(null, "iron", [0, 1.6, -0.15], [0.7, 2.4, 0.7], { name: "stand" });
    m.bone(L, "cutting_torch_mount", [0, Y - 0.2, -0.15]);
    m.c(L, "brass", [0, Y, -0.1], [1, 0.9, 1.5], { name: "handle" });
    for (const s of [-1, 1]) m.c(L, s < 0 ? "copper" : "iron", [s * 0.24, Y + 0.05 * s, -1.9], [0.34, 0.34, 2.6], { name: "gas pipe" + s });
    m.c(L, "iron", [0, Y, -1.9], [1, 0.6, 0.3], { name: "clip" });
    m.c(L, "copper", [0.62, Y + 0.3, 0.1], [0.4, 0.5, 0.5], { name: "tap" });
    m.c(L, "brass", [0, Y, -3.2], [0.95, 0.95, 0.8], { name: "head" });
    m.c(L, "copper", [0, Y - 0.62, -3.6], [0.62, 1.1, 0.62], { rot: [35, 0, 0], name: "nozzle" });
    m.c(L, "cyan", [0, Y - 1.3, -4.08], [0.4, 0.7, 0.4], { rot: [35, 0, 0], name: "flame" });
  },
  anim: { idle: { length: 5, bones: { cutting_torch_lance: { rot: t => [4 * Math.sin(t * Math.PI * 2 / 5), 0, 0], step: 0.5 } } } },
};
