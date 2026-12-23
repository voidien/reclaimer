const T = require("./_tools_drives.js");
module.exports = {
  about: "a wide brass funnel with a slow iron rotor in its throat, an andesite pump behind and copper pipes to a tank", tier: 2,
  build(m, P) {
    const y = 2.3, R = "matter_harvester_rotor";
    m.c(null, "iron", [0, 0.25, 0.4], [2.8, 0.5, 2.6], { name: "foot" });
    m.c(null, "iron", [0, 0.85, 0.5], [1.3, 1.0, 1.1], { name: "stand" });
    m.drum(null, "andesite", [0, y, 0.55], 1.15, 1.7, "z", { name: "pump" });
    m.c(null, "iron", [0, y, 1.45], [1.3, 1.3, 0.35], { name: "end cap", paint: { back: P.grille({ u: 1, v: 1, w: 3, h: 3 }) } });
    T.cone(m, null, "brass", [0, y, -1.1], 1.0, 1.95, 1.4, 1.6, 0.26, { name: "funnel", plain: true });
    m.c(null, "pit", [0, y, -0.4], [1.6, 1.6, 0.2], { name: "throat", plain: true });
    m.bone(R, "matter_harvester_mount", [0, y, -0.7]);
    for (let i = 0; i < 3; i++) m.c(R, "iron", [0, y, -0.72], [0.34, 2.1, 0.2 + i * 0.12], { name: "vane" + i, rot: [0, 0, i * 60], plain: true });
    m.c(R, "cyan", [0, y, -0.95], [0.55, 0.55, 0.4], { name: "hub" });
    m.drum(null, "copper", [0, y + 1.65, 0.75], 0.55, 1.7, "z", { name: "tank" });
    m.pipe(null, "copper", [[1.0, y - 0.45, 0.9], [1.65, y - 0.45, 0.9], [1.65, y + 1.65, 0.9], [0.4, y + 1.65, 0.9]], 0.38, { collar: "brass", name: "pipe" });
  },
  anim: { idle: { length: 6, bones: { matter_harvester_rotor: { rot: { 0: [0, 0, 0], 6: [0, 0, 360] } } } } },
};
