// The owner's pick of 2026-12-25 (n1225w-press-look): one block, no shaft, four things on its bed at once under one ram that cyan light drives. Posts at the
// corners, its bed seen from every side.
// Lit while it works, dark while it waits: the same cubes, only the lights change.
module.exports = lit => (m, P) => {
  const hull = "andesite", dark = "iron";
  const box = (mat, a, s, name, opts = {}) => m.box(null, mat, a, s, { plain: true, name, ...opts });
  const eye = lit ? "cyan" : "glass", look = lit ? {} : { paint: { all: P.fill("glass:3") } };
  const lamp = (a, s, name) => box(eye, a, s, name, look);
  // foot: a dark skirt, grey panels, a line of light, the brass edge of the bed
  box(dark, [-7.5, 0, -7.5], [15, 1, 15], "skirt");
  box(hull, [-8, 1, -8], [16, 3, 16], "foot", { paint: { sides: [P.seam("v", 3), P.seam("v", 12)] } });
  for (const s of [-1, 1]) lamp([-4, 2.1, s > 0 ? 7.9 : -8.2], [8, 0.8, 0.3], "foot light");
  box("brass", [-6.5, 4, -6.5], [13, 0.5, 13], "bed edge");
  box(dark, [-6, 4.05, -6], [12, 0.8, 12], "bed");
  for (const x of [-3, 3]) for (const z of [-3, 3]) lamp([x - 1.75, 4.6, z - 1.75], [3.5, 0.45, 3.5], "pad");
  // head
  box(hull, [-8, 12, -8], [16, 3, 16], "head", { paint: { sides: [P.seam("v", 3), P.seam("v", 12)] } });
  box(dark, [-6.5, 15, -6.5], [13, 1, 13], "cap", { paint: { top: P.grille({ u: 2, v: 2, w: 9, h: 9 }) } });
  for (const s of [-1, 1]) for (const x of [-6.4, 5.4]) box("brass", [x, 12.9, s > 0 ? 7.9 : -8.2], [1, 1.2, 0.3], "clasp");
  for (const x of [-7.5, 5.5]) for (const z of [-7.5, 5.5]) box(dark, [x, 4, z], [2, 8, 2], "post");
  for (const x of [-1, 1]) for (const z of [-1, 1]) m.c(null, eye, [x * 5.35, 8, z * 5.35], [0.5, 7.6, 0.5], { plain: true, ...look, name: "post light" });
  // the ram: a piece the game moves (PoweredPressRenderer), 3 down at most; its rod runs up inside the head, so it never comes off it
  m.part("ram");
  m.c("ram", "brass", [0, 12.6, 0], [2.6, 5.6, 2.6], { plain: true, name: "ram rod" });
  m.c("ram", hull, [0, 9.8, 0], [10.4, 1, 10.4], { plain: true, name: "ram plate" });
  m.c("ram", dark, [0, 9, 0], [9.6, 0.8, 9.6], { plain: true, name: "ram face" });
  for (const x of [-3, 3]) for (const z of [-3, 3]) m.c("ram", eye, [x, 8.5, z], [2.6, 0.4, 2.6], { plain: true, ...look, name: "ram pad" });
};
