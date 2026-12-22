// Sensor. Shows coverage on a small map: a slate on a lectern, three relays standing on its glowing grid.
module.exports = {
  about: "a wide brass-framed slate leaning back on a post: a cyan grid, three bright relays on it",
  tier: 2,
  build(m, P) {
    m.c(null, "iron", [0, 0.25, 0.4], [2.6, 0.5, 2.4], { name: "foot" });
    m.c(null, "brass", [0, 0.62, 0.7], [1.5, 0.3, 1.2], { name: "collar" });
    m.c(null, "andesite", [0, 1.45, 0.85], [1.0, 1.8, 0.7], { name: "post", paint: { back: P.seam("v", 0.5) } });
    m.bone("signal_mapper_slate", "signal_mapper_mount", [0, 2.5, 0.3], [-25, 0, 0]);
    const b = "signal_mapper_slate", y = 2.6, z = 0.1;
    m.c(b, "iron", [0, y, z], [4.2, 2.8, 0.5], { name: "slate", paint: { front: P.screen(1, 1, 15, 9, { step: 4 }), back: [P.rivets(), P.grille({ u: 11, v: 3, w: 4, h: 5 })] } });
    m.c(b, "brass", [0, y + 1.45, z - 0.1], [4.7, 0.4, 0.8], { name: "rail top" });
    m.c(b, "brass", [0, y - 1.45, z - 0.1], [4.7, 0.4, 0.8], { name: "rail foot" });
    m.c(b, "brass", [2.1, y, z - 0.1], [0.4, 2.6, 0.6], { name: "rail side", mirror: true });
    m.c(b, "copper", [0, y, z + 0.5], [1.4, 1.2, 0.7], { name: "hinge box", paint: { back: P.coil(2) } });
    m.c(b, "hot", [-1.15, y + 0.5, z - 0.4], [0.5, 0.5, 0.5], { name: "relay a" });
    m.c(b, "hot", [0.2, y - 0.4, z - 0.4], [0.5, 0.5, 0.5], { name: "relay b" });
    m.c(b, "hot", [1.2, y + 0.25, z - 0.4], [0.5, 0.5, 0.5], { name: "relay c" });
  },
  anim: { idle: { length: 6, bones: { signal_mapper_slate: { rot: { 0: [0, 0, 0], 3: [5, 0, 0], 6: [0, 0, 0] }, ease: "easeInOutSine" } } } },
};
