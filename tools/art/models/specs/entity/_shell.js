// Shared by the railgun's things: a square shell with cut corners lying along z, and the copper driving band round it.
/** A box w by w by len (along z) with its long edges cut by c. */
exports.shell = (m, bone, mat, mid, w, c, len, opt = {}) => {
  const n = opt.name || "shell", d = (w - c) * Math.SQRT2;
  m.c(bone, mat, mid, [w, w - 2 * c, len], { ...opt, name: n + ".wide" });
  m.c(bone, mat, mid, [w - 2 * c, w, len + 0.06], { ...opt, name: n + ".tall" });
  [45, -45].forEach((a, i) => m.c(bone, mat, mid, [d, c * Math.SQRT2 + 0.05, len - 0.06 - i * 0.06], { ...opt, rot: [0, 0, a], name: n + ".cut" + i }));
};
/** A driving band: soft copper, proud of a shell of width w by 0.45 all round. */
exports.band = (m, bone, mid, w, c, len = 1.6, opt = {}) => exports.shell(m, bone, "copper", mid, w + 0.9, c + 0.25, len, { name: "band", ...opt });
