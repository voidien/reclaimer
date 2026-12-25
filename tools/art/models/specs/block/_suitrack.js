// A space suit hung on its rack, two blocks tall: boots, legs and a hose below, the torso, arms and helmet above. Its back to a wall.
// The suit of each half is a piece of its own (_suit), drawn by the game only while a set hangs there; the item is the rack with its suit.
module.exports = part => ({
  about: { lower: "the lower half of a suit rack: a grating, brackets and a hose; its suit piece: boots and white legs", upper: "the upper half: a hanger rail and a hook; its suit piece: a torso with a chest pack, arms, a helmet with a dark visor", whole: "a suit rack, both halves, as its item shows it" }[part],
  particle: "andesite",
  json: part === "whole" ? { display: {
    gui: { rotation: [30, 225, 0], translation: [0, -3.4, 0], scale: [0.42, 0.42, 0.42] }, ground: { translation: [0, 1, 0], scale: [0.2, 0.2, 0.2] },
    fixed: { translation: [0, -4, 0], scale: [0.45, 0.45, 0.45] }, thirdperson_righthand: { rotation: [75, 45, 0], translation: [0, 1, 0], scale: [0.28, 0.28, 0.28] },
    firstperson_righthand: { rotation: [0, 45, 0], translation: [0, 0, 0], scale: [0.28, 0.28, 0.28] }, firstperson_lefthand: { rotation: [0, 225, 0], translation: [0, 0, 0], scale: [0.28, 0.28, 0.28] },
  } } : undefined,
  build(m, P) {
    const suit = part === "whole" ? null : "suit";
    if (suit) m.part(suit);
    m.mat("suit", { ramp: ["#8A8E90", "#A6AAAA", "#C0C4C2", "#D4D7D4", "#E6E8E4", "#F6F7F4"], b: 3, metal: 0 });
    m.mat("trim", { ramp: ["#7A2A10", "#A8441A", "#D06424", "#E8843A", "#F8A860", "#FFE6B0"], b: 3, metal: 0 });
    m.mat("visor", { ramp: ["#0A0C14", "#12161F", "#1C2430", "#2C3A4C", "#5C7694", "#C6ECF6"], b: 2, metal: 0 });
    const lower = (y, whole) => {
      m.box(null, "andesite", [-8, y, 6], [16, 16, 2], { paint: { front: [P.seam("h", 0.5)] }, name: "back plate" });
      m.box(null, "iron", [-7.95, y + 0.05, -4], [15.9, 1, 10.1], { plain: true, paint: { top: P.grille({ u: 1, v: 1, w: 14, h: 8 }) }, name: "grating" });
      for (const s of [-1, 1]) {
        m.c(suit, "suit", [s * 2.6, y + 2, 0.6], [3.6, 2.2, 6], { plain: true, name: "boot" });
        m.c(suit, "trim", [s * 2.6, y + 3.5, 1.8], [3.9, 1, 3.9], { plain: true, name: "cuff" });
        m.c(suit, "suit", [s * 2.6, y + 9.9, 1.8], [3.5, whole ? 12.4 : 12.2, 3.5], { plain: true, paint: { front: [c => { for (let u = 0; u < c.w; u++) { c.add(u, 5, -2); c.add(u, 6, -1); } }] }, name: "leg" });
        m.c(suit, "trim", [s * 2.6, y + 9.6, 0], [2.2, 2.4, 0.6], { plain: true, name: "knee pad" });
        m.c(null, "iron", [s * 2.6, y + 8, 4.8], [1, 1, 3], { plain: true, name: "bracket" });
      }
      m.pipe(null, "copper", [[7, y + 0.8, 5], [7, y + 6, 5], [5.4, y + 6, 5], [5.4, y + 15.5, 5]], 0.9, { name: "hose" });
    };
    const upper = y => {
      m.box(null, "andesite", [-8, y, 6], [16, 16, 2], { paint: { front: [P.seam("h", 0.4)] }, name: "back plate" });
      m.box(null, "brass", [-7.95, y + 14.9, 4.6], [15.9, 1, 1.6], { plain: true, name: "hanger rail" });
      m.c(suit, "suit", [0, y + 0.8, 1.8], [8.6, 1.7, 4.4], { plain: true, name: "hips" });
      m.c(suit, "trim", [0, y + 1.9, 1.8], [9, 0.8, 4.8], { plain: true, name: "belt" });
      m.c(suit, "suit", [0, y + 5.2, 1.8], [8.4, 6.4, 4.6], { plain: true, name: "torso" });
      m.c(suit, "iron", [0, y + 5.2, -0.9], [4.6, 3.2, 1.4], { plain: true, paint: { front: [P.pixels(0, 0, ["rg.w", "....", "bbbb"], { r: "red:3", g: "green:3", w: "metallic:4", b: "brass:4" })] }, name: "chest pack" });
      m.c(suit, "iron", [0, y + 5.4, 5.1], [5, 5, 2.4], { plain: true, name: "life support" });
      for (const s of [-1, 1]) {
        m.c(suit, "trim", [s * 4.9, y + 7.2, 1.8], [1.6, 2.6, 3.8], { plain: true, name: "shoulder" });
        m.c(suit, "suit", [s * 6, y + 4.4, 1.8], [2.4, 7.2, 3], { plain: true, name: "arm" });
        m.c(suit, "trim", [s * 6, y + 1.4, 1.8], [2.7, 0.9, 3.3], { plain: true, name: "wrist ring" });
        m.c(suit, "iron", [s * 6, y + 0.45, 1.7], [2, 1.1, 2.6], { plain: true, name: "glove" });
      }
      m.c(suit, "brass", [0, y + 8.6, 1.8], [5.6, 0.8, 4.8], { plain: true, name: "neck ring" });
      m.c(suit, "suit", [0, y + 11.6, 1.8], [6.4, 5.6, 6], { plain: true, name: "helmet" });
      m.c(suit, "suit", [0, y + 14.5, 1.8], [4.8, 0.7, 4.6], { plain: true, name: "crown" });
      m.c(suit, "visor", [0, y + 11.6, -1.3], [5, 3.6, 0.7], { plain: true, paint: { front: c => { c.add(1, 0, 3); c.add(2, 0, 2); c.add(0, 1, 2); } }, name: "visor" });
      m.c(suit, "trim", [0, y + 13.8, -1.35], [5.4, 0.7, 0.8], { plain: true, name: "brow" });
      m.c(null, "iron", [0, y + 12.4, 5.3], [1.4, 1.4, 1.6], { plain: true, name: "hook" });
    };
    if (part !== "upper") lower(0, part === "whole");
    if (part !== "lower") upper(part === "whole" ? 16 : 0);
  },
});
