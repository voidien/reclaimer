// One block of an antenna mast, and its end: a square lattice of four corner tubes with cross braces, one collar to a block.
module.exports = tip => ({
  about: tip ? "the top of an antenna mast: a ball, two cross arms and a whip" : "one length of an antenna mast: four tubes, braced",
  particle: "andesite",
  build(m, P) {
    const h = tip ? 7 : 16;
    m.box(null, "brass", [-3, 0, -3], [6, 1.5, 6], { name: "collar" });
    m.box(null, "andesite", [-2.5, 1.5, -2.5], [1, h - 1.5, 1], { mirror: true, plain: true, name: "front tube" });
    m.box(null, "andesite", [-2.5, 1.5, 1.5], [1, h - 1.5, 1], { mirror: true, plain: true, name: "back tube" });
    for (const y of tip ? [4] : [5, 10]) {
      m.box(null, "iron", [-1.5, y, -2.3], [3, 0.7, 0.6], { plain: true, name: "front brace" });
      m.box(null, "iron", [-1.5, y, 1.7], [3, 0.7, 0.6], { plain: true, name: "back brace" });
      m.box(null, "iron", [-2.3, y + 1.5, -1.5], [0.6, 0.7, 3], { mirror: true, plain: true, name: "side brace" });
    }
    m.box(null, "copper", [-0.5, 1.5, -0.5], [1, h - 1.5, 1], { plain: true, name: "cable" });
    if (!tip) return;
    m.box(null, "brass", [-3, 7, -3], [6, 1, 6], { name: "cap" });
    m.box(null, "iron", [-0.5, 8, -0.5], [1, 7, 1], { plain: true, name: "whip" });
    m.box(null, "andesite", [-6, 9.5, -0.4], [12, 0.8, 0.8], { plain: true, name: "low arm" });
    m.box(null, "andesite", [-4, 12, -0.45], [8, 0.8, 0.9], { plain: true, name: "high arm" });
    m.box(null, "brass", [-6.6, 9.2, -0.7], [1.4, 1.4, 1.4], { mirror: true, plain: true, name: "low arm's end" });
    m.box(null, "brass", [-1, 14.5, -1], [2, 1.5, 2], { plain: true, name: "ball" });
  },
});
