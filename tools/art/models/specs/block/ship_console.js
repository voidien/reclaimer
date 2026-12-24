// A console desk for a bridge or a control room: a foot, a sloping desk of keys and lamps, and a low screen behind it. Its ends meet the next one's.
module.exports = {
  about: "a console desk: keys and lamps on the slope, a screen at the back", particle: "andesite",
  build(m, P) {
    m.box(null, "iron", [-8, 0, -4], [16, 2, 12], { plain: true, name: "plinth" });
    m.box(null, "andesite", [-8, 2, -3], [16, 7, 11], { paint: { front: [P.panel(2, 1, 12, 5, "iron", true), P.grille({ u: 4, v: 2, w: 8, h: 3 })], back: [P.rivets({ every: 4 })] }, name: "body" });
    m.box(null, "brass", [-8, 9, -7], [16, 1, 15], { plain: true, name: "desk edge" });
    m.box(null, "iron", [-7.5, 9.9, -6.6], [15, 0.8, 9], { paint: { top: [P.dial(3, 4, 2), P.lamps(7, 1, 4, { every: 2, on: 2, mat: "amber" }), P.lamps(7, 7, 4, { every: 2, on: 3, mat: "ember" }),
      P.pixels(6, 3, ["bbbbbbbb", "........", "bbbbbb.b"], { b: "metallic:3" })] }, name: "keys" });
    m.box(null, "andesite", [-8, 10, 4], [16, 6, 4], { paint: { back: [P.rivets({ every: 4 })] }, name: "hood" });
    m.box(null, "cyan", [-6.5, 11, 3.6], [8, 4, 0.5], { paint: { front: P.screen(0, 0, 8, 4) }, name: "screen" });
    m.box(null, "iron", [3, 11, 3.6], [3.5, 4, 0.5], { plain: true, name: "gauge plate" });
    m.box(null, "amber", [3.5, 12, 3.4], [2.5, 0.8, 0.4], { plain: true, name: "gauge" });
  },
};
