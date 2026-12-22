// What the Mk III and Mk IV cores share: gears stacked on one axle that looks to the front, the eye in the middle. After core_mk1 and core_mk2.
/** Eight teeth: four bars through the middle (x, y, z), `len` from tip to tip, w wide, d deep, the first at `turn` degrees. */
exports.teeth = (m, bone, mat, [x, y, z], len, w, d, turn, name, paint) => { for (let i = 0; i < 4; i++) m.c(bone, mat, [x, y, z], [w, len, d + i * 0.05], { rot: [0, 0, turn + i * 45], name: `${name}.t${i}`, paint, plain: true }); };
