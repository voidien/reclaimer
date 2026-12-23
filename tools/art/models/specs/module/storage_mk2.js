module.exports = {
  about: "Storage Pod Mk II: two brass barrels side by side in copper bands, a hatch and a gauge on each, one iron lid over both", tier: 2,
  build(m, P) {
    m.c(null, "iron", [0, 0.25, 0], [4.4, 0.5, 2.6], { name: "foot" });
    [-1, 1].forEach((s, i) => {
      const x = s * 1.26;
      m.drum(null, "brass", [x, 2.1, 0], 1.12, 3.2, "y", { name: "barrel" + s });
      for (const y of [1.05, 3.15]) m.drum(null, "copper", [x, y, 0], 1.24, 0.4, "y", { name: "band" + s + y });
      m.c(null, "iron", [x, 2.1, -1.12], [1.2, 1.5, 0.3], { name: "hatch" + s, paint: { front: [P.panel(0, 0, 5, 6, "iron"), P.gauge(1, 1, 3, 4, i ? 0.75 : 0.4, "cyan")] } });
      m.c(null, "brass", [x, 1.2, -1.28], [0.7, 0.3, 0.3], { name: "latch" + s });
    });
    m.c(null, "iron", [0, 3.85, 0], [3.7, 0.4, 1.9], { name: "lid", paint: { top: P.rivets({ every: 3 }) } });
    m.c(null, "copper", [0, 4.2, 0], [1.6, 0.4, 0.7], { name: "handle" });
    m.c(null, "cyan", [0, 3.35, -0.85], [0.45, 0.45, 0.4], { name: "lamp" });
    m.c(null, "andesite", [0, 2.1, 0.7], [0.7, 2.5, 0.7], { name: "spine", paint: { back: P.grille({ u: 1, v: 2, w: 1, h: 7 }) } });
  },
};
