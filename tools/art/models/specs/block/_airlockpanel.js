// A panel on a wall for an airlock's doors: a casing, a lamp over it, a small picture of two doors, and one big button. Lying on a floor, its top to +Z.
const LAMP = { off: null, ready: "green", cycling: "amber", held: "red" };
module.exports = (look, across) => ({
  about: `an airlock's panel, its lamp ${look}`, particle: "andesite",
  build(m, P) {
    const box = (mat, x, y, foot, w, h, d, name, opts = {}, z = -foot - d) => across ? m.box(null, mat, [z, y, x], [d, h, w], { plain: true, name, ...opts }) : m.box(null, mat, [x, y, z], [w, h, d], { plain: true, name, ...opts });
    const all = col => ({ paint: { all: P.fill(col) } });
    box("andesite", -5, 0, -7, 10, 1.5, 14, "casing");
    box("iron", -4, 1.5, -6, 8, 0.5, 12, "face");
    box("brass", -4, 2, -6, 8, 0.6, 3, "lamp frame");
    if (LAMP[look]) box(LAMP[look], -3, 2.4, -5.4, 6, 0.6, 1.8, "lamp"); else box("glass", -3, 2.4, -5.4, 6, 0.6, 1.8, "lamp", all("glass:2"));
    for (const x of [-3, 1]) box("andesite", x, 2, -2, 2, 0.4, 3, "door", all("andesite:4"));
    box("cyan", -0.5, 2, -1, 1, 0.3, 1, "between");
    box("iron", -2.5, 2, 2, 5, 0.4, 3.5, "button plate", all("iron:1"));
    box("copper", -2, 2.3, 2.5, 4, 0.7, 2.5, "button");
  },
});
