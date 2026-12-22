// Shared by the lot "tools-drives": a cone of flat plates, and pieces set round an axis. Everything looks to the front (-Z).
/** n plates round `mid`: r0 at the back end to r1 at the front end, len along z, w wide, t thick. each(i): changes for plate i, or null to leave it out. */
exports.cone = (m, bone, mat, mid, r0, r1, len, w, t, { n = 8, from = 0, each, ...opt } = {}) => {
  const tilt = Math.atan2(r1 - r0, len) * 180 / Math.PI, L = Math.hypot(len, r1 - r0), r = (r0 + r1) / 2;
  for (let i = 0; i < n; i++) {
    const a = from + i * 360 / n, q = a * Math.PI / 180, e = each ? each(i) : {}; if (!e) continue;
    const { mat: em, dr = 0, dt = 0, dl = 0, dz = 0, ...eo } = e;
    m.c(bone, em || mat, [mid[0] - Math.sin(q) * (r + dr), mid[1] + Math.cos(q) * (r + dr), mid[2] + dz], [w - (i % 2 ? 0.06 : 0), t, L + dl], { ...opt, ...eo, name: (opt.name || "plate") + "." + i, rot: [tilt + dt, 0, a] });
  }
};
/** A fire deep in a throat: two squares set crosswise, bright in the middle. s: side. */
exports.fire = (m, bone, mat, mid, s) => {
  const paint = { front: c => { c.rect(0, 0, c.w, c.h, mat + ":2"); c.rect(1, 1, c.w - 2, c.h - 2, mat + ":3"); if (c.w > 4) c.rect(2, 2, c.w - 4, c.h - 4, mat + ":5"); } };
  m.c(bone, mat, mid, [s, s, 0.4], { name: "fire", paint });
  m.c(bone, mat, [mid[0], mid[1], mid[2] + 0.06], [s, s, 0.4], { name: "fire turned", rot: [0, 0, 45], paint });
};
/** One piece at distance r from `mid`, straight out at angle a (0 up, 90 to the model's left): size is [across, outward, along z]. */
exports.spoke = (m, bone, mat, mid, a, r, size, opt = {}) => {
  const q = a * Math.PI / 180;
  m.c(bone, mat, [mid[0] - Math.sin(q) * r, mid[1] + Math.cos(q) * r, mid[2]], size, { ...opt, rot: [0, 0, a] });
};
