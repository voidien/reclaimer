// Storage. The first pod: one hooped barrel. Mk II is two brass ones under one lid, the Cargo Hold a square container.
module.exports = {
  about: "Storage Pod Mk I: a dented andesite barrel in two rusty hoops, a round hatch with a brass latch, a carrying handle", tier: 1,
  build(m, P) {
    m.c(null, "iron", [0, 0.25, 0], [2.6, 0.5, 2.6], { name: "foot" });
    m.drum(null, "andesite", [0, 2.0, 0], 1.4, 3.0, "y", { name: "barrel" });
    for (const y of [1.0, 3.0]) m.drum(null, "rusty", [0, y, 0], 1.55, 0.42, "y", { name: "hoop" + y });
    m.c(null, "iron", [0, 2.0, -1.4], [1.5, 1.5, 0.3], { name: "hatch", paint: { front: [P.panel(1, 1, 4, 4, "andesite"), P.pixels(2, 2, ["d.", "dd"], { d: "metallic:4" })] } });
    m.c(null, "brass", [0.72, 2.0, -1.55], [0.35, 0.6, 0.35], { name: "latch" });
    m.c(null, "cyan", [-0.5, 2.98, -1.5], [0.4, 0.3, 0.4], { name: "lamp" });
    m.drum(null, "iron", [0, 3.6, 0], 1.1, 0.35, "y", { name: "lid" });
    for (const s of [-1, 1]) m.c(null, "copper", [s * 0.6, 3.95, 0], [0.26, 0.55, 0.28], { name: "handle post" + s });
    m.c(null, "copper", [0, 4.25, 0], [1.6, 0.3, 0.4], { name: "handle" });
    m.c(null, "tan", [1.35, 1.95, 0.5], [0.24, 1.0, 1.0], { name: "patch", rot: [0, 0, 6] });
  },
};
