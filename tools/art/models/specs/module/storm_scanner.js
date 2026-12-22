// Sensor. Sees storms coming: a brass dish tipped at the sky, a lightning-shaped needle taller than the dish standing in its mouth.
module.exports = {
  about: "a dish tipped up on a stubby mast, a tall cyan lightning bolt for a needle that breaks its rim above and below",
  tier: 2,
  build(m, P) {
    m.c(null, "iron", [0, 0.25, 0.1], [2.4, 0.5, 2.2], { name: "foot" });
    m.c(null, "brass", [0, 0.62, 0.3], [1.5, 0.3, 1.5], { name: "collar" });
    m.c(null, "andesite", [0, 1.35, 0.6], [0.8, 1.7, 0.8], { name: "mast" });
    m.bone("storm_scanner_dish", "storm_scanner_mount", [0, 2.5, 0.6], [22, 0, 0]);
    const d = "storm_scanner_dish", y = 2.6;
    m.c(d, "copper", [0, y, 0.75], [0.9, 0.9, 0.9], { name: "motor", paint: { sides: P.coil(2), back: P.pit(1, 1, 2, 2) } });
    m.drum(d, "iron", [0, y, 0.25], 1.3, 0.4, "z", { name: "bowl" });
    m.ring(d, [0, y, -0.05], 1.4, 0.55, 0.3, "z", "brass", { name: "rim" });
    m.bone("storm_scanner_needle", d, [0, y, -0.4]);
    const n = "storm_scanner_needle", lit = { all: P.fill("cyan:3") };
    m.c(n, "iron", [0, y, -0.2], [0.38, 0.38, 0.8], { name: "pin" });
    // two leaning strokes side by side, the lower one narrowing to a point: straight on it must read as a bolt, never as a letter
    m.c(n, "cyan", [0.12, y + 0.98, -0.65], [0.7, 2.0, 0.3], { rot: [0, 0, 28], paint: lit, name: "bolt top" });
    m.c(n, "cyan", [0.02, y + 0.02, -0.65], [1.16, 0.5, 0.36], { rot: [0, 0, -16], paint: lit, name: "bolt jog" });
    m.c(n, "cyan", [0, y - 0.72, -0.65], [0.5, 1.2, 0.3], { rot: [0, 0, 28], paint: lit, name: "bolt foot" });
    m.c(n, "cyan", [0.42, y - 1.48, -0.65], [0.28, 1.0, 0.24], { rot: [0, 0, 28], paint: lit, name: "bolt point" });
  },
  anim: { idle: { length: 8, bones: {
    storm_scanner_dish: { rot: { 0: [0, 0, 0], 2: [0, 30, 0], 6: [0, -30, 0], 8: [0, 0, 0] }, ease: "easeInOutSine" },
    storm_scanner_needle: { rot: t => [0, 0, 9 * Math.sin(t * Math.PI)], step: 0.25 } } } },
};
