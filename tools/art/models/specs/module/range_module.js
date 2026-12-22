// Sensor. Makes the body a moving relay: a mast with two hoops that ride up it like waves.
module.exports = {
  about: "a tall thin brass mast with two flat hoops round it and a cyan tip",
  tier: 2,
  build(m, P) {
    m.c(null, "iron", [0, 0.25, 0], [2.2, 0.5, 2.2], { name: "foot" });
    m.c(null, "andesite", [0, 0.8, 0], [1.3, 0.7, 1.3], { name: "socket" });
    m.c(null, "brass", [0, 2.6, 0], [0.5, 3.2, 0.5], { name: "mast" });
    m.bone("range_module_ring_low", "range_module_mount", [0, 1.95, 0]);
    m.ring("range_module_ring_low", [0, 1.95, 0], 1.6, 0.3, 0.26, "y", "copper", { name: "hoop low" });
    m.c("range_module_ring_low", "iron", [0, 1.95, 0], [3.1, 0.2, 0.24], { name: "spoke low" });
    m.c("range_module_ring_low", "iron", [0, 1.95, 0], [0.8, 0.42, 0.8], { name: "slider low" });
    m.bone("range_module_ring_high", "range_module_mount", [0, 3.2, 0]);
    m.ring("range_module_ring_high", [0, 3.2, 0], 1.0, 0.3, 0.26, "y", "brass", { name: "hoop high" });
    m.c("range_module_ring_high", "iron", [0, 3.2, 0], [0.24, 0.2, 1.9], { name: "spoke high" });
    m.c("range_module_ring_high", "iron", [0, 3.2, 0], [0.76, 0.42, 0.76], { name: "slider high" });
    m.c(null, "iron", [0, 4.1, 0], [0.8, 0.25, 0.8], { name: "tip seat" });
    m.c(null, "cyan", [0, 4.55, 0], [0.6, 0.7, 0.6], { name: "tip", paint: { top: P.fill("cyan:5") } });
  },
  anim: { idle: { length: 3, bones: {
    range_module_ring_low: { move: { 0: [0, 0, 0], 1.5: [0, 0.35, 0], 3: [0, 0, 0] }, ease: "easeInOutSine" },
    range_module_ring_high: { move: { 0: [0, 0, 0], 0.5: [0, -0.1, 0], 2: [0, 0.3, 0], 3: [0, 0, 0] }, ease: "easeInOutSine" } } } },
};
