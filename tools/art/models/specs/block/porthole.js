// A hull block with a round window through it from front to back: a thick wall round an octagon of glass, a brass rim on both sides.
module.exports = {
  about: "a round window through a hull block, a brass rim each side", particle: "andesite",
  build(m, P) {
    const wall = { plain: true };
    m.box(null, "andesite", [-8, 0, -7.5], [16, 3, 15], { ...wall, name: "sill" });
    m.box(null, "andesite", [-8, 13, -7.5], [16, 3, 15], { ...wall, name: "lintel" });
    m.box(null, "andesite", [-8, 3, -7.5], [3, 10, 15], { ...wall, mirror: true, name: "jamb" });
    for (const [x, y] of [[-5, 3], [-5, 11.5]]) m.box(null, "iron", [x, y, -7.45], [1.5, 1.5, 14.9], { ...wall, mirror: true, name: "corner" });
    m.box(null, "clearglass", [-5, 3, -0.5], [10, 10, 1], { name: "glass" });
    for (const side of [-1, 1]) {
      m.ring(null, [0, 8, side * 7.25], 6.6, 1.7, 1.5, "z", "brass", { name: "rim" });
      for (const [x, y] of [[-7.5, 0.5], [-7.5, 13.5]]) m.box(null, "iron", [x, y, side < 0 ? -8 : 7.5], [2, 2, 0.5], { mirror: true, plain: true, name: "bolt" });
    }
  },
};
