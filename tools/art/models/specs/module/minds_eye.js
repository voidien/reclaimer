// Sensor, an old part. Sees ore and wrecks at once: one great dark lens in a thick brass ring, a faint point deep in it.
module.exports = {
  about: "a great round dark lens in a thick brass ring, held in a heavy violet-grey yoke, one faint blue point in its middle",
  tier: 3,
  build(m, P) {
    m.c(null, "iron", [0, 0.25, 0.1], [2.8, 0.5, 2.4], { name: "foot" });
    m.c(null, "carbon", [0, 0.65, 0.1], [4.6, 0.45, 1.0], { name: "yoke" });
    m.c(null, "carbon", [2.2, 1.75, 0.1], [0.4, 2.2, 0.8], { name: "yoke arm", mirror: true });
    m.bone("minds_eye_ball", "minds_eye_mount", [0, 2.7, 0.1]);
    const b = "minds_eye_ball", y = 2.7;
    m.c(b, "brass", [0, y, 0.1], [4.9, 0.5, 0.5], { name: "trunnion" });
    m.drum(b, "iron", [0, y, 0.3], 1.5, 1.2, "z", { name: "housing" });
    m.c(b, "carbon", [0, y, 1.05], [1.6, 1.6, 0.7], { name: "back cap", paint: { back: [P.pit(1, 1, 4, 4), P.bolt(2, 2)] } });
    m.ring(b, [0, y, -0.4], 1.62, 1.0, 0.55, "z", "brass", { name: "ring" });
    m.drum(b, "glass", [0, y, -0.35], 1.35, 0.3, "z", { name: "lens", paint: { all: P.fill("glass:0") } });
    m.drum(b, "glass", [0, y, -0.5], 0.8, 0.3, "z", { name: "lens inner", paint: { all: P.fill("glass:2") } });
    m.c(b, "cyan", [0, y, -0.72], [0.5, 0.5, 0.24], { name: "point", paint: { front: P.fill("cyan:3") } });
    m.c(b, "glass", [0.62, y + 0.62, -0.55], [0.3, 0.3, 0.3], { name: "glint", paint: { all: P.fill("glass:4") } });
  },
  anim: { idle: { length: 8, bones: { minds_eye_ball: { rot: { 0: [0, 0, 0], 2: [8, 0, 0], 3: [8, 0, 0], 5: [-10, 0, 0], 6: [-10, 0, 0], 8: [0, 0, 0] }, ease: "easeInOutSine" } } } },
};
