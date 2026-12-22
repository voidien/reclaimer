// The long one: a shard. Its middle is the middle of the 0.6 box: y 4.8.
const R = require("./_rock.js"), Y = 4.8;
module.exports = {
  about: "a storm's rock, long: a split shard of stone, thick and broken blunt at one end, run out to a rough point at the other",
  density: 2,
  build(m) {
    R.stone(m); m.bone("rock", "root", [0, Y, 0]);
    const s = (name, p, size, rot, lift) => m.c("rock", "stone", [p[0], Y + p[1], p[2]], size, { rot, name, seed: name.length, paint: { all: R.broken(), ...(lift ? { [lift]: R.broken(2) } : {}) } });
    s("heart", [-0.6, 0, 0], [8.4, 5, 5.2], [14, 8, 10]);
    s("butt", [-3, -0.3, 0.3], [5.4, 5.2, 5.2], [38, 40, 24]);
    s("butt break", [-4, 0.4, -0.6], [3.6, 4, 4], [-38, 36, 20], "front");
    s("butt chip", [-4.4, -1, 0.9], [3, 3, 3.4], [30, -30, 40]);
    s("under", [0.4, -1.1, 0.6], [6, 3.8, 4.4], [-40, 14, -4]);
    s("split face", [0.4, 1.1, -1], [6, 3.6, 4], [24, -12, 6], "top");
    // it runs out in a point: each piece thinner than the last, and none with a face square to the front
    s("wedge", [2.6, 0.3, 0.1], [5, 3.6, 3.6], [45, 20, 12], "top");
    s("splinter", [3.4, -0.5, -0.7], [5.2, 2.2, 2.6], [18, -24, -10]);
    s("point", [5, 0.5, 0.1], [4.2, 2, 2], [40, 16, 20], "front");
    s("tip", [6.6, 0.8, -0.3], [2.4, 1.2, 1.2], [30, 24, 30]);
  },
  anim: { idle: { length: 4, bones: { rock: { rot: { 0: [0, 0, 0], 4: [360, 360, 0] } } } } },
};
