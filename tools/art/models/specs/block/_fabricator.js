// The Fabricator, whole (fabricator.js) or with its rail and head as parts for a renderer (fabricator_open.js).
module.exports = apart => (m, P) => {
  const door = [P.panel(3, 1, 9, 3, "iron", true), P.pixels(5, 1, ["bbbbb", "ddddd"], { b: "brass:4", d: "iron:0" })];
  m.box(null, "andesite", [-7.5, 0.05, -7.5], [15, 4.95, 15], { name: "cabinet", plain: true, paint: { sides: door } });
  for (const x of [-1, 1]) for (const z of [-1, 1]) {
    m.c(null, "brass", [7 * x, 2.5, 7 * z], [2, 5, 2], { name: "corner", plain: true });
    m.c(null, "andesite", [6.9 * x, 10.2, 6.9 * z], [1.8, 8, 1.8], { name: "post", plain: true });
    m.c(null, "brass", [6.8 * x, 15, 6.8 * z], [2.4, 2, 2.4], { name: "frame corner", plain: true });
  }
  const slots = c => { for (let v = 1; v < 15; v++) for (let u = 1; u < 15; u++) if (v % 3 === 1) c.set(u, v, "iron:1"); else if (v % 3 === 2) c.add(u, v, 1); };
  m.box(null, "iron", [-8, 5, -8], [16, 1.4, 16], { name: "bed", plain: true, paint: { top: slots } });
  for (const s of [-1, 1]) {
    m.c(null, "iron", [0, 15.1, 6.9 * s], [11.4, 1.4, 1.5], { name: "beam x", plain: true });
    m.c(null, "iron", [6.9 * s, 15.1, 0], [1.5, 1.4, 11.4], { name: "beam z", plain: true });
  }
  // the work: a blank, brass laid on two thirds of it
  m.box(null, "andesite", [-5, 6.4, -4], [10, 0.6, 8], { name: "blank", plain: true });
  m.box(null, "brass", [-4.5, 7, -3.5], [6, 0.8, 7], { name: "laid", plain: true, paint: { top: P.pixels(1, 1, ["pp.p", "pp.p", "....", "pp..", "pp.p"], { p: "iron:1" }) } });
  m.box(null, "brass", [1.5, 7, -3.5], [1, 0.75, 3], { name: "laid row", plain: true });
  // rail and head
  const G = apart ? m.part("gantry") : null, H = apart ? m.part("head") : null;
  for (const z of [-1.9, 1.9]) m.c(G, "copper", [0, 14.9, z], [12.4, 1.1, 1.1], { name: "rail", plain: true });
  m.c(H, "iron", [2, 14.3, 0], [4.4, 2.6, 5.8], { name: "carriage", plain: true, paint: { sides: P.band(0, 1, "brass") } });
  m.c(H, "andesite", [2, 11.8, 0], [4, 3, 4], { name: "head", plain: true });
  for (const [a, b] of [[4.5, 2], [2, 4.5]]) m.c(H, "cyan", [2, 11.7, 0], [a, 1.4, b], { name: "eye", paint: { sides: P.fill("cyan:3") } });
  m.c(H, "brass", [2, 9.7, 0], [2.8, 1.4, 2.8], { name: "press", plain: true });
  m.c(H, "copper", [2, 8.5, 0], [1.4, 1.4, 1.4], { name: "nozzle", plain: true });
};
