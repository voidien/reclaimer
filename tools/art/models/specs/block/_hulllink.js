// A redstone link as a flat plate: two framed slots one above the other, and a cyan line down each side that lights with its signal. A sender's arrow head points up, a receiver's down.
// Lying on a floor, its top to +Z.
module.exports = (receiver, on, across) => ({
  about: `a redstone link for a hull, ${receiver ? "receiving" : "sending"}, ${on ? "with" : "without"} a signal`, particle: "iron",
  build(m, P) {
    const box = (mat, x, y, foot, w, h, d, name, opts = {}, z = -foot - d) => across ? m.box(null, mat, [z, y, x], [d, h, w], { plain: true, name, ...opts }) : m.box(null, mat, [x, y, z], [w, h, d], { plain: true, name, ...opts });
    const all = col => ({ paint: { all: P.fill(col) } });
    const line = (x, y, foot, w, h, d, name) => on ? box("cyan", x, y, foot, w, h, d, name) : box("glass", x, y, foot, w, h, d, name, all("iron:1"));
    box("iron", -6, 0, -7, 12, 1, 14, "back");
    box("andesite", -5, 1, -7, 10, 0.5, 14, "face");
    // The slots' items lie at 2 sixteenths, 3 either way from the middle; each frame leaves 4 clear.
    for (const mid of [-3, 3]) {
      box("iron", -2, 1.5, mid - 2, 4, 0.25, 4, "slot", all("iron:1"));
      for (const x of [-2.5, 2]) box("brass", x, 1.5, mid - 2.5, 0.5, 0.75, 5, "slot side");
      for (const z of [-2.5, 2]) box("brass", -2, 1.5, mid + z, 4, 0.75, 0.5, "slot end");
    }
    for (const x of [-4.25, 3.25]) line(x, 1.5, -5, 1, 0.35, 10, "line");
    // The arrow head: at the head of a sender, at the foot of a receiver.
    const end = receiver ? 1 : -1; // `foot` grows toward the bottom
    line(-1.5, 1.5, end * 5.9 - 0.25, 3, 0.35, 0.5, "arrow foot");
    line(-0.5, 1.5, end * 6.4 - 0.25, 1, 0.35, 0.5, "arrow tip");
  },
});
