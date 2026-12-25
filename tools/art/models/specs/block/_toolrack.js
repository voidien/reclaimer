// A tool rack lying on a floor, its top to +Z: a board, two rails, and a spanner, a hammer, a driver and pliers hung from them.
module.exports = across => ({
  about: "a tool rack: a board with a spanner, a hammer, a driver and pliers on two rails", particle: "andesite",
  build(m, P) {
    const box = (mat, x, y, z, w, h, d, name) => across ? m.box(null, mat, [z, y, x], [d, h, w], { plain: true, name }) : m.box(null, mat, [x, y, z], [w, h, d], { plain: true, name });
    box("andesite", -7.5, 0, -6.5, 15, 1, 13, "board");
    for (const z of [-7.5, 6.5]) box("iron", -8, 0, z, 16, 1.5, 1, "edge");
    box("brass", -7, 1, 4.5, 14, 1, 1, "top rail");
    // a spanner: a long shaft, an open jaw at the bottom, a ring at the top
    box("iron", -6, 2, -3, 1, 0.75, 8.5, "shaft"); box("iron", -6.75, 2, -4, 2.5, 0.75, 1, "jaw's root");
    for (const x of [-6.75, -4.75]) box("iron", x, 2, -5.5, 0.5, 0.75, 1.5, "jaw");
    box("iron", -6.5, 2, 5.5, 2, 0.75, 0.75, "ring");
    // a hammer: a wooden shaft, a head across it
    box("tan", -2, 2, -5, 1, 1, 8.5, "haft"); box("iron", -3.25, 1.75, 3.25, 3.5, 1.5, 2, "head");
    // a driver: a copper grip and a thin blade
    box("copper", 1.75, 1.75, 0.75, 1.5, 1.5, 4.5, "grip"); box("iron", 2.25, 2.25, -4, 0.5, 0.5, 5, "blade");
    // pliers: two handles and a nose
    for (const x of [4.5, 6]) box("copper", x, 2, -4.5, 0.75, 0.75, 6, "handle");
    box("iron", 4.75, 2, 1.5, 1.75, 0.75, 1.5, "joint"); box("iron", 5.1, 2, 3, 1, 0.75, 2.5, "nose");
  },
});
