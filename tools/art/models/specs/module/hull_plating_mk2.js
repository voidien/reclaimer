const F = require("./_plating.js");
module.exports = {
  about: "Hull Plating Mk II: two heavy plates, the lower lapped over the upper, brass along the lap", tier: 2,
  build(m, P) {
    F.brace(m, 3.8, 4.2, 0.2);
    F.plate(m, "andesite", [0, 2.95, -0.2], 3.6, 2.5, 0.6, 0.35, "upper", { plain: true });
    F.plate(m, "brass", [0, 1.62, -0.55], 4.2, 2.5, 0.35, 0.35, "lip", { paint: { back: [F.back] } });
    F.plate(m, "iron", [0, 1.47, -0.8], 4.0, 2.3, 0.6, 0.35, "lower", { plain: true });
    for (const s of [1, -1]) { m.c(null, "brass", [s * 1.2, 3.55, -0.5], [0.45, 0.45, 0.3], { name: "bolt" + s }); m.c(null, "brass", [s * 1.4, 1.5, -1.1], [0.45, 0.45, 0.3], { name: "low bolt" + s }); }
    m.c(null, "andesite", [0, 1.45, -1.1], [1.6, 1.3, 0.3], { name: "boss", plain: true, soft: ["front"], paint: { front: [P.fill("andesite:3"), P.panel(0, 0, 0, 0, 3)] } });
  },
};
