// Repair Arm: a tool mount. It welds worn sections and shells.
module.exports = {
  about: "a jointed welding arm: turntable, upper arm, cog elbow, forearm, and a welding tip with a cyan spark",
  tier: 2,
  build(m, P) {
    m.c(null, "iron", [0, 0.25, 0.4], [3, 0.5, 2.8], { name: "foot" });
    m.bone("repair_arm_turn", "repair_arm_mount", [0, 0.5, 0.4]);
    m.drum("repair_arm_turn", "brass", [0, 0.72, 0.4], 1.05, 0.5, "y", { name: "turntable" });
    for (const s of [-1, 1]) m.c("repair_arm_turn", "andesite", [s * 0.72, 1.4, 0.4], [0.4, 1.3, 1.2], { name: "cheek" + s });
    m.drum("repair_arm_turn", "brass", [0, 1.6, 0.4], 0.42, 2.1, "x", { name: "shoulder pin" });
    m.bone("repair_arm_upper", "repair_arm_turn", [0, 1.6, 0.4], [24, 0, 0]);
    m.c("repair_arm_upper", "andesite", [0, 2.7, 0.4], [0.72, 2.4, 0.85], { name: "upper arm", paint: { sides: [P.seam("h", 0.5)] } });
    m.c("repair_arm_upper", "copper", [0, 2.4, 1], [0.5, 1.5, 0.5], { name: "ram" });
    m.c("repair_arm_upper", "iron", [0, 3.3, 1], [0.26, 0.8, 0.26], { name: "ram rod" });
    m.c("repair_arm_upper", "iron", [0, 1.75, 0.85], [0.4, 0.4, 0.5], { name: "ram lug" });
    m.c("repair_arm_upper", "iron", [0, 3.6, 0.8], [0.34, 0.3, 0.85], { name: "ram eye" });
    m.bone("repair_arm_fore", "repair_arm_upper", [0, 3.9, 0.4], [-34, 0, 0]);
    m.cog("repair_arm_fore", "brass", [0, 3.9, 0.4], 0.72, 1.15, "x", { name: "elbow" });
    m.c("repair_arm_fore", "brass", [0, 3.9, -1.3], [0.62, 0.66, 2.8], { name: "forearm" });
    m.c("repair_arm_fore", "copper", [0, 4.3, -1.25], [0.3, 0.3, 2.5], { name: "gas line" });
    m.bone("repair_arm_tip", "repair_arm_fore", [0, 3.9, -2.8], [-50, 0, 0]);
    m.c("repair_arm_tip", "iron", [0, 3.9, -2.8], [0.95, 0.9, 0.9], { name: "wrist" });
    m.c("repair_arm_tip", "copper", [0, 3.9, -3.6], [0.5, 0.5, 0.9], { name: "welding tip" });
    m.c("repair_arm_tip", "hot", [0, 3.9, -4.15], [0.4, 0.4, 0.36], { name: "spark" });
  },
  anim: { idle: { length: 6, bones: {
    repair_arm_turn: { rot: t => [0, 16 * Math.sin(t * Math.PI / 3), 0], step: 0.5 },
    repair_arm_fore: { rot: t => [6 * Math.sin(t * Math.PI / 3), 0, 0], step: 0.5 },
    repair_arm_tip: { rot: t => [8 * Math.sin(t * Math.PI * 2 / 3), 0, 0], step: 0.5 } } } },
};
