// Sensor. Hears the Dyson swarm: one wide dish turned up to the sky, a small sun at its focus, a thin orbit going round that.
module.exports = {
  about: "one wide shallow dish tipped up to the sky, a small orange sun on a feed at its focus, a thin ring with two small sails round it",
  tier: 2,
  build(m, P) {
    const D = "swarm_uplink_dish", R = "swarm_uplink_ring", Y = 2.35;
    m.c(null, "iron", [0, 0.25, 0], [2.6, 0.5, 2.6], { name: "foot" });
    m.c(null, "brass", [0, 0.62, 0], [1.5, 0.3, 1.5], { name: "collar" });
    m.c(null, "andesite", [0, 1.35, 0.25], [0.8, 1.6, 0.8], { name: "stalk" });
    m.bone(D, "swarm_uplink_mount", [0, Y, 0], [48, 0, 0]);
    m.c(D, "copper", [0, Y, 0.35], [0.95, 0.95, 0.7], { name: "hub", paint: { sides: P.coil(2) } });
    m.drum(D, "andesite", [0, Y, 0], 0.8, 0.34, "z", { name: "dish floor" });
    m.ring(D, [0, Y, -0.24], 1.12, 0.34, 0.76, "z", "andesite", { name: "dish step", plain: true });
    m.ring(D, [0, Y, -0.5], 1.72, 0.34, 0.6, "z", "andesite", { name: "dish wall", plain: true });
    m.ring(D, [0, Y, -0.74], 2.12, 0.4, 0.3, "z", "brass", { name: "dish lip" });
    m.c(D, "copper", [0, Y, -0.75], [0.3, 0.3, 1.3], { name: "feed" });
    m.c(D, "ember", [0, Y, -1.6], [0.66, 0.66, 0.66], { name: "sun", paint: { all: P.fill("ember:2"), front: [P.fill("ember:3"), P.pixels(1, 1, ["w"], { w: "ember:4" })], top: P.fill("ember:3") } });
    m.bone(R, D, [0, Y, -1.6]);
    m.ring(R, [0, Y, -1.6], 1.2, 0.16, 0.16, "z", "iron", { name: "orbit" });
    m.c(R, "iron", [0, Y, -1.6], [2.4, 0.13, 0.13], { name: "spoke" });
    m.c(R, "cyan", [1.2, Y, -1.6], [0.34, 0.6, 0.3], { name: "sail", mirror: true });
  },
  anim: { idle: { length: 8, bones: { swarm_uplink_ring: { rot: { 0: [0, 0, 0], 8: [0, 0, 360] } } } } },
};
