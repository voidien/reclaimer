// The Crew pack: a narrow locker with a lamp for each of the other bodies, and a mast with a ring aerial that calls them.
const pack = require("./_pack.js");
/** Pieces whose faces would share a plane with a neighbour's: grown a hair more. By their number in the pack. */
const HAIR = { 3: 0.075, 13: 0.03, 17: -0.03, 23: -0.03, 27: 0.075, 33: 0.075, 38: 0.03, 47: 0.075, 51: 0.045, 75: -0.03 };
function draw({ T1, T2, c, two, drum, hoop, bar }, bone, tier) {
  const MZ = 10, MY = 19.6, RY = 34.4, R = 4.6;                      // the mast's hinge, the ring's middle, its size
  const disc = (b, mat, p, r, h, axis, o) => drum(b, [mat], p, r, h, axis, o);

  // the case, which stays: a round plate in the hatch, a locker, rails down its sides
  bone("case", null, pack.HATCH);
  disc("case", "iron", [0, 11.8, 6.2], 3.3, 1, "z");
  two("case", "rusty", "andesite", [0, 12.7, 7.6], [6.2, 9.7, 2.6]);
  for (const s of [-1, 1]) two("case", s < 0 ? "copper" : "scrap", "brass", [s * 3, 13, 8.8], [0.8, 10.8, 1.2]);
  two("case", "scrap", "brass", [0, 18, 8.7], [6.8, 1.2, 3.4]); two("case", "copper", "brass", [0, 7.7, 8], [6.2, 0.8, 3.4]);
  // the lamps are small ports like the helmet's; the last one of the salvaged pack is dead, with a plate screwed over it
  const lampY = i => 16.2 - i * 3.15, LX = -0.5;
  for (let i = 0; i < 3; i++) {
    const y = lampY(i), dead = i === 2 ? T2 : {};
    disc("case", "brass", [LX, y, 9.3], 1.5, 1.2, "z", i === 1 ? T2 : dead); if (i === 1) disc("case", "copper", [LX, y, 9.3], 1.5, 1.2, "z", T1);
    c("case", "cyan", [LX, y, 9.4], [1.7, 1.7, 1.4], dead);
    c("case", "copper", [1.7, y, 9.1], [1.8, 0.7, 0.7], dead);       // its wire to the mast
  }
  c("case", "primer", [LX, lampY(2), 9.2], [3.6, 2.8, 0.7], { ...T1, rot: [0, 0, -11] }); c("case", "iron", [LX - 1.2, lampY(2) + 1.1, 9.5], [0.6, 0.6, 0.5], T1);
  bar("case", "copper", [2.3, lampY(2), 9.1], [2.3, 18.4, 9.1], 0.8, {}, 0.24);
  // the blink: a dark shutter stands inside the middle lamp, out of sight, and comes 0.45 out through its glass
  bone("lid", null, [LX, lampY(1), 9.3]); c("lid", "pit", [LX, lampY(1), 9.3], [1.55, 1.55, 1.2], { keep: true });

  // the mast's fork on top of the case
  for (const s of [-1, 1]) two("case", s < 0 ? "rusty" : "scrap", "iron", [s * 1.9, MY - 0.1, MZ], [1, 3, 2.6]);
  // the mast, hinged in it, leaning back a little; what slides in it; the ring aerial, turning on its tip
  bone("mast", null, [0, MY, MZ], [6, 0, 0]);
  disc("mast", "brass", [0, MY, MZ], 1.5, 5.4, "x", T2); disc("mast", "copper", [0, MY, MZ], 1.5, 5.4, "x", T1);
  two("mast", "rusty", "andesite", [0, MY + 4, MZ], [2.2, 7, 2.2]); two("mast", "copper", "brass", [0, MY + 7.6, MZ], [2.8, 0.9, 2.8]); two("mast", "scrap", "brass", [0, MY + 2.4, MZ], [2.6, 0.7, 2.6]);
  bone("top", "mast", [0, MY + 7.6, MZ], [0, 0, tier === 1 ? 7 : 0]);  // the salvaged one is bent
  c("top", "iron", [0, MY + 7.4, MZ], [1.2, 7, 1.2]);
  bone("ring", "top", [0, RY, MZ], [0, 25, 0]);
  two("ring", "copper", "brass", [0, RY - R, MZ], [2, 1.4, 2]);
  hoop("ring", [0, RY, MZ], R, 1.5, 1.1, "z", ["brass"], T2); hoop("ring", [0, RY, MZ], R, 1.5, 1.1, "z", ["copper", "", "scrap", "copper", "copper", "rusty", "copper", "scrap"], T1);
  c("ring", "iron", [0, RY, MZ], [0.6, 2 * R - 1, 0.6]); c("ring", "cyan", [0, RY, MZ], [1.8, 1.8, 1.8]);
}

module.exports = pack({ page: "crew", about: "the Crew pack, one of the Diver's: a locker of lamps and a mast that calls the other bodies", hair: HAIR, draw });
