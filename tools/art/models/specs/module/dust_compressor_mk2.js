module.exports = require("./_compressor.js")("dust_compressor_mk2", {
  about: "Dust Compressor Mk II: a heavier tank with two brass bands and a pressure gauge",
  r: 1.55, h: 2.3, tank: "andesite", bands: [[0.17, "brass", 0.4], [0.83, "brass", 0.4]], ram: 0.9,
  extra(m, P, { y0, h, r }) {
    m.c(null, "iron", [0, y0 + h / 2, -r - 0.05], [1.75, 1.75, 0.5], { name: "gauge", plain: true, paint: { front: [P.pixels(0, 0, [".LLLLb.", "LgkkkrB", "LkkkakB", "LkkkakB", "bkkakkB", "bkkmkkB", ".BBBBB."], { L: "brass:5", b: "brass:3", B: "brass:2", k: "iron:0", a: "amber:3", m: "metallic:4", g: "metallic:3", r: "red:2" })] } });
  },
});
