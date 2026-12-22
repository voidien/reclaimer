module.exports = require("./_compressor.js")("dust_compressor_mk3", {
  about: "Dust Compressor Mk III: a dense dark tank in three brass bands under a heavy press, one upright sight glass lit in front",
  r: 1.75, h: 2.9, tank: "iron", tier: 3, bands: [0.12, 0.5, 0.88].map(at => [at, "brass", 0.4]), ram: 1.1,
  extra(m, P, { y0, h, top, x, r }) {
    for (const s of [1, -1]) m.c(null, "brass", [s * x, y0 + h * 0.5, 0], [0.6, 0.75, 0.8], { name: "tie" + s });
    m.c("dust_compressor_mk3_press", "iron", [0, top + 1.4, 0], [1.4, 0.4, 1.2], { name: "head" });
    m.c(null, "iron", [0, y0 + h / 2, -r - 0.1], [1.0, 2.25, 0.5], { name: "gauge", plain: true, paint: { front: [P.fill("iron:1"), P.gauge(1, 1, 2, 7, 0.6)] } });
  },
});
