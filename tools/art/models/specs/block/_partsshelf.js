// Two shelves lying on a floor, their top to +Z: they run on into the next block's, with bins and spare parts on them.
module.exports = across => ({
  about: "two shelves with bins and spare parts", particle: "iron",
  build(m, P) {
    const box = (mat, x, y, z, w, h, d, name) => across ? m.box(null, mat, [z, y, x], [d, h, w], { plain: true, name }) : m.box(null, mat, [x, y, z], [w, h, d], { plain: true, name });
    for (const z of [-7, 1]) {
      box("andesite", -8, 0, z, 16, 8, 1, "shelf");
      box("brass", -8, 7, z + 1, 16, 1, 0.75, "lip");
      for (const x of [-6.5, 5.5]) box("iron", x, 0.5, z - 1, 1, 5.5, 1, "bracket");
    }
    box("iron", -8, 0, -6, 16, 0.5, 7, "back"); box("iron", -8, 0, 2, 16, 0.5, 6, "upper back");
    box("tan", -7, 1, -6, 5, 5.5, 4, "bin"); box("copper", -1, 1, -6, 3, 5, 3, "part"); box("tan", 3, 1, -6, 4, 5.5, 5, "tall bin");
    box("brass", -6.5, 1.5, 2, 3, 4, 3, "cog box"); box("tan", -2.5, 1, 2, 5, 5.5, 4, "bin"); box("copper", 3.5, 1.5, 2, 1.5, 4.5, 4.5, "pipe"); box("copper", 5.5, 1.5, 2, 1.5, 4.5, 3.5, "pipe");
  },
});
