// Running Lights: trim, a bar of three lamps in the player's colour. It lies flat where the body's rig puts its trim.
module.exports = {
  about: "a flat bar: an iron back, a brass rail with copper ends, three lamps in the player's colour each in a brass cage, the middle one the largest",
  tier: 2,
  build(m, P) {
    m.c(null, "iron", [0, 0.2, 0], [6, 0.4, 2], { name: "back" });
    m.c(null, "brass", [0, 0.55, 0], [5.4, 0.36, 1.3], { name: "rail", plain: true, paint: { top: P.seam("h", 0.5) } });
    m.c(null, "copper", [2.8, 0.5, 0], [0.5, 0.7, 1.6], { name: "end", mirror: true });
    const lamp = (n, x, s) => {
      m.c(null, "iron", [x, 0.8, 0], [s + 0.3, 0.3, s + 0.3], { name: n + " seat", plain: true });
      m.c(null, "cyan", [x, 1.05, 0], [s, 0.6, s], { name: n, paint: { top: P.fill("cyan:5") } });
      m.c(null, "brass", [x, 1.12, 0], [0.24, 0.66, s + 0.24], { name: n + " cage", plain: true });
    };
    lamp("middle", 0, 1.3); lamp("left", -1.75, 0.95); lamp("right", 1.75, 0.95);
  },
};
