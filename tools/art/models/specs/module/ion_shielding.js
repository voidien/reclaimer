// Utility. Holds a weak link through an ion storm: a coil caged in brass, strapped to earth in copper.
module.exports = {
  about: "a tall thin brass cage round a fat copper coil, thin lines of cyan between its turns, a copper earth strap down one side",
  tier: 2,
  build(m, P) {
    m.c(null, "iron", [0, 0.25, 0], [3.0, 0.5, 3.0], { name: "foot" });
    for (const [x, z, n] of [[1, 1, "a"], [-1, 1, "b"], [1, -1, "c"], [-1, -1, "d"]]) m.c(null, "brass", [x * 1.15, 2.1, z * 1.15], [0.32, 3.4, 0.32], { name: "bar " + n });
    m.c(null, "iron", [0, 3.85, 0], [2.8, 0.4, 2.8], { name: "cap" });
    m.c(null, "brass", [0, 4.15, 0], [1.2, 0.3, 1.2], { name: "crown" });
    m.c(null, "iron", [0, 2.1, 0], [0.5, 3.4, 0.5], { name: "spindle" });
    for (const s of [1, -1]) { m.c(null, "brass", [0, 2.1, s * 1.15], [2.3, 0.28, 0.24], { name: "hoop z" + s }); m.c(null, "brass", [s * 1.15, 2.1, 0], [0.24, 0.28, 2.3], { name: "hoop x" + s }); }
    // the coil: three fat copper turns, and pressed between them two thin bright discs
    for (let i = 0; i < 3; i++) m.drum(null, "copper", [0, 1.12 + i * 0.98, 0], 0.98, 0.68, "y", { name: "turn " + i, plain: true });
    for (const y of [1.61, 2.59]) m.drum(null, "cyan", [0, y, 0], 0.9, 0.3, "y", { name: "line " + y, paint: { sides: P.fill("cyan:3"), ends: P.fill("iron:1") } });
    m.pipe(null, "copper", [[0.9, 4.15, 0], [1.75, 4.15, 0], [1.75, 0.3, 0]], 0.4, { name: "earth strap" });
    m.c(null, "copper", [1.7, 0.42, 0], [0.7, 0.4, 0.9], { name: "earth lug" });
  },
};
