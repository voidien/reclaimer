// A panel on a wall that sounds an alarm: a casing with a hazard band, a red lamp over it, and one big switch under a guard. Lying on a floor, its top to +Z.
module.exports = (on, across) => ({
  about: `an alarm's panel, ${on ? "sounding" : "quiet"}`, particle: "andesite",
  build(m, P) {
    const box = (mat, x, y, foot, w, h, d, name, opts = {}, z = -foot - d) => across ? m.box(null, mat, [z, y, x], [d, h, w], { plain: true, name, ...opts }) : m.box(null, mat, [x, y, z], [w, h, d], { plain: true, name, ...opts });
    const all = col => ({ paint: { all: P.fill(col) } });
    box("andesite", -5, 0, -7, 10, 1.5, 14, "casing");
    box("iron", -4, 1.5, -6, 8, 0.5, 12, "face", { paint: { top: P.hazard(0, 3, across ? "v" : "h") } });
    box("brass", -3, 2, -5.5, 6, 0.6, 4, "lamp frame");
    if (on) box("red", -2, 2.4, -4.5, 4, 1.2, 2, "lamp"); else box("glass", -2, 2.4, -4.5, 4, 1.2, 2, "lamp", all("red:1"));
    box("iron", -2.5, 2, 0.5, 5, 0.4, 5, "switch plate", all("iron:1"));
    box(on ? "red" : "iron", -1.5, 2.3, on ? 1 : 3, 3, on ? 0.7 : 1.1, 2, "switch", all(on ? "red:3" : "red:2"));
    for (const x of [-3.5, 2.5]) box("copper", x, 2, 0.5, 1, 1.4, 5, "guard");
  },
});
