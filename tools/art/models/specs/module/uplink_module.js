// Utility, for a Frigate and up. A seat a body carries with it: a squat sealed box, a small dish and one lamp on its lid.
module.exports = {
  about: "a squat andesite box with brass straps, a small dish to one side of its lid and a cyan lamp on the other",
  tier: 2,
  build(m, P) {
    m.c(null, "iron", [0, 0.25, 0], [4.4, 0.5, 3.4], { name: "foot" });
    m.c(null, "andesite", [0, 1.25, 0], [4.0, 1.6, 3.0], { name: "box", paint: { front: [P.grille({ u: 5, v: 2, w: 6, h: 3 })], back: [P.panel(5, 1, 6, 4, "iron", true), P.bolt(7, 2)], left: P.rivets(), right: P.rivets() } });
    m.c(null, "brass", [1.35, 1.3, 0], [0.45, 1.75, 3.25], { name: "strap", mirror: true });
    m.c(null, "iron", [0, 2.15, 0], [4.2, 0.3, 3.2], { name: "lid" });
    m.c(null, "brass", [1.35, 2.45, -0.6], [0.7, 0.4, 0.7], { name: "lamp seat" });
    m.c(null, "cyan", [1.35, 2.9, -0.6], [0.5, 0.6, 0.5], { name: "lamp" });
    m.c(null, "iron", [-0.7, 2.6, 0.3], [0.5, 0.8, 0.5], { name: "stem" });
    m.bone("uplink_module_dish", "uplink_module_mount", [-0.7, 3.0, 0.3], [30, 0, 0]);
    const b = "uplink_module_dish";
    m.drum(b, "iron", [-0.7, 3.2, 0.1], 0.95, 0.25, "z", { name: "dish" });
    m.ring(b, [-0.7, 3.2, -0.1], 1.05, 0.35, 0.28, "z", "brass", { name: "dish rim" });
    m.c(b, "copper", [-0.7, 3.2, -0.35], [0.28, 0.28, 0.9], { name: "feed" });
  },
  anim: { idle: { length: 6, bones: { uplink_module_dish: { rot: { 0: [0, 0, 0], 1.5: [0, 25, 0], 4.5: [0, -25, 0], 6: [0, 0, 0] }, ease: "easeInOutSine" } } } },
};
