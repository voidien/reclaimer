// Tractor Beam: a tool mount. It draws in loose items and tugs small vessels.
const { cone, spoke } = require("./_tools_drives.js");
module.exports = {
  about: "a ring of six copper coils round an iron spindle, and four brass prongs closing on a cyan bead",
  tier: 2,
  build(m, P) {
    const Y = 2.35, O = [0, Y, 0], C = "tractor_beam_coils", G = "tractor_beam_prongs";
    m.c(null, "iron", [0, 0.25, 0.4], [2.8, 0.5, 2.6], { name: "foot" });
    m.c(null, "andesite", [0, 1.55, 1.25], [1.7, 2.6, 0.6], { name: "post" });
    m.bone(C, "tractor_beam_mount", O);
    m.drum(C, "iron", [0, Y, 0.1], 0.8, 2, "z", { name: "spindle" });
    m.drum(C, "brass", [0, Y, 0.72], 1.45, 0.3, "z", { name: "back plate" });
    for (let i = 0; i < 6; i++) spoke(m, C, "copper", [0, Y, -0.05], 30 + i * 60, 1.2, [0.85, 0.85, 1.3], { name: "coil" + i, paint: { sides: P.coil(2, "v"), ends: P.coil(2, "h") } });
    m.bone(G, "tractor_beam_mount", O);
    m.drum(G, "iron", [0, Y, -0.85], 0.95, 0.4, "z", { name: "front plate" });
    cone(m, G, "brass", [0, Y, -1.3], 0.85, 1.4, 0.9, 0.5, 0.36, { n: 4, from: 45, name: "prong" });
    cone(m, G, "brass", [0, Y, -2], 1.4, 0.75, 0.8, 0.44, 0.32, { n: 4, from: 45, name: "claw" });
    m.c(G, "iron", [0, Y, -1.2], [0.4, 0.4, 0.7], { name: "stalk" });
    m.c(G, "cyan", [0, Y, -1.85], [0.9, 0.9, 0.9], { name: "bead", paint: { front: P.fill("cyan:4") } });
  },
  anim: { idle: { length: 6, bones: { tractor_beam_coils: { rot: { 0: [0, 0, 0], 6: [0, 0, 360] } }, tractor_beam_prongs: { rot: { 0: [0, 0, 0], 6: [0, 0, -360] } } } } },
};
