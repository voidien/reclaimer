module.exports = {
  about: "Ark Cell: an old ship's battery, a heavy pale cylinder strapped down on its side in a cradle, copper poles at its ends, one green lamp", tier: 2,
  build(m, P) {
    m.mat("arkwhite", { ramp: ["#5B6166", "#838A8C", "#A5ABAA", "#C3C7C2", "#D9DBD4", "#EDEEE8"], b: 3, rust: 0.09 });
    const y = 2.15, scuff = c => { for (const [u, v] of [[1, 3], [2, 3], [4, 0], [7, 1], [8, 2], [10, 4]]) c.add(u, v, -2); };
    m.c(null, "scrap", [0, 0.25, 0], [4.0, 0.5, 2.2], { name: "foot", plain: true });
    m.c(null, "iron", [1.15, 0.85, 0], [0.7, 0.9, 2.5], { name: "saddle", mirror: true, plain: true });
    m.drum(null, "arkwhite", [0, y, 0], 1.4, 3.1, "x", { name: "cell", paint: { sides: [scuff], top: [scuff] } });
    m.drum(null, "iron", [0, y, 0], 1.12, 3.7, "x", { name: "cap" });
    m.drum(null, "copper", [0, y, 0], 0.5, 4.5, "x", { name: "pole" });
    for (const s of [1, -1]) m.drum(null, "brass", [s * 1.15, y, 0], 1.5, 0.35, "x", { name: "strap" + s });
    m.c(null, "copper", [2.05, 1.05, 0], [0.3, 1.9, 0.5], { name: "lead", mirror: true });
    m.c(null, "iron", [0, y, -1.42], [1.5, 1.0, 0.25], { name: "charge glass", plain: true, paint: { front: [P.fill("iron:1"), c => { ["green:3", "green:2", "green:2", "green:0"].forEach((g, i) => c.rect(1 + i, 1, 1, 2, g)); }] } });
    m.c(null, "iron", [0, y + 1.45, 0], [0.9, 0.3, 0.9], { name: "lamp seat" });
    m.c(null, "green", [0, y + 1.8, 0], [0.55, 0.5, 0.55], { name: "lamp" });
  },
};
