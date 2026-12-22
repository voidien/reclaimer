// Deflector: a utility mount, for a Mech or bigger. It stops debris rocks.
const { cone, spoke } = require("./_tools_drives.js");
module.exports = {
  about: "a broad steel dish in a brass fork, a cyan ring set in its bowl and a stud in the middle",
  tier: 2,
  build(m, P) {
    const Y = 3, D = "deflector_dish";
    m.c(null, "iron", [0, 0.25, 0.5], [2.8, 0.5, 2.4], { name: "foot" });
    m.c(null, "andesite", [0, 1.5, 1], [1.2, 2.2, 0.9], { name: "post" });
    m.c(null, "brass", [0, 2.85, 1], [1.5, 0.9, 1.1], { name: "knuckle" });
    m.bone(D, "deflector_mount", [0, Y, 0.9]);
    m.drum(D, "iron", [0, Y, 0.15], 1, 0.9, "z", { name: "hub" });
    cone(m, D, "andesite", [0, Y, -0.55], 0.95, 2.2, 0.9, 1.75, 0.3, { name: "petal" });
    for (let i = 0; i < 4; i++) spoke(m, D, "brass", [0, Y, -0.95], 45 + i * 90, 2.2, [0.7, 0.5, 0.5], { name: "clamp" + i });
    m.ring(D, [0, Y, -0.62], 1.32, 0.2, 0.22, "z", "cyan", { name: "field ring" });
    m.c(D, "brass", [0, Y, -0.6], [0.7, 0.7, 0.9], { name: "stud" });
    m.c(D, "hot", [0, Y, -1.1], [0.4, 0.4, 0.3], { name: "stud tip" });
  },
  anim: { idle: { length: 8, bones: { deflector_dish: { rot: t => [0, 10 * Math.sin(t * Math.PI / 4), 0], step: 0.5 } } } },
};
