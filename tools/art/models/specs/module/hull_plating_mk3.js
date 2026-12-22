const F = require("./_plating.js");
module.exports = {
  about: "Hull Plating Mk III: a thick dark stack of three plates with swept side plates, a hairline of light down its brass keel", tier: 3,
  build(m, P) {
    F.brace(m, 4.0, 4.6, 0.4);
    F.plate(m, "iron", [0, 2.6, 0.05], 4.0, 4.7, 0.6, 0.4, "back plate", { plain: true });
    F.plate(m, "brass", [0, 2.6, -0.32], 3.6, 4.15, 0.25, 0.35, "edge", { paint: { back: [F.back] } });
    F.plate(m, "andesite", [0, 2.6, -0.65], 3.4, 3.9, 0.5, 0.35, "middle plate", { plain: true });
    m.c(null, "iron", [0, 2.6, -1.05], [2.0, 3.3, 0.5], { name: "keel plate", plain: true });
    m.c(null, "brass", [0.3, 2.6, -1.35], [0.36, 3.6, 0.3], { name: "keel", mirror: true });
    m.c(null, "cyan", [0, 2.6, -1.26], [0.25, 3.0, 0.2], { name: "hairline", paint: { all: P.fill("cyan:2") } });
    m.c(null, "iron", [2.0, 2.5, 0.3], [0.9, 3.5, 0.55], { name: "wing", mirror: true, rot: [0, -40, 0] });
    for (const s of [1, -1]) for (const v of [1, -1]) m.c(null, "brass", [s * 1.32, 2.6 + v * 1.35, -0.98], [0.4, 0.4, 0.25], { name: `bolt${s}${v}` });
  },
};
