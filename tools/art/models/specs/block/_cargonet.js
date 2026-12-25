// A net lying on a floor: four ropes one way over four the other, all running on into the next block's, a hook where they cross in the middle.
module.exports = across => ({
  about: "a net of ropes that holds crates down", particle: "tan",
  build(m, P) {
    const box = (mat, x, y, z, w, h, d, name) => across ? m.box(null, mat, [z, y, x], [d, h, w], { plain: true, name }) : m.box(null, mat, [x, y, z], [w, h, d], { plain: true, name });
    for (const x of [-6.5, -2.5, 1.5, 5.5]) box("tan", x, 0, -8, 1, 0.6, 16, "rope");
    for (const z of [-6.5, -2.5, 1.5, 5.5]) box("tan", -8, 0.55, z, 16, 0.6, 1, "rope across");
    for (const [x, z] of [[-6.75, -6.75], [5.25, 5.25]]) box("iron", x, 1.1, z, 1.5, 0.4, 1.5, "clamp");
  },
});
