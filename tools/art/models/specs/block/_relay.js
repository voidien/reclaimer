// The Relay, dark or lit: the same cubes, only the beacon and the dish hearts change.
module.exports = lit => (m, P) => {
  const eye = lit ? "cyan" : "glass", look = lit ? undefined : { all: P.fill("glass:3"), top: P.fill("glass:4") };
  m.box(null, "andesite", [-5.5, 0, -5.5], [11, 3.4, 11], { name: "base", plain: true, paint: { sides: P.rivets() } });
  for (const [x, z] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) m.c(null, "brass", [5.4 * x, 1.8, 5.4 * z], [x ? 1 : 3, 3, x ? 3 : 1], { name: "socket", plain: true, paint: { sides: P.pixels(1, 1, ["o"], { o: "iron:0" }) } });
  m.box(null, "iron", [-3, 3.4, -3], [6, 1, 6], { name: "step", plain: true });
  // the lattice mast: four rods, three plates, a brace on each side of each bay
  for (const x of [-1.6, 1.6]) for (const z of [-1.6, 1.6]) m.c(null, "iron", [x, 10, z], [0.8, 12, 0.8], { name: "rod", plain: true, paint: { sides: P.fill("iron:5") } });
  for (const y of [8.2, 12.1, 15.8]) m.c(null, "iron", [0, y, 0], [4.4, 0.8, 4.4], { name: "plate", plain: true, paint: { sides: P.fill("iron:4") } });
  for (const [y, s] of [[6.3, 1], [10.1, -1], [13.9, 1]]) for (const k of [-1, 1]) {
    m.c(null, "iron", [0, y, 1.6 * k], [0.6, 4.6, 0.4], { rot: [0, 0, 45 * s * k], name: "brace", plain: true, paint: { all: P.fill("iron:5") } });
    m.c(null, "iron", [1.6 * k, y, 0], [0.4, 4.6, 0.6], { rot: [45 * s * k, 0, 0], name: "brace", plain: true, paint: { all: P.fill("iron:5") } });
  }
  // two dishes, a quarter turn apart
  const dish = (axis, s, y) => {
    const p = d => axis === "z" ? [0, y, d * s] : [d * s, y, 0], q = (a, t) => axis === "z" ? [a, a, t] : [t, a, a], f = { z: ["back", "front"], x: ["left", "right"] }[axis][s > 0 ? (axis === "z" ? 0 : 1) : (axis === "z" ? 1 : 0)];
    m.c(null, "iron", p(2.4), q(1.6, 1.6), { name: "bracket", plain: true });
    m.drum(null, "copper", p(3.4), 2.8, 0.7, axis, { name: "dish", paint: { [f]: P.fill("copper:1") } });
    m.ring(null, p(3.9), 3, 1.1, 0.9, axis, "copper", { name: "dish rim" });
    m.c(null, eye, p(4.3), q(1.5, 1.5), { name: "heart", plain: true, paint: look });
  };
  dish("z", -1, 7.6); dish("x", 1, 12.2);
  // beacon and whips
  m.c(null, "brass", [0, 16.6, 0], [2.8, 0.9, 2.8], { name: "seat", plain: true });
  m.c(null, eye, [0, 18.2, 0], [2, 2.4, 2], { name: "beacon", plain: true, paint: look });
  m.c(null, "iron", [0, 19.6, 0], [2.6, 0.6, 2.6], { name: "beacon cap", plain: true });
  for (const s of [-1, 1]) {
    m.c(null, "brass", [-4.4 * s, 4, 4.4 * s], [1.4, 1.4, 1.4], { name: "whip foot", plain: true });
    m.c(null, "andesite", [-4.4 * s, 12.5, 4.4 * s], [0.5, 16, 0.5], { name: "whip", plain: true, paint: { sides: P.fill("andesite:4") } });
  }
};
