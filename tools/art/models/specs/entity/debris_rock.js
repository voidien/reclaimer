// The stubby one. Its middle is the middle of the 0.6 box: y 4.8.
const R = require("./_rock.js"), Y = 4.8;
module.exports = {
  about: "a storm's rock, stubby: one broken lump of stone, turned blocks grown into each other so that only facets and corners show, with one pale fresh break",
  density: 2,
  build(m) {
    R.stone(m); m.bone("rock", "root", [0, Y, 0]);
    const s = (name, p, size, rot, lift) => m.c("rock", "stone", [p[0], Y + p[1], p[2]], size, { rot, name, seed: name.length, paint: { all: R.broken(), ...(lift ? { [lift]: R.broken(2) } : {}) } });
    s("heart", [0, 0, 0], [7.6, 6.4, 7], [12, 20, -8]);
    s("shoulder", [-2.2, 1.2, 0.8], [5.4, 5.2, 5.8], [-20, -14, 24]);
    s("jaw", [1.8, -1.6, -0.8], [5.8, 4.6, 5], [28, 40, 30]);
    s("fresh break", [1.2, 1.6, -1.4], [5, 4.6, 4.6], [30, -18, 40], "front");
    s("crag", [2, 0.9, 1.4], [5, 5, 5], [-35, 30, 28]);
    s("lump", [-2, -1.8, 1], [5, 4.2, 4.8], [-34, 48, 34]);
  },
  anim: { idle: { length: 4, bones: { rock: { rot: { 0: [0, 0, 0], 4: [360, 360, 0] } } } } },
};
