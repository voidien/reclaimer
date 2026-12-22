// Shared by the lot "blocks-1": an eight-sided hoop about a vertical axis whose inner wall has a paint of its own, and a shaft socket.
/** y0..y1, outer radius r, wall t. inner: paint of the inner wall, outer: of the outer one, end: of the rims. at: [x, z] of its axis. */
exports.hoop = (m, mat, y0, y1, r, t, { inner, outer, end, at = [0, 0], name = "hoop" } = {}) => {
  const L = 2 * r * Math.tan(Math.PI / 8), h = y1 - y0, [ax, az] = at;
  const Q = [["left", "right", [r - t, -L / 2], [t, L]], ["front", "back", [-L / 2, r - t], [L, t]], ["right", "left", [-r, -L / 2], [t, L]], ["back", "front", [-L / 2, -r], [L, t]]];
  Q.forEach(([i, o, p, s], k) => {
    for (const odd of [0, 1]) {
      const g = odd ? 0.05 : 0, paint = {};
      if (inner) paint[i] = inner; if (outer) paint[o] = outer; if (end) paint.ends = end;
      m.box(null, mat, [ax + p[0], y0 - g, az + p[1]], [s[0], h + 2 * g, s[1]], { paint, rot: odd ? [0, 45, 0] : undefined, about: [ax, (y0 + y1) / 2, az], name: `${name}.${k}${odd ? "b" : "a"}`, plain: true });
    }
  });
};
/** The dark socket and shaft stub in the middle of a back face (y = 0), the hole w wide and deep deep; the walls round it are the caller's. */
exports.stub = (m, P, w, deep) => {
  m.box(null, "pit", [-w / 2, deep, -w / 2], [w, 1, w], { name: "shaft hole", plain: true, paint: { bottom: P.fill("iron:0") } });
  m.box(null, "andesite", [-2, 0.1, -2], [4, deep + 0.2, 4], { name: "shaft stub", plain: true, paint: { bottom: [P.fill("andesite:4"), P.pixels(1, 1, ["oo", "oo"], { o: "andesite:1" })] } });
};
