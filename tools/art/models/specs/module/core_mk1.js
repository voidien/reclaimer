const F = require("./_cores.js");
// Core: the first one a body has. One worn gear round a small eye; Mk II adds the brass gear, Mk III the third ring.
module.exports = {
  about: "Core Mk I: one worn iron gear on a patched andesite case, a small cyan eye behind two bars", tier: 1,
  build(m, P) {
    const y = 2.05;
    m.c(null, "iron", [0, 0.25, 0.2], [2.3, 0.5, 1.9], { name: "foot" });
    m.c(null, "andesite", [0, y, 0.65], [2.5, 2.5, 1.3], { name: "case", paint: { back: [P.panel(2, 2, 6, 6, "iron", true), P.grille({ u: 3, v: 3, w: 4, h: 4 })] } });
    m.c(null, "rusty", [1.3, 2.7, 0.7], [0.2, 1.1, 0.9], { name: "patch", rot: [8, 0, 0], paint: { left: P.rivets({ inset: 0, mat: "brass" }), right: P.rivets({ inset: 0, mat: "brass" }) } });
    m.bone("core_mk1_gear", "core_mk1_mount", [0, y, -0.3]);
    m.drum("core_mk1_gear", "iron", [0, y, -0.3], 1.5, 0.6, "z", { name: "gear" });
    F.teeth(m, "core_mk1_gear", "iron", [0, y, -0.28], 3.85, 0.75, 0.4, 0, "gear");
    m.ring(null, [0, y, -0.75], 0.82, 0.32, 0.4, "z", "andesite", { name: "rim" });
    m.c(null, "cyan", [0, y, -0.68], [1.1, 1.1, 0.3], { name: "eye" });
    for (const s of [-1, 1]) m.c(null, "iron", [s * 0.27, y, -0.98], [0.18, 1.5, 0.16], { name: "bar" + s, plain: true });
  },
  anim: { idle: { length: 24, bones: { core_mk1_gear: { rot: { 0: [0, 0, 0], 24: [0, 0, 360] } } } } },
};
