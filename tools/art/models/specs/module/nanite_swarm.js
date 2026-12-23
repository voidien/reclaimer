const T = require("./_tools_drives.js");
const why = "nanites hang in the air round their emitter";
module.exports = {
  about: "a brass bowl on an iron stand with a cyan spark in it, and two rings of silver and cyan specks turning over it", tier: 2,
  build(m, P) {
    m.c(null, "iron", [0, 0.25, 0], [2.6, 0.5, 2.6], { name: "foot" });
    m.c(null, "andesite", [0, 0.8, 0], [1.4, 0.8, 1.4], { name: "stand", paint: { sides: P.grille({ u: 1, v: 1, w: 4, h: 2 }) } });
    m.drum(null, "brass", [0, 1.35, 0], 1.0, 0.45, "y", { name: "bowl" });
    m.ring(null, [0, 1.6, 0], 1.15, 0.3, 0.4, "y", "brass", { name: "lip" });
    m.c(null, "cyan", [0, 1.78, 0], [0.9, 0.5, 0.9], { name: "spark" });
    for (const [b, y, r, n, off] of [["low", 2.55, 1.35, 7, 0], ["high", 3.5, 0.85, 5, 20]]) {
      const bone = "nanite_swarm_" + b; m.bone(bone, "nanite_swarm_mount", [0, y, 0]);
      for (let i = 0; i < n; i++) {
        const q = (off + i * 360 / n) * Math.PI / 180, s = i % 3 === 0 ? 0.46 : 0.32;
        m.c(bone, i % 2 ? "cyan" : "andesite", [Math.sin(q) * r, y + ((i * 5) % 4 - 1.5) * 0.22, Math.cos(q) * r], [s, s, s], { name: b + i, rot: [0, i * 40, 0], free: why, plain: true });
      }
    }
    m.c("nanite_swarm_high", "cyan", [0, 4.2, 0], [0.3, 0.3, 0.3], { name: "stray", free: why });
  },
  anim: { idle: { length: 8, bones: { nanite_swarm_low: { rot: { 0: [0, 0, 0], 8: [0, 360, 0] } }, nanite_swarm_high: { rot: { 0: [0, 0, 0], 8: [0, -360, 0] } } } } },
};
