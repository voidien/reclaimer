// Thruster Mk I: the first engine, on a thruster mount. Set on its axis, as the other engines are, so all fit the same pod.
const { cone, fire } = require("./_tools_drives.js");
module.exports = {
  about: "a small patched engine: a rusted chamber clamped to its plate, a short copper bell of six plates with one of scrap, one feed pipe",
  tier: 1,
  build(m, P) {
    m.c(null, "iron", [0, 0, 0.35], [2.5, 0.5, 1.8], { name: "mount plate" });
    m.drum(null, "andesite", [0, 0, 0.05], 0.8, 1.5, "z", { name: "chamber" });
    m.drum(null, "iron", [0, 0, -0.7], 0.92, 0.36, "z", { name: "clamp" });
    cone(m, null, "copper", [0, 0, -1.45], 0.72, 1.2, 1.35, 1.3, 0.26, { n: 6, name: "bell", each: i => i === 2 ? { mat: "scrap" } : {} });
    fire(m, null, "hot", [0, 0, -1.05], 0.9);
    m.pipe(null, "copper", [[1.12, 0, 0.5], [1.12, 0, -0.7], [0.6, 0, -0.7]], 0.4, { name: "feed" });
  },
};
