// For any wall: two boards on brackets, bare, three things to a board (hull/ShowBlock; the game draws what lies there). It runs on into the next one's, as the
// Parts Shelf does. The boards' tops are at 1 and 9: ShowBlock.Kind.SHELF's own numbers.
module.exports = {
  about: "a wall shelf: two bare plates with lips on brackets, for things to stand on",
  particle: "andesite",
  build(m, P) {
    for (const y of [0, 8]) {
      m.box(null, "andesite", [-8, y, 1], [16, 1, 7], { name: "board", plain: true, paint: { top: [P.seam("v", 5), P.seam("v", 10)] } });
      m.box(null, "iron", [-8, y, 0.25], [16, 1.5, 0.75], { name: "lip" });
      m.box(null, "copper", [-6.5, y + 1, 7], [1, y ? 5 : 7, 1], { name: "bracket", mirror: true });
    }
  },
};
