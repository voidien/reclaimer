// The Relay, dark or lit: the same cubes, only the lamps change. A deep-space mast two blocks tall: a big dish that hears, a small one that sends on.
module.exports = lit => (m, P) => {
  const eye = lit ? "cyan" : "glass", look = lit ? undefined : { all: P.fill("glass:3") };
  const c = (name, mat, mid, size, paint, rot) => m.c(null, mat, mid, size, { name, plain: true, ...(paint && { paint }), ...(rot && { rot }) });
  const lamp = (name, mid, size) => c(name, eye, mid, size, look), all = col => ({ all: P.fill(col) });
  // foot: a low drum with a power socket on each side, four short struts up to the boom
  m.drum(null, "andesite", [0, 0.98, 0], 4.1, 1.7, "y", { name: "foot", plain: true });
  for (const [x, z] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) {
    c("socket", "brass", [4.2 * x, 1.47, 4.2 * z], [x ? 1 : 3, 2.6, x ? 3 : 1], { sides: P.pixels(1, 1, ["o"], { o: "iron:0" }) });
    c("strut", "andesite", [1.9 * x, 3.7, 1.9 * z], [x ? 0.6 : 0.8, 5, x ? 0.8 : 0.6], all("andesite:4"), [-22.5 * z, 0, 22.5 * x]);
  }
  c("step", "iron", [0, 2.4, 0], [3, 1.4, 3]);
  // the boom: four thin rods from the foot to the head, a diagonal through each bay, a brass collar between bays
  const h = 1, lo = 2.8, hi = 28.4, n = 5, bay = (hi - lo) / n;
  for (const x of [-h, h]) for (const z of [-h, h]) c("rod", "andesite", [x, (lo + hi) / 2, z], [0.55, hi - lo, 0.55], all("andesite:4"));
  for (let i = 0; i < n; i++) {
    const y = lo + (i + 0.5) * bay, s = i % 2 ? -22.5 : 22.5;
    c("brace", "iron", [0, y, 0], [0.5, 5.1, 0.5], all("iron:5"), [0, 0, s]); c("brace", "iron", [0, y, 0], [0.45, 5.1, 0.45], all("iron:5"), [-s, 0, 0]);
    if (i) c("collar", "brass", [0, lo + i * bay, 0], [2.9, 0.6, 2.9]);
  }
  // the great dish looks ahead: a dark heart, a shell of two steps, a brass lip, its feed on a stalk
  const Y = 22.2;
  c("yoke", "iron", [0, Y, -1.4], [2.4, 2.4, 1.6]);
  m.drum(null, "andesite", [0, Y, -2.5], 3.3, 0.8, "z", { name: "dish", paint: { front: P.fill("andesite:2"), back: P.fill("iron:4") } });
  m.ring(null, [0, Y, -3.2], 4, 0.9, 1.8, "z", "andesite", { name: "dish shell", plain: true, paint: all("andesite:4") });
  m.ring(null, [0, Y, -3.9], 5.2, 0.9, 0.8, "z", "brass", { name: "dish lip", plain: true });
  c("hub", "iron", [0, Y, -3], [2, 2, 0.8]); c("feed stalk", "brass", [0, Y, -5], [0.7, 0.7, 4]);
  c("feed cap", "iron", [0, Y, -6.5], [1.9, 1.9, 0.6]); lamp("feed", [0, Y, -7.2], [1.3, 1.3, 0.9]);
  // behind it the electronics: a brass box with a dark cooling plate
  c("electronics", "brass", [0, Y, 2.6], [3.6, 5.4, 2.6], { back: P.grille({ u: 1, v: 1, w: 2, h: 3 }) }); c("cooler", "iron", [0, Y, 4.3], [2.6, 3.8, 0.9]);
  // the small dish looks back, a bay lower
  const y = 13;
  c("bracket", "iron", [0, y, 1.8], [1.4, 1.4, 1.6]); m.drum(null, "copper", [0, y, 2.8], 2.3, 0.7, "z", { name: "small dish", paint: { back: P.fill("copper:1") } });
  m.ring(null, [0, y, 3.4], 2.6, 0.9, 0.8, "z", "copper", { name: "small lip", plain: true }); lamp("small feed", [0, y, 3.8], [1.2, 1.2, 1.4]);
  // the head: a lamp under a dark cap, a needle each side
  c("top plate", "brass", [0, 28.3, 0], [3, 0.8, 3]); lamp("beacon", [0, 29.6, 0], [1.6, 2, 1.6]); c("cap", "iron", [0, 30.8, 0], [2.2, 0.5, 2.2]);
  for (const s of [-1, 1]) c("needle", "andesite", [1.9 * s, 28.4, 0], [0.4, 7, 0.4], all("andesite:4"));
  c("needle bar", "brass", [0, 26, 0], [4.6, 0.7, 0.8]);
};
