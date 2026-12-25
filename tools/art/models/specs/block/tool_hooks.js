// For any wall: two rails with two pegs each, bare, for tools to hang on (hull/ShowBlock; the game draws what hangs there).
module.exports = {
  about: "tool hooks: two rails on a thin backboard with two pegs each",
  particle: "iron",
  build(m, P) {
    m.box(null, "andesite", [-7.5, 1, 7], [15, 14, 1], { name: "board", paint: { front: [P.panel(1, 1, 13, 12, "plain", true)] } });
    for (const y of [6.25, 13.25]) {
      m.box(null, "iron", [-8, y, 6.25], [16, 1.25, 0.75], { name: "rail" });
      for (const x of [-4.4, 3.6]) {
        m.box(null, "brass", [x, y + 0.2, 4.6], [0.8, 0.8, 1.7], { name: "peg" });
        m.box(null, "brass", [x + 0.05, y + 1, 4.6], [0.7, 0.7, 0.6], { name: "tip" });
      }
    }
  },
};
