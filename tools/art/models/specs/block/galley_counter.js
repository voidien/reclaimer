// A length of galley: cupboards under a worktop, a hob with a pot on it on one side and a sink with a tap on the other. The worktop meets the next one's.
module.exports = {
  about: "a galley counter: cupboards, a hob with a pot and a sink with a tap", particle: "andesite",
  build(m, P) {
    m.mat("steel", { ramp: ["#5F6A74", "#7A858E", "#8A949D", "#A3ADB6", "#B8C2CC", "#DCE3EA"], b: 3 });
    m.box(null, "iron", [-8, 0, -5], [16, 2, 13], { plain: true, name: "plinth" });
    m.box(null, "andesite", [-8, 2, -6], [16, 8.5, 14], { paint: { front: [P.panel(1, 1, 6, 7, "tan", false), P.panel(9, 1, 6, 7, "tan", false), P.pixels(6, 3, ["b", "b"], { b: "brass:4" }), P.pixels(9, 3, ["b", "b"], { b: "brass:4" })] }, name: "cupboards" });
    m.box(null, "steel", [-8, 10.5, -7], [16, 1.5, 15], { plain: true, name: "worktop" });
    m.box(null, "iron", [1, 11.9, -4.5], [6, 0.6, 9], { plain: true, name: "hob" });
    m.box(null, "ember", [2.5, 12.4, -3.5], [3, 0.3, 3], { plain: true, name: "ring" });
    m.drum(null, "copper", [4, 13.75, 2], 2, 2.6, "y", { name: "pot" });
    m.box(null, "iron", [3.5, 15, 1.5], [1, 0.75, 1], { plain: true, name: "knob" });
    m.box(null, "iron", [-7, 11.9, -4.5], [6, 0.4, 7], { plain: true, name: "sink edge" });
    m.box(null, "ice", [-6, 12.2, -3.5], [4, 0.25, 5], { plain: true, name: "water" });
    m.pipe(null, "brass", [[-4, 12, 5], [-4, 15.25, 5], [-4, 15.25, 1.5]], 0.9, { name: "tap" });
  },
};
