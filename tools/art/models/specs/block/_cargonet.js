// A net lying on a floor: four ropes one way over four the other, all running on into the next block's, a hook where they cross in the middle.
module.exports = across => ({
  about: "a net of ropes that holds crates down", particle: "webbing",
  build(m, P) {
    // Pale webbing: in tan it was the crates' own brown, and read as a wooden lattice on them.
    m.mat("webbing", { ramp: ["#5A5648", "#7A7561", "#9C967D", "#BDB79C", "#D4CFB6", "#E9E5D2"], metal: 0 });
    const box = (mat, x, y, z, w, h, d, name) => across ? m.box(null, mat, [z, y, x], [d, h, w], { plain: true, name }) : m.box(null, mat, [x, y, z], [w, h, d], { plain: true, name });
    for (const x of [-6.5, -2.5, 1.5, 5.5]) box("webbing", x, 0, -8, 1, 0.6, 16, "rope");
    for (const z of [-6.5, -2.5, 1.5, 5.5]) box("webbing", -8, 0.55, z, 16, 0.6, 1, "rope across");
    for (const [x, z] of [[-6.75, -6.75], [5.25, 5.25]]) box("iron", x, 1.1, z, 1.5, 0.4, 1.5, "clamp");
  },
});
