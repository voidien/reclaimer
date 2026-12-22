// The Hull Platings: plates with notched corners, standing on edge and facing the front, braced from behind.
/** One plate with its corners notched: two slabs crossed. w, h, d its size, cut: how much each corner loses. */
exports.plate = (m, mat, [x, y, z], w, h, d, cut, name, opt = {}) => {
  m.c(null, mat, [x, y, z], [w, h - 2 * cut, d], { ...opt, name });
  m.c(null, mat, [x, y, z], [w - 2 * cut, h, d + 0.1], { ...opt, name: name + " tall" });
};
/** The back of a brass-edged plate: dark metal inside the rim, so brass stays a trim. */
exports.back = c => c.bevel(1, 1, c.w - 2, c.h - 2, "iron:4", true);
/** The brace: a foot and two struts up the back of a plate whose back is at z. */
exports.brace = (m, w, h, z) => {
  m.c(null, "iron", [0, 0.25, 0.1 + z / 2], [w * 0.75, 0.5, 2.4 + z], { name: "foot" });
  m.c(null, "iron", [w * 0.22, h * 0.38, z + 0.5], [0.5, h * 0.64, 0.5], { name: "strut", mirror: true, rot: [-14, 0, 0], plain: true });
  m.c(null, "copper", [0, h * 0.46, z + 0.3], [w * 0.62, 0.4, 0.6], { name: "tie bar" });
};
