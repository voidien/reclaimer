// What the four Solar Cores share: a sail of dark cells in a metal frame, and the small hot heart it feeds.
/** The cells' own metal: deep blue glass, light where the sun lies on it. */
exports.cells = m => m.mat("cell", { ramp: ["#0B1424", "#12233D", "#1B365C", "#28507F", "#3F76A8", "#7FB4D6"], b: 2 });
const grid = c => { for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) c.set(u, v, u % 3 === 2 || v % 3 === 2 ? "cell:0" : (u + v) % 7 === 0 ? "cell:4" : (u * 2 + v) % 5 === 0 ? "cell:3" : "cell:2"); };
/** One sail, its cells to the front, w by h, middle at [x, y, z]; opt.rot leans it. */
exports.sail = (m, bone, frame, [x, y, z], w, h, name, opt = {}) => {
  m.c(bone, frame, [x, y, z], [w, h, 0.3], { ...opt, name: name + " frame", plain: true, about: opt.about || [x, y, z] });
  m.c(bone, "cell", [x, y, z - 0.12], [w - 0.5, h - 0.5, 0.3], { ...opt, name: name + " cells", plain: true, paint: { front: grid }, about: opt.about || [x, y, z] });
};
/** The heart: a case, a rim, and the light. r: its half width. */
exports.heart = (m, P, [x, y, z], r, rim, light = "hot") => {
  m.drum(null, "iron", [x, y, z + 0.35], r, 0.8, "z", { name: "heart case" });
  m.ring(null, [x, y, z - 0.1], r, 0.3, 0.4, "z", rim, { name: "heart rim" });
  m.c(null, light, [x, y, z - 0.12], [r * 1.25, r * 1.25, 0.35], { name: "heart" });
};
