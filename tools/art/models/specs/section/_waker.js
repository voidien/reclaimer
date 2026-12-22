// The Waker: a coil that turns upright in a frame, a wide ring on top, and a jointed boom over the right shoulder with a two-pronged contact.
// Left and right in the names are the Diver's own.
const pack = require("./_pack.js");
/** Pieces whose faces would share a plane with a neighbour's: grown a hair more. By their number in the pack. */
const HAIR = { 2: -0.03, 9: 0.045, 13: 0.075, 19: -0.03, 23: 0.045, 31: 0.045, 35: 0.075, 43: 0.075, 47: -0.03, 51: 0.075, 55: -0.03, 59: 0.045, 63: -0.03, 74: -0.03, 91: -0.03, 95: 0.12, 98: 0.075, 99: -0.03, 104: 0.075, 108: 0.045, 112: 0.075, 118: -0.03, 122: 0.045, 131: 0.075, 135: -0.03 };
/** The boom folded back over the shoulder, as the page has it while it feels for nothing: how far each joint is turned (about x) from reaching straight ahead. */
const FOLDED = { boom: 14, fore: 142, contact: 60 };
function draw({ T1, T2, c, two, drum, hoop, bar }, bone) {
  const CZ = 10.1, TY = 19.4;                                        // the coil's middle, the top ring's height

  // the frame, which stays: a C from the back plate, with a foot, a spine and a head
  bone("frame", null, pack.HATCH);
  two("frame", "rusty", "andesite", [0, 12.4, 6.4], [4.6, 9, 1.3]); two("frame", "scrap", "iron", [0, 11.8, 6.3], [6, 4.4, 1]);
  two("frame", "scrap", "iron", [0, 8.2, 8.9], [4.4, 1.2, 5.6]); drum("frame", ["brass"], [0, 8.4, CZ], 2.9, 1.2, "y", T2); drum("frame", ["copper", "scrap"], [0, 8.4, CZ], 2.9, 1.2, "y", T1);
  two("frame", "scrap", "iron", [0, 17.3, 8.9], [4.4, 1.2, 5.6]); drum("frame", ["brass"], [0, 17.1, CZ], 2.9, 1.2, "y", T2); drum("frame", ["rusty", "copper"], [0, 17.1, CZ], 2.9, 1.2, "y", T1);

  // the coil: an iron core in copper windings, with bars down it so the turning shows; the salvaged one has lost a winding and a bar
  bone("coil", null, [0, 12.7, CZ]);
  drum("coil", ["iron"], [0, 12.7, CZ], 2, 7.8, "y");
  for (let i = 0; i < 5; i++) { const y = 9.9 + i * 1.42;
    drum("coil", ["copper"], [0, y, CZ], 2.85, 0.95, "y", T2); if (i !== 3) drum("coil", i === 1 ? ["scrap", "copper"] : ["copper"], [0, y, CZ], i === 4 ? 2.5 : 2.85, 0.95, "y", T1); }
  for (const a of [0, 90, 180, 270]) { const q = a * Math.PI / 180; two("coil", a === 90 ? "" : "scrap", "brass", [Math.cos(q) * 2.65, 12.7, CZ + Math.sin(q) * 2.65], [0.8, 7.4, 0.8], { rot: [0, 45, 0] }); }

  // the ring on top, on a neck
  drum("frame", ["iron"], [0, 18.6, CZ + 1.2], 1.4, 2.2, "y");
  for (const a of [0, 90]) c("frame", "iron", [0, TY, CZ + 1.6], [7.6, 0.7, 0.9], { rot: [0, a + 45, 0] });
  hoop("frame", [0, TY, CZ + 1.6], 3.9, 1.7, 1.5, "y", ["brass"], T2); hoop("frame", [0, TY, CZ + 1.6], 3.9, 1.7, 1.5, "y", ["brass", "copper", "scrap", "brass", "", "copper", "brass", "copper"], T1);
  drum("frame", ["copper"], [0, TY + 0.6, CZ + 1.6], 1.8, 1.4, "y", T2); drum("frame", ["copper", "scrap"], [0, TY + 0.4, CZ + 1.6], 1.8, 1, "y", T1);

  // the boom, built reaching ahead: shoulder, upper arm, elbow, fore arm, wrist
  const J = [5.4, 18.9, 11], K = [9.2, 26, 9.4], W = [10.6, 24.6, 0], X = 10.6;
  bar("frame", "iron", [2, 17.4, 11], [5.4, 18, 11], 1.7); drum("frame", ["brass"], [5.4, 18.7, 11], 1.5, 1.6, "y", T2); drum("frame", ["scrap"], [5.4, 18.7, 11], 1.5, 1.6, "y", T1);
  bone("boom", null, J, [FOLDED.boom, 0, 0]); bone("fore", "boom", K, [FOLDED.fore, 0, 0]); bone("contact", "fore", W, [FOLDED.contact, 0, 0]);
  drum("boom", ["copper"], J, 1.35, 2.2, "x");
  bar("boom", "andesite", J, K, 1.7, T2); bar("boom", "primer", J, K, 1.7, T1);
  drum("boom", ["brass"], K, 1.6, 2.4, "x", T2); drum("boom", ["copper", "scrap"], K, 1.6, 2.4, "x", T1);
  bar("fore", "iron", K, W, 1.4, T2); bar("fore", "brass", [9.9, 25.3, 4.9], [10.2, 25, 2.9], 2, T2);
  bar("fore", "rusty", K, [10.6, 26.4, 4.6], 1.4, T1); bar("fore", "scrap", [10.6, 26.6, 5], W, 1.3, T1); c("fore", "copper", [10.6, 26.4, 4.7], [2, 2, 1.6], { ...T1, rot: [12, 0, 0] });   // bent, and splinted
  drum("fore", ["brass"], W, 1.2, 2, "x", T2); drum("fore", ["copper"], W, 1.2, 2, "x", T1);
  // the contact: a copper block, two prongs that open, a spark between their tips
  c("contact", "iron", [X, W[1], -1.4], [1.2, 1.2, 2]); two("contact", "scrap", "copper", [X, W[1], -2.8], [3.6, 1.7, 1.5]);
  for (const s of [-1, 1]) {
    const b = bone(s < 0 ? "prong_l" : "prong_r", "contact", [X + s * 1.4, W[1], -3.2]), M = s < 0 ? "copper" : "scrap";
    two(b, M, "brass", [X + s * 1.6, W[1], -4.9], [0.8, 1.1, 3.4]); two(b, s < 0 ? "copper" : "", "brass", [X + s * 1.2, W[1], -6.7], [0.7, 0.9, 1.3], { rot: [0, s * 32, 0] });
  }
  bone("spark", "contact", [X, W[1], -5.9]);
  c("spark", "cyan", [X, W[1], -5.9], [1.1, 1.1, 1.1], { rot: [45, 0, 45] }); c("spark", "hot", [X, W[1], -5.9], [2, 0.4, 0.4]); c("spark", "hot", [X, W[1], -5.9], [0.4, 2, 0.4]);
}

module.exports = pack({ page: "waker", about: "the Waker, a pack of the Diver's: a coil turning in a frame, and a jointed boom with a contact to wake machines", hair: HAIR, draw });
