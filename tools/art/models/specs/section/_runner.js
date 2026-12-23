// The Diver's first pack as the owner approved it on the bodies page (2026-12-21): a little flyer built like the suit's own helmet, sitting in a forked
// cradle with its crate on a tray. Left and right in the names are the bot's own: it looks out behind the Diver.
const pack = require("./_pack.js");
/** Pieces whose faces would share a plane with a neighbour's: grown a hair more. By their number in the pack. */
const APART = { 0: 0.075, 1: 0.06, 11: 0.03, 27: 0.06, 35: 0.06, 39: -0.045, 43: 0.06, 47: -0.045, 59: 0.03, 71: 0.06, 118: 0.06, 123: 0.06, 126: -0.03 };
function draw({ T1, T2, c, two, drum, hoop, bar }, bone) {
  const BY = 15.8, BZ = 10.4, CY = BY - 4.5;                        // the bot docked: its body's middle, its crate's middle

  // the cradle, which stays: a back plate, a tray for the crate, a fork that takes the bot by the waist
  bone("cradle", null, pack.HATCH);
  two("cradle", "rusty", "andesite", [0, 11.8, 6.4], [4.6, 7.6, 1.3]); two("cradle", "scrap", "iron", [0, 11.8, 6.3], [6, 4.4, 1]);
  two("cradle", "copper", "brass", [0, 15.3, 6.6], [5.2, 1.1, 1.8]); two("cradle", "scrap", "brass", [0, 8.3, 6.6], [5.2, 1.1, 1.8]);
  for (const y of [10.6, 12.2]) c("cradle", "copper", [0, y, 7.2], [2.4, 0.7, 0.7]);                 // the contacts it charges from
  c("cradle", "iron", [0, 8.7, 9.8], [4.6, 0.8, 5.6]); two("cradle", "scrap", "brass", [0, 9.1, 12.7], [5, 1.4, 0.7]);
  for (const s of [-1, 1]) { two("cradle", s < 0 ? "copper" : "scrap", "brass", [s * 2.55, 9.1, 9.9], [0.6, 1.3, 5.4]); bar("cradle", "iron", [s * 1.8, 8.2, 11.2], [s * 1.8, 7.7, 6.8], 0.8); }
  // two prongs, flared at the tips to guide it in; one of the salvaged ones is bent away
  two("cradle", "copper", "brass", [-3.15, 14.2, 9.2], [0.7, 1.2, 5]); two("cradle", "copper", "brass", [-3.4, 14.2, 12.1], [0.7, 1.2, 1.5], { rot: [0, -24, 0] });
  c("cradle", "brass", [3.15, 14.2, 9.2], [0.7, 1.2, 5], T2); c("cradle", "brass", [3.4, 14.2, 12.1], [0.7, 1.2, 1.5], { ...T2, rot: [0, 24, 0] });
  c("cradle", "scrap", [3.15, 14.2, 7.9], [0.7, 1.2, 2.4], T1); c("cradle", "scrap", [3.3, 13.7, 10], [0.7, 1.2, 2.6], { ...T1, rot: [24, 8, 0] });

  // the bot, turned and moved about its body's middle
  bone("bot", null, [0, BY, BZ]);
  drum("bot", ["andesite"], [0, BY, BZ], 2.45, 3.2, "y", T2); drum("bot", ["rusty", "primer", "scrap", "rusty"], [0, BY, BZ], 2.45, 3.2, "y", T1);
  drum("bot", ["brass"], [0, BY - 1.75, BZ], 2.1, 0.8, "y", T2); drum("bot", ["copper"], [0, BY - 1.75, BZ], 2.1, 0.8, "y", T1);
  drum("bot", ["brass"], [0, BY + 1.85, BZ], 1.9, 0.9, "y", T2); drum("bot", ["scrap", "rusty"], [0, BY + 1.85, BZ], 1.9, 0.9, "y", T1);
  // its eye: a porthole like the suit's
  hoop("bot", [0, BY + 0.1, BZ + 2.5], 1.55, 1.2, 0.65, "z", ["brass"], T2); hoop("bot", [0, BY + 0.1, BZ + 2.5], 1.55, 1.2, 0.65, "z", ["brass", "copper", "scrap", "brass", "", "copper", "brass", "copper"], T1);
  c("bot", "cyan", [0, BY + 0.1, BZ + 2.2], [2.3, 2.3, 1.2]); c("bot", "hot", [0, BY + 0.1, BZ + 2.75], [1, 1, 0.4]);
  // the winding key on its back, and a lifting loop on the crown
  c("bot", "iron", [0, BY + 0.2, BZ - 2.6], [0.6, 0.6, 0.8]); two("bot", "copper", "brass", [0, BY + 0.2, BZ - 2.9], [2.2, 1, 0.4]);
  two("bot", "", "iron", [0, BY + 3.2, BZ], [1.8, 0.5, 0.6]); for (const s of [-1, 1]) two("bot", s < 0 ? "scrap" : "", "iron", [s * 0.75, BY + 2.7, BZ], [0.5, 1, 0.6]);
  // two fans, each in a shroud on a stub arm; one of the salvaged ones has lost half its shroud
  for (const s of [-1, 1]) {
    const q = [s * 4.7, BY + 2.7, BZ], f = bone(s < 0 ? "fan_r" : "fan_l", "bot", q);
    bar("bot", "iron", [s * 1.4, BY + 1.5, BZ], [s * 4.7, BY + 2, BZ], 0.9);
    c("bot", "iron", [s * 4.7, BY + 2.2, BZ], [1, 0.9, 1]); c("bot", "iron", [s * 4.7, BY + 2, BZ], [0.5, 0.5, 4]);
    hoop("bot", q, 2, 1.3, 0.45, "y", ["copper"], T2);
    hoop("bot", q, 2, 1.3, 0.45, "y", s < 0 ? ["copper", "scrap", "copper", "copper"] : ["copper", "", "", "scrap", "copper", "copper", "scrap", ""], T1);
    c(f, "brass", [q[0], q[1] + 0.2, q[2]], [0.8, 0.9, 0.8]); for (const a of [25, 115]) c(f, "iron", q, [3.3, 0.3, 0.8], { rot: [0, a, 0] });
  }
  // hook arms, each turning at its shoulder, and the crate they hold
  for (const s of [-1, 1]) {
    const a = bone(s < 0 ? "arm_r" : "arm_l", "bot", [s * 2.1, BY - 1.6, BZ]), M = s < 0 ? "copper" : "scrap";
    c(a, "iron", [s * 2.1, BY - 1.8, BZ], [1, 1, 1.4]); two(a, M, "brass", [s * 2.15, CY + 0.7, BZ], [0.5, 4.2, 1]); two(a, M, "brass", [s * 1.7, CY - 1.65, BZ], [1.3, 0.5, 1]);
  }
  bone("crate", "bot", [0, CY, BZ]);
  c("crate", "tan", [0, CY, BZ], [3.5, 3, 3.5]);
  for (const x of [-1, 1]) for (const z of [-1, 1]) two("crate", "scrap", "iron", [x * 1.5, CY, BZ + z * 1.5], [0.8, 3.1, 0.8]);
  two("crate", "scrap", "iron", [0, CY + 1.4, BZ], [1, 0.5, 3.8]); c("crate", "copper", [0, CY + 0.3, BZ], [1.1, 1.1, 3.9]);
}

module.exports = pack({
  page: "runner", about: "the Runner, the Diver's first pack: a small flying bot in a cradle, with the crate it carries",
  apart: ["bot", "crate"],                                           // hidden while it is out, and while it carries nothing
  hair: APART, draw,
});
