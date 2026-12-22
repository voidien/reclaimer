// Cloud Collector: a tool mount. It gathers raw items out of a dust cloud flown through.
module.exports = {
  about: "a wide square steel scoop, a brass fan in its throat, and a brass spout bent down into the foot",
  tier: 2,
  build(m, P) {
    const Y = 2.45, F = "cloud_collector_fan";
    m.c(null, "iron", [0, 0.25, 0.9], [2.6, 0.5, 2.4], { name: "foot" });
    const frame = (half, t, d, z, mat, name) => {
      for (const s of [-1, 1]) {
        m.c(null, mat, [0, Y + s * (half - t / 2), z], [2 * half, t, d], { name: name + " bar" + s });
        m.c(null, mat, [s * (half - t / 2), Y, z], [t, 2 * (half - t), d - 0.06], { name: name + " post" + s });
      }
    };
    // the flare goes out in square steps: leaned plates pushed their corners through each other
    frame(1.92, 0.42, 0.5, -1.5, "andesite", "scoop"); frame(2.12, 0.42, 0.5, -1.9, "andesite", "flare"); frame(2.34, 0.42, 0.45, -2.3, "andesite", "lip");
    frame(1.7, 0.4, 0.8, -0.95, "andesite", "throat");
    m.c(null, "iron", [0, Y, -0.45], [2.9, 2.9, 0.5], { name: "screen", paint: { front: [P.fill("pit"), P.grille({ u: 0, v: 0, w: 12, h: 12, step: 3, mat: "iron:0" })] } });
    m.c(null, "andesite", [0, Y, 0.1], [1.9, 1.9, 0.7], { name: "neck" });
    m.bone(F, "cloud_collector_mount", [0, Y, -1]);
    m.c(F, "brass", [0, Y, -1], [2.44, 0.56, 0.2], { name: "blade a" });
    m.c(F, "brass", [0, Y, -0.98], [0.56, 2.44, 0.2], { name: "blade b" });
    m.c(F, "copper", [0, Y, -0.98], [0.76, 0.76, 0.7], { name: "hub" });
    m.pipe(null, "brass", [[0, Y, 0.3], [0, Y, 1.3], [0, 0.6, 1.3]], 1.05, { collar: "brass", name: "spout" });
    m.c(null, "copper", [0, 0.75, 1.3], [1.5, 0.4, 1.5], { name: "spout ring" });
  },
  anim: { idle: { length: 4, bones: { cloud_collector_fan: { rot: { 0: [0, 0, 0], 4: [0, 0, 360] } } } } },
};
