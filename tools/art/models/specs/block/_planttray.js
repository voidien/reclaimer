// A tray of plants under a grow light, its back to a wall: the tray, the posts and the lamp are the same, the plants are one of four. Its ends meet the next one's.
const LOOK = {
  greens: "two rows of broad salad leaves", tomatoes: "three tall vines with red fruit", herbs: "a thicket of herbs in flower", sprouts: "neat rows of seedlings",
};
module.exports = look => ({
  about: "a plant tray under a grow light: " + LOOK[look], particle: "andesite",
  build(m, P) {
    m.mat("soil", { ramp: ["#17110D", "#221912", "#2E2118", "#3B2B1E", "#4A3726", "#5A4430"], b: 2, rough: 1, metal: 0 });
    m.mat("leaf", { ramp: ["#16351C", "#1F4D27", "#2C6A34", "#3F8A44", "#5FA957", "#8CC873"], b: 3, rough: 1, metal: 0 });
    m.mat("pale", { ramp: ["#2C4A1C", "#44702A", "#64963A", "#8ABB50", "#B0D872", "#DCF0A8"], b: 3, rough: 1, metal: 0 });
    m.mat("fruit", { ramp: ["#5C1418", "#8C2226", "#B82E2C", "#D84434", "#F07050", "#FFC4A8"], b: 3, rough: 1, metal: 0 });
    m.mat("petal", { ramp: ["#38206A", "#6238A6", "#8450D0", "#A478EA", "#C8A8FA", "#EBDCFF"], b: 3, rough: 1, metal: 0 });
    m.mat("grow", { ramp: ["#7A2A6A", "#B8489C", "#E070C0", "#F09CD8", "#FFC4EC", "#FFF0FA"], b: 3, glow: 1 });
    m.box(null, "andesite", [-8, 0, -3], [16, 4, 11], { plain: true, paint: { front: [P.seam("h", 0.5)] }, name: "tray" });
    m.box(null, "brass", [-7.95, 3.6, -3.4], [15.9, 0.85, 0.8], { plain: true, name: "lip" });
    m.box(null, "soil", [-7.9, 3.9, -2.65], [15.8, 0.7, 10], { plain: true, name: "soil" });
    m.box(null, "copper", [-7.97, 4.4, 6.4], [15.94, 0.9, 0.9], { plain: true, name: "water pipe" });
    for (const x of [-7.5, 6.5]) m.box(null, "iron", [x, 3.8, 6.8], [1, 11.2, 1], { plain: true, name: "post" });
    for (const x of [-7.4, 6.6]) m.box(null, "iron", [x, 14.25, -1.6], [0.8, 0.8, 9], { plain: true, name: "arm" });
    m.box(null, "iron", [-8, 14.7, -2.4], [16, 1.1, 5.4], { plain: true, name: "lamp hood" });
    m.box(null, "grow", [-7.2, 14.4, -1.4], [14.4, 0.5, 3.4], { plain: true, name: "lamp" });
    const mottle = c => { for (let u = 0; u < c.w; u++) for (let v = 0; v < c.h; v++) if ((u * 7 + v * 3) % 5 === 0) c.add(u, v, 1); else if ((u * 3 + v) % 4 === 0) c.add(u, v, -1); };
    const leafy = (mat, x, y, z, w, h, d, rot, seed) => m.c(null, mat, [x, y, z], [w, h, d], { plain: true, rot, seed, paint: { all: mottle }, name: "leaves" });
    if (look === "greens") for (const [i, x] of [-5.6, -1.9, 1.9, 5.6].entries()) for (const z of [-0.6, 3.6]) {
      leafy(i % 2 ? "leaf" : "pale", x, 5.5, z, 2.6, 2.2, 2.6, [0, 45, 0], i + z);
      leafy(i % 2 ? "pale" : "leaf", x, 5.3, z, 3.4, 1.2, 1.4, [0, i % 2 ? 22.5 : -22.5, 0], i - z);
    }
    if (look === "tomatoes") for (const [i, x] of [-5, 0, 5].entries()) {
      m.box(null, "tan", [x - 0.25, 4.2, 1.6], [0.5, 9, 0.5], { plain: true, name: "cane" });
      for (const [j, y] of [6.2, 8.8, 11.4].entries()) leafy("leaf", x + (j % 2 ? 0.5 : -0.5), y, 1.8, 3.8 - j * 0.5, 1.8, 3.4 - j * 0.5, [0, 45 * ((i + j) % 2), 0], i * 3 + j);
      for (const [a, y, b] of [[-1.8, 6.6, -0.4], [1.6, 7.6, 0.25], [-0.6, 9.8, -0.2], [1.2, 5.4, 0.6]]) m.c(null, "fruit", [x + a, y, b], [1.3, 1.3, 1.3], { plain: true, name: "tomato", free: "hangs in the leaves" });
    }
    if (look === "herbs") for (const [i, [x, z, h]] of [[-6, 0, 4], [-3.4, 3.6, 5.4], [-1.6, -0.6, 3.4], [0.8, 3, 6], [3, 0, 4.4], [5.8, 3.4, 5]].entries()) {
      leafy(i % 2 ? "leaf" : "pale", x, 5.2, z, 3, 1.8, 2.8, [0, i % 2 ? 45 : 22.5, 0], i);
      leafy(i % 2 ? "pale" : "leaf", x + 0.2, 4.4 + h / 2, z, 1.1, h, 1.1, [0, i % 2 ? 22.5 : 45, 0], i + 9);
      m.c(null, "petal", [x, 4.5 + h, z], [1.2, 1, 1.2], { plain: true, name: "flower" });
    }
    if (look === "sprouts") for (let x = -6.4; x < 7; x += 2.56) for (const z of [-1.4, 1.4, 4.2]) {
      m.c(null, "pale", [x, 5.2, z], [0.5, 1.6, 0.5], { plain: true, name: "stem" });
      m.c(null, "leaf", [x, 6.1, z], [1.7, 0.4, 0.7], { plain: true, rot: [0, Math.round(x + z) % 2 ? 45 : 0, 0], name: "seed leaves" });
    }
  },
});
