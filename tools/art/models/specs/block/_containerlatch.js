// The locking gear of a container's door lying on a floor: two rods that run on into the next block's, their guides, and a handle on each.
module.exports = across => ({
  about: "two locking rods with their guides and handles, for a container's door", particle: "iron",
  build(m, P) {
    const box = (mat, x, y, z, w, h, d, name) => across ? m.box(null, mat, [z, y, x], [d, h, w], { plain: true, name }) : m.box(null, mat, [x, y, z], [w, h, d], { plain: true, name });
    for (const z of [-6.5, 4.5]) box("andesite", -4, 0.05, z + 0.25, 8, 0.6, 1.5, "bar");
    for (const x of [-5, 4]) {
      box("iron", x, 0.5, -8, 1, 1, 16, "rod");
      for (const z of [-6.5, 4.5]) box("andesite", x - 1, 0, z, 3, 1.75, 2, "guide");
    }
    box("brass", -4.75, 1.5, -1.5, 4, 0.5, 1, "handle");
    box("brass", 0.75, 1.5, 0.5, 4, 0.5, 1, "handle");
    for (const [x, z] of [[-1.5, -1.5], [0.75, 0.5]]) box("andesite", x, 0, z, 0.75, 1.5, 1, "catch");
  },
});
