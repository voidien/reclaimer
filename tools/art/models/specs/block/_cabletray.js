// A tray of cables lying on a floor: a plate with two lips, three cables, a clip across them. All of it runs on into the next block's.
module.exports = across => ({
  about: "a tray with three cables and a clip across them", particle: "iron",
  build(m, P) {
    const box = (mat, x, y, z, w, h, d, name) => across ? m.box(null, mat, [z, y, x], [d, h, w], { plain: true, name }) : m.box(null, mat, [x, y, z], [w, h, d], { plain: true, name });
    box("andesite", -5, 0, -8, 10, 0.5, 16, "plate");
    for (const x of [-6, 5]) box("andesite", x, 0, -8, 1, 2.5, 16, "lip");
    box("copper", -4, 0.5, -8, 2, 1.5, 16, "copper cable");
    box("iron", -1, 0.5, -8, 2, 1.5, 16, "steel cable");
    box("copper", 2, 0.5, -8, 2, 1.5, 16, "copper cable");
    box("brass", -5, 2, -1, 10, 0.5, 2, "clip");
  },
});
