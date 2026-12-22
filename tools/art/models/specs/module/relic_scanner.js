// Sensor. Pings far past any beacon: a tall mast with cross rods, leaning, so its whole length shows from the front; one amber lamp at its end.
module.exports = {
  about: "a tall antenna mast leaning to one side, four thin brass cross rods evenly spaced, a wide round dish behind its root, an amber lamp at the tip",
  tier: 2,
  build(m, P) {
    const b = "relic_scanner_boom", y = 1.5, z = 0.1;
    m.c(null, "iron", [0, 0.25, 0], [2.8, 0.5, 2.6], { name: "foot" });
    m.c(null, "brass", [0, 0.62, z], [2.1, 0.3, 1.6], { name: "turntable" });
    m.c(null, "andesite", [0.8, 1.2, z], [0.4, 1.3, 1.0], { name: "yoke", mirror: true });
    // built lying to the front, stood up by the bone: a little past upright, so the rods spread out as seen from the front, and 14 to the side
    m.bone(b, "relic_scanner_mount", [0, y, z], [100, 0, 14]);
    m.c(b, "copper", [0, y, z], [0.9, 0.9, 0.9], { name: "gearbox", paint: { sides: P.coil(2) } });
    m.drum(b, "andesite", [0, y, z - 0.62], 1.75, 0.3, "z", { name: "dish" });
    m.drum(b, "brass", [0, y, z - 0.82], 1.3, 0.24, "z", { name: "dish rim" });
    m.c(b, "andesite", [0, y, z - 2.05], [0.36, 0.36, 2.9], { name: "mast" });
    [[1.4, 2.9], [2.0, 2.7], [2.6, 2.5], [3.2, 2.3]].forEach(([d, w], i) => m.c(b, "brass", [0, y, z - d], [w, 0.24, 0.24], { name: "rod " + (i + 1) }));
    m.c(b, "amber", [0, y, z - 3.65], [0.5, 0.5, 0.5], { name: "lamp", paint: { all: P.fill("amber:2"), bottom: [P.fill("amber:3"), c => c.set(1, 1, "amber:5")], front: P.fill("amber:4") } });
  },
  anim: { idle: { length: 8, bones: { relic_scanner_boom: { rot: { 0: [0, 0, 0], 2: [0, 0, -10], 4: [0, 0, -30], 6: [0, 0, -12], 8: [0, 0, 0] }, ease: "easeInOutSine" } } } },
};
