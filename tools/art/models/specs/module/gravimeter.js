// Sensor. Feels mass: a heavy plumb bob hung off a mast's long arm, over a plate that reads which way it leans.
// One mast to the side, not two posts: with two it had the outline of the Dust Compressors.
module.exports = {
  about: "a squat mast with a brass arm on top, a heavy pointed plumb bob hanging from the arm's end over a cyan plate, a counterweight behind the mast",
  tier: 2,
  build(m, P) {
    const x = 0.95;
    m.c(null, "iron", [0, 0.3, 0], [3.8, 0.6, 2.4], { name: "foot" });
    m.c(null, "cyan", [x, 0.62, 0], [1.1, 0.2, 1.1], { name: "plate", paint: { top: P.lens(2, 2, 1.6) } });
    m.c(null, "brass", [-1.15, 0.78, 0], [1.3, 0.45, 1.5], { name: "shoe" });
    m.c(null, "andesite", [-1.15, 2.3, 0], [0.85, 3.4, 1.0], { name: "mast" });
    m.c(null, "brass", [0.1, 4.2, 0], [3.7, 0.5, 0.8], { name: "arm" });
    m.c(null, "iron", [-0.42, 3.55, 0], [0.4, 1.7, 0.5], { rot: [0, 0, -45], name: "brace", plain: true });
    m.c(null, "iron", [-1.75, 4.2, 0], [0.8, 1.0, 1.3], { name: "counterweight" });
    m.c(null, "iron", [x, 4.45, 0], [0.8, 0.35, 0.65], { name: "hanger cap" });
    m.bone("gravimeter_bob", "gravimeter_mount", [x, 3.95, 0]);
    const b = "gravimeter_bob";
    m.c(b, "copper", [x, 3.3, 0], [0.26, 1.5, 0.26], { name: "rod" });
    m.drum(b, "brass", [x, 2.65, 0], 0.55, 0.3, "y", { name: "shoulder" });
    m.drum(b, "iron", [x, 2.15, 0], 0.88, 0.8, "y", { name: "weight" });
    m.drum(b, "iron", [x, 1.6, 0], 0.55, 0.4, "y", { name: "taper" });
    m.c(b, "brass", [x, 1.25, 0], [0.36, 0.5, 0.36], { name: "point" });
  },
  anim: { idle: { length: 4, bones: { gravimeter_bob: { rot: t => [4 * Math.sin(t * Math.PI / 2), 0, 5 * Math.cos(t * Math.PI / 2)], step: 0.25 } } } },
};
