// The owner's pick of 2026-12-25 (n1226c-recycler-*): grey and open like the Powered Press, with two rollers you can see turning. The press's foot, posts and
// lamps (_powered_press.js); a rim with a hole in it for a head, so what goes in is seen from above too, and a tray of light under the rollers.
// Lit while it works, dark while it waits: the same cubes, only the lights change.
module.exports = lit => (m, P) => {
  const hull = "andesite", dark = "iron";
  const box = (mat, a, s, name, opts = {}) => m.box(null, mat, a, s, { plain: true, name, ...opts });
  const eye = lit ? "cyan" : "glass", look = lit ? {} : { paint: { all: P.fill("glass:3") } };
  const lamp = (a, s, name) => box(eye, a, s, name, look);
  // foot: as the press's, with a tray for the dust in place of its bed
  box(dark, [-7.5, 0, -7.5], [15, 1, 15], "skirt");
  box(hull, [-8, 1, -8], [16, 2, 16], "foot", { paint: { sides: [P.seam("v", 3), P.seam("v", 12)] } });
  for (const s of [-1, 1]) lamp([-4, 1.6, s > 0 ? 7.9 : -8.2], [8, 0.8, 0.3], "foot light");
  box("brass", [-6.5, 3, -6.5], [13, 0.5, 13], "tray edge");
  box(dark, [-6, 3.05, -6], [12, 0.7, 12], "tray");
  lamp([-5, 3.5, -4.5], [10, 0.45, 9], "tray light");
  // rim: four beams round the hole
  for (const s of [-1, 1]) {
    box(hull, [-8, 13.6, s > 0 ? 6 : -8], [16, 2, 2], "rim", { paint: { [s > 0 ? "back" : "front"]: [P.seam("v", 3), P.seam("v", 12)] } });
    box(hull, [s > 0 ? 6 : -8, 13.6, -6], [2, 2, 12], "rim side");
    box(dark, [-7.5, 15.55, s > 0 ? 6.4 : -7.5], [15, 0.45, 1.1], "lip");
    box(dark, [s > 0 ? 6.4 : -7.5, 15.55, -6.4], [1.1, 0.45, 12.8], "lip side");
    for (const x of [-6.4, 5.4]) box("brass", [x, 14, s > 0 ? 7.9 : -8.2], [1, 1.2, 0.3], "clasp");
    // what the rollers hang in: a bar from post to post, a brass bearing at each axle
    box(dark, [s > 0 ? 6 : -7, 7.6, -5.5], [1, 1.8, 11], "bearing bar");
    for (const z of [-1, 1]) m.c(null, "brass", [s * 7.05, 8.5, z * 2.3], [0.5, 2.2, 2.2], { plain: true, name: "bearing" });
  }
  for (const x of [-7.5, 5.5]) for (const z of [-7.5, 5.5]) box(dark, [x, 3, z], [2, 10.6, 2], "post");
  for (const x of [-1, 1]) for (const z of [-1, 1]) m.c(null, eye, [x * 5.35, 8.4, z * 5.35], [0.5, 10.5, 0.5], { plain: true, ...look, name: "post light" });
  // the rollers: pieces the game turns (RecyclerRenderer) about their axles, 8.5 up and 2.3 from the middle; the teeth of one run in the gaps of the other.
  // They have no lights, so the waiting model has none of its own
  if (!lit) return;
  const roller = (part, z, rows) => {
    m.part(part);
    m.c(part, "brass", [0, 8.5, z], [12.4, 0.9, 0.9], { plain: true, name: "axle" });
    m.drum(part, hull, [0, 8.5, z], 1.6, 11.4, "x", { plain: true, name: "drum" });
    for (const x of rows) for (const turn of [0, 45, -45, 90]) {
      const long = turn === 90 ? [1.3, 1, 5.2] : [1.3, 5.2, 1];
      m.c(part, dark, [x, 8.5, z], long, { plain: true, name: "teeth", rot: [turn === 90 ? 0 : turn, 0, 0], grow: Math.abs(turn) === 45 ? -0.03 : 0 });
    }
  };
  roller("front_roller", -2.3, [-4.6, -1.5, 1.6]);
  roller("back_roller", 2.3, [-3.05, 0.05, 3.15]);
};
