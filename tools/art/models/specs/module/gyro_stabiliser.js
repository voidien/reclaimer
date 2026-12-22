// Utility, for a Frigate and up. Turns a big body faster: a heavy flywheel lying in a tipping ring between two pedestals.
module.exports = {
  about: "a wide heavy steel flywheel lying in a brass ring that tips between two squat pedestals",
  tier: 3,
  build(m, P) {
    m.c(null, "iron", [0, 0.25, 0], [4.7, 0.5, 3.4], { name: "foot", paint: { top: P.tread() } });
    m.c(null, "andesite", [2.1, 1.45, 0], [0.7, 2.1, 1.5], { name: "pedestal", mirror: true, paint: { right: P.rivets(), left: P.rivets() } });
    m.c(null, "brass", [2.1, 2.55, 0], [0.9, 0.6, 1.7], { name: "bearing cap", mirror: true });
    m.bone("gyro_stabiliser_ring", "gyro_stabiliser_mount", [0, 2.4, 0], [-22, 0, 0]);
    const r = "gyro_stabiliser_ring", y = 2.4;
    m.ring(r, [0, y, 0], 1.72, 0.7, 0.32, "y", "brass", { name: "gimbal" });
    m.c(r, "iron", [0, y - 0.45, 0], [0.6, 0.3, 3.4], { name: "keel bar" });
    m.bone("gyro_stabiliser_wheel", r, [0, y, 0]);
    const w = "gyro_stabiliser_wheel";
    m.drum(w, "andesite", [0, y + 0.25, 0], 1.4, 1.0, "y", { name: "flywheel" });
    m.drum(w, "iron", [0, y + 0.75, 0], 0.85, 0.3, "y", { name: "web" });
    m.c(w, "copper", [0, y + 0.95, 0], [0.9, 0.5, 0.9], { name: "hub" });
    m.c(w, "iron", [0, y + 0.4, 0], [0.4, 1.8, 0.4], { name: "axle" });
    m.c(w, "copper", [1.08, y + 0.8, 0], [0.4, 0.3, 0.55], { name: "balance weight", mirror: true });
  },
  anim: { idle: { length: 6, bones: { gyro_stabiliser_ring: { rot: { 0: [0, 0, 0], 1.5: [-6, 0, 0], 4.5: [30, 0, 0], 6: [0, 0, 0] }, ease: "easeInOutSine" }, gyro_stabiliser_wheel: { rot: { 0: [0, 0, 0], 6: [0, 1440, 0] } } } } },
};
