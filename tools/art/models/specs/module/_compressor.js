// The three Dust Compressors: a round tank of dust under a screw press; the crosshead and its ram go up and down between two posts.
// r: the tank's radius, h: its height, tank: its metal, bands: [height share, material, thickness] each.
module.exports = (id, { r, h, tank, bands, about, tier = 2, ram = 0.8, extra }) => ({
  about, tier,
  build(m, P) {
    const y0 = 0.45, top = y0 + h, x = r + 0.3;
    m.c(null, "iron", [0, y0 / 2, 0], [2 * r + 1.1, y0, 2 * r + 0.2], { name: "foot" });
    m.drum(null, tank, [0, y0 + h / 2, 0], r, h, "y", { name: "tank" });
    bands.forEach(([at, mat, t, paint], i) => m.drum(null, mat, [0, y0 + h * at, 0], r + 0.13, t, "y", { name: "band" + i, paint }));
    m.c(null, "iron", [0, top + 0.15, 0], [r * 1.35, 0.5, r * 1.35], { name: "neck" });
    m.c(null, "iron", [x, y0 + (h + 1.45) / 2, 0], [0.4, h + 1.45, 0.5], { name: "post", mirror: true, plain: true });
    m.bone(id + "_press", id + "_mount", [0, top + 0.95, 0]);
    m.c(id + "_press", "copper", [0, top + 0.6, 0], [ram, 1.0, ram], { name: "ram", paint: { sides: [P.coil(2)] } });
    m.c(id + "_press", "brass", [0, top + 1.05, 0], [2 * x + 0.8, 0.45, 0.95], { name: "crosshead" });
    if (extra) extra(m, P, { y0, top, r, h, x });
  },
  anim: { idle: { length: 4, bones: { [id + "_press"]: { move: { 0: [0, 0, 0], 1.5: [0, -0.3, 0], 2: [0, -0.3, 0], 4: [0, 0, 0] }, ease: "easeInOutSine" } } } },
});
