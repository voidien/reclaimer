const S = require("./_solar.js"), T = require("./_tools_drives.js");
module.exports = {
  about: "Solar Core Mk III: a fan of five sails over a steel heart with a toothed brass rim", tier: 3,
  build(m, P) {
    S.cells(m); const y = 1.75;
    m.c(null, "iron", [0, 0.3, 0.2], [2.6, 0.6, 2.0], { name: "foot" });
    m.c(null, "andesite", [0, 1.0, 0.6], [1.7, 1.2, 0.9], { name: "neck" });
    [-84, -42, 0, 42, 84].forEach((a, i) => {
      const z = 0.55 + (i % 2) * 0.22;
      T.spoke(m, null, "brass", [0, y, z], a, 1.85, [1.35, 1.9, 0.26], { name: "leaf" + i, plain: true });
      T.spoke(m, null, "cell", [0, y, z - 0.12], a, 1.9, [0.95, 1.5, 0.26], { name: "cells" + i, plain: true, paint: { front: c => { for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) c.set(u, v, v % 3 === 2 ? "cell:0" : u === 1 ? "cell:4" : "cell:2"); } } });
    });
    for (let i = 0; i < 8; i++) T.spoke(m, null, "brass", [0, y, 0.0], i * 45, 1.1, [0.4, 0.5, 0.36 + (i % 2) * 0.05], { name: "tooth" + i, plain: true });
    S.heart(m, P, [0, y, 0], 0.95, "andesite");
  },
};
