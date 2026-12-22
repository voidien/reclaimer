// Sensor. Feels veins through rock: a stubby probe held out level, a pale teal crystal in its claws.
module.exports = {
  about: "a short probe pointing forward: dark ribbed grip, brass collar and claws, a pale teal crystal tip",
  tier: 2,
  build(m, P) {
    m.mat("crystal", { ramp: ["#2C6F6A", "#4FA79C", "#7FD0C2", "#A9E6DA", "#CFF5EC", "#F0FFFB"], b: 2, glow: 1 });
    m.c(null, "iron", [0, 0.25, 0.4], [2.4, 0.5, 2.4], { name: "foot" });
    m.c(null, "andesite", [0, 0.95, 0.6], [1.2, 1.1, 1.2], { name: "post" });
    m.bone("ore_prospector_probe", "ore_prospector_mount", [0, 2.3, 0.6], [8, 0, 0]);
    const b = "ore_prospector_probe", y = 2.3;
    m.c(b, "brass", [0, 1.65, 0.6], [1.0, 0.5, 0.9], { name: "saddle" });
    m.drum(b, "iron", [0, y, 0.8], 0.8, 2.0, "z", { name: "grip", paint: { all: P.grille({ u: 0, v: 0, step: 2, dir: "v" }) } });
    m.c(b, "copper", [0, y, 1.95], [1.0, 1.0, 0.5], { name: "tail", paint: { back: P.dial(2, 2, 1.6, { rim: "copper", turn: 45 }) } });
    m.drum(b, "brass", [0, y, -0.4], 1.05, 0.6, "z", { name: "collar" });
    m.c(b, "brass", [0, y + 0.95, -0.95], [0.4, 0.32, 1.0], { name: "claw top" });
    m.c(b, "brass", [0, y - 0.95, -0.95], [0.4, 0.32, 1.0], { name: "claw foot" });
    m.c(b, "brass", [0.95, y, -0.95], [0.32, 0.4, 1.0], { name: "claw side", mirror: true });
    m.bone("ore_prospector_crystal", b, [0, y, -1.2]);
    const k = "ore_prospector_crystal", facet = { sides: P.fill("crystal:2"), top: P.fill("crystal:3"), left: P.fill("crystal:3"), front: P.fill("crystal:3") };
    m.c(k, "crystal", [0, y, -1.5], [1.05, 1.05, 1.7], { name: "crystal", rot: [0, 0, 45], paint: facet });
    m.c(k, "crystal", [0, y, -2.55], [0.62, 0.62, 0.7], { name: "crystal tip", rot: [0, 0, 45], paint: { all: P.fill("crystal:4") } });
  },
  anim: { idle: { length: 2, bones: { ore_prospector_crystal: { scale: { 0: [1, 1, 1], 0.25: [1.12, 1.12, 1.12], 0.8: [1, 1, 1], 2: [1, 1, 1] } } } } },
};
