const S = require("./_solar.js"), T = require("./_tools_drives.js");
module.exports = {
  about: "Solar Core Mk IV: a full flower of eight sails tipped with light round a great hot heart, a brass ring between", tier: 3,
  build(m, P) {
    S.cells(m); const y = 2.4, b = "solar_core_mk4_flower";
    m.c(null, "iron", [0, 0.3, 0.4], [2.7, 0.6, 2.0], { name: "foot" });
    m.c(null, "brass", [0, 1.15, 0.95], [1.5, 1.4, 0.8], { name: "neck" });
    m.bone(b, "solar_core_mk4_mount", [0, y, 0.5]);
    m.drum(b, "iron", [0, y, 0.6], 1.4, 0.62, "z", { name: "hub" });
    for (let i = 0; i < 8; i++) {
      const z = 0.5 + (i % 2) * 0.24, a = i * 45;
      T.spoke(m, b, "brass", [0, y, z], a, 1.6, [i % 2 ? 0.92 : 1.24, i % 2 ? 1.5 : 1.7, 0.26], { name: "leaf" + i, plain: true });
      T.spoke(m, b, "cell", [0, y, z - 0.12], a, 1.65, [i % 2 ? 0.55 : 0.75, i % 2 ? 1.1 : 1.3, 0.26], { name: "cells" + i, plain: true });
      T.spoke(m, b, "hot", [0, y, z], a, i % 2 ? 2.4 : 2.55, [0.36, 0.3, 0.32], { name: "tip" + i, plain: true });
    }
    m.ring(null, [0, y, -0.05], 1.2, 0.3, 0.4, "z", "brass", { name: "ring" });
    S.heart(m, P, [0, y, -0.15], 0.95, "iron");
  },
  anim: { idle: { length: 32, bones: { solar_core_mk4_flower: { rot: { 0: [0, 0, 0], 32: [0, 0, 360] } } } } },
};
