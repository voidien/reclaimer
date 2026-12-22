// Utility. A Drone or Mech rolls faster: one upright ring, a small steel flywheel lying in it.
module.exports = {
  about: "a tiny upright brass ring with a small steel flywheel in it and one cyan pin on top",
  tier: 2,
  build(m, P) {
    m.c(null, "iron", [0, 0.2, 0], [1.8, 0.4, 1.8], { name: "foot" });
    m.c(null, "copper", [0, 0.55, 0], [0.8, 0.4, 0.8], { name: "bearing" });
    m.bone("compact_gyro_ring", "compact_gyro_mount", [0, 0.7, 0]);
    m.ring("compact_gyro_ring", [0, 2.05, 0], 1.25, 0.5, 0.3, "z", "brass", { name: "gimbal" });
    m.c("compact_gyro_ring", "cyan", [0, 3.55, 0], [0.36, 0.4, 0.36], { name: "pin light" });
    m.bone("compact_gyro_wheel", "compact_gyro_ring", [0, 2.05, 0]);
    m.c("compact_gyro_wheel", "iron", [0, 2.05, 0], [0.3, 2.3, 0.3], { name: "axle" });
    m.drum("compact_gyro_wheel", "andesite", [0, 2.05, 0], 0.85, 0.5, "y", { name: "flywheel" });
    m.c("compact_gyro_wheel", "brass", [0, 2.05, 0], [0.6, 0.95, 0.6], { name: "hub" });
    m.c("compact_gyro_wheel", "copper", [0.72, 2.05, 0], [0.4, 0.78, 0.4], { name: "balance weight", mirror: true });
  },
  anim: { idle: { length: 4, bones: { compact_gyro_ring: { rot: { 0: [0, 0, 0], 4: [0, 360, 0] } }, compact_gyro_wheel: { rot: { 0: [0, 0, 0], 4: [0, 1080, 0] } } } } },
};
