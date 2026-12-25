// A crew locker against a wall, a block high: two narrow doors with louvres, a handle each and a name card. One on another makes a tall one.
module.exports = {
  about: "a crew locker: two narrow doors with louvres, handles and name cards", particle: "andesite",
  build(m, P) {
    m.box(null, "iron", [-8, 0, -1], [16, 16, 9], { plain: true, name: "case" });
    for (const x of [-7.5, 0.25]) {
      m.box(null, "andesite", [x, 0.75, -2], [7.25, 14.5, 1.05], { paint: { front: [P.grille({ u: 2, v: 2, w: 3, h: 3 }), P.grille({ u: 2, v: 10, w: 3, h: 3 })] }, name: "door" });
      m.box(null, "tan", [x + 2, 9.5, -2.25], [3.25, 1.25, 0.3], { plain: true, name: "card" });
    }
    for (const x of [-1.75, 0.75]) m.box(null, "brass", [x, 5, -2.75], [1, 3, 0.8], { plain: true, name: "handle" });
  },
};
