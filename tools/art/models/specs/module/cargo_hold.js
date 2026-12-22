module.exports = {
  about: "Cargo Hold: a battered square freight container in old red lead, ribbed sides, a barred double door in front, rust at its corners", tier: 2,
  build(m, P) {
    m.mat("redlead", { ramp: ["#33191A", "#4F2723", "#6E3730", "#8A493E", "#A7614F", "#C28672"], b: 3 });
    // rust eats in from the corners, and bare metal shows where it was knocked
    const y = 2.2, corners = c => { for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) { const d = Math.min(u, c.w - 1 - u) + Math.min(v, c.h - 1 - v), n = (u * 7 + v * 13 + u * v) % 5; if (d < 1 + n * 0.6) c.set(u, v, n > 2 ? "copper:3" : "copper:1"); } };
    const knocks = c => { for (const [u, v] of [[5, 7], [6, 7], [6, 8], [11, 4], [12, 4], [3, 11]]) c.set(u, v, "andesite:3"); };
    m.c(null, "redlead", [0, y, 0], [4.0, 3.4, 3.4], { name: "box", plain: true, paint: { top: [P.grille({ u: 2, v: 3, step: 3, mat: "redlead:1" }), corners], sides: [corners], back: [knocks] } });
    for (const z of [-1.6, 1.6]) m.c(null, "iron", [1.95, y, z], [0.55, 3.9, 0.55], { name: "post" + z, mirror: true, plain: true, paint: { all: [corners] } });
    for (const z of [-1.6, 1.6]) { m.c(null, "iron", [0, 0.25, z], [3.6, 0.5, 0.45], { name: "sill" + z }); m.c(null, "iron", [0, 4.0, z], [3.6, 0.36, 0.45], { name: "beam" + z }); }
    for (const z of [-0.8, 0, 0.8]) m.c(null, "redlead", [2.05, y, z], [0.3, 3.0, 0.4], { name: "rib" + z, mirror: true });
    m.c(null, "redlead", [0.78, y, -1.75], [1.45, 2.9, 0.25], { name: "door", mirror: true, plain: true, paint: { front: [P.panel(1, 1, 0, 4, 3, true), P.panel(1, 7, 0, 4, 3, true)] } });
    m.c(null, "andesite", [0.4, y, -1.95], [0.25, 3.2, 0.25], { name: "bar", mirror: true });
    m.c(null, "brass", [0, y - 0.1, -2.05], [1.5, 0.4, 0.25], { name: "latch" });
    m.c(null, "andesite", [0.5, 2.7, 1.72], [1.7, 1.4, 0.2], { name: "patch", rot: [0, 0, 8], paint: { back: [P.rivets({ inset: 0, mat: "brass" })] } });
  },
};
