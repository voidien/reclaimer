const F = require("./_plating.js");
module.exports = {
  about: "Hull Plating Mk I: one riveted andesite plate with a brass edge, braced from behind", tier: 2,
  build(m, P) {
    F.brace(m, 3.2, 3.5, 0);
    F.plate(m, "brass", [0, 1.95, -0.3], 3.5, 3.4, 0.35, 0.35, "edge", { paint: { back: [F.back] } });
    F.plate(m, "andesite", [0, 1.95, -0.55], 3.0, 2.9, 0.4, 0.35, "plate", { plain: true });
    for (const s of [1, -1]) for (const v of [1, -1]) m.c(null, "brass", [s * 0.9, 1.95 + v * 0.9, -0.8], [0.4, 0.4, 0.25], { name: `bolt${s}${v}` });
    m.c(null, "andesite", [0, 1.95, -0.85], [0.95, 1.3, 0.25], { name: "boss" });
  },
};
