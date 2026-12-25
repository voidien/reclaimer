// A medicine cabinet lying on a floor, its top to +Z: a pale case with a green cross on one door, bottles behind glass in the other.
module.exports = across => ({
  about: "a medicine cabinet: a green cross on one door, bottles behind glass in the other", particle: "metallic",
  build(m, P) {
    m.mat("cross", { ramp: ["#12351A", "#1B4A26", "#2F8A40", "#46AE55", "#5BD16A", "#8BE396"], b: 2 });
    m.mat("white", { ramp: ["#5F6A74", "#8A949D", "#B8C2CC", "#CBD3DB", "#DCE3EA", "#F2F6FA"], b: 4 });
    const box = (mat, x, y, z, w, h, d, name) => across ? m.box(null, mat, [z, y, x], [d, h, w], { plain: true, name }) : m.box(null, mat, [x, y, z], [w, h, d], { plain: true, name });
    box("iron", -7, 0, -7, 14, 1, 14, "back");
    box("white", -7, 1, -7, 14, 4, 1, "foot"); box("white", -7, 1, 6, 14, 4, 1, "top");
    for (const x of [-7, -0.5, 6]) box("white", x, 1, -6, 1, 4, 12, "side");
    box("white", 0.5, 4, -6, 5.5, 1.5, 12, "door");
    box("cross", 2.5, 5.4, -3, 1.5, 0.4, 6, "cross"); box("cross", 0.9, 5.3, -0.75, 4.7, 0.4, 1.5, "cross bar");
    for (const z of [-2.5, 1.5]) box("iron", -6, 1, z, 5.5, 3, 0.5, "shelf");
    const bottles = [["amber", -5.5, -5.9, 1.25, 2.5], ["amber", -3.5, -5.9, 1.5, 2], ["cross", -5.5, -1.9, 1.5, 2.25], ["white", -3, -1.9, 1.5, 2.75], ["amber", -5.25, 2.1, 1, 3], ["ice", -3.25, 2.1, 1.75, 2.25]];
    for (const [mat, x, z, w, tall] of bottles) box(mat, x, 1, z, w, 2, tall, "bottle");
    box("clearglass", -6, 4, -6, 5.5, 0.5, 12, "glass");
    box("brass", 0.6, 5.4, 2.75, 0.75, 0.75, 2.5, "handle");
  },
});
