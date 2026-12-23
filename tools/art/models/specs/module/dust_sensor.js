// Sensor. Feels the dust cloud it is in: a brass-rimmed lens, a sample horn beside it, two feelers of unequal length.
module.exports = {
  about: "a round cyan lens in a brass rim, a copper sampling horn at its side and two bent feelers with lit tips", tier: 2,
  build(m, P) {
    const y = 1.85;
    m.c(null, "iron", [0, 0.25, 0.15], [2.6, 0.5, 2.4], { name: "foot" });
    m.c(null, "andesite", [0, y - 0.1, 0.45], [2.4, 2.6, 1.6], { name: "case", paint: { back: P.grille({ u: 2, v: 2, w: 6, h: 5 }), top: P.rivets() } });
    m.ring(null, [0, y, -0.5], 1.05, 0.36, 0.5, "z", "brass", { name: "rim" });
    m.c(null, "cyan", [0, y, -0.42], [1.4, 1.4, 0.3], { name: "lens" });
    m.c(null, "iron", [0, y, -0.62], [0.34, 0.34, 0.2], { name: "pupil", plain: true });
    m.c(null, "copper", [-1.5, y - 0.1, 0.3], [0.7, 0.7, 1.0], { name: "horn neck" });
    m.c(null, "copper", [-1.65, y - 0.1, -0.5], [1.15, 1.15, 0.6], { name: "horn", paint: { front: [P.pit(1, 1, 3, 3)] } });
    m.bone("dust_sensor_feelers", "dust_sensor_mount", [0, 3.0, 0.5]);
    const f = "dust_sensor_feelers"; m.c(f, "brass", [0, 3.1, 0.5], [1.9, 0.35, 0.7], { name: "feeler bar" });
    for (const [x, h, a] of [[-0.65, 1.1, 12], [0.65, 1.7, -12]]) {
      m.c(f, "iron", [x, 3.2 + h / 2, 0.5], [0.3, h, 0.3], { name: "feeler" + x, rot: [0, 0, a], about: [x, 3.2, 0.5] });
      m.c(f, "cyan", [x, 3.2 + h + 0.15, 0.5], [0.5, 0.45, 0.5], { name: "tip" + x, rot: [0, 0, a], about: [x, 3.2, 0.5] });
    }
  },
  anim: { idle: { length: 6, bones: { dust_sensor_feelers: { rot: t => [8 * Math.sin(t * Math.PI / 3), 0, 0], step: 0.5 } } } },
};
