// A table for a crew's room, in pieces the block puts together: a top, a low rail on each side with no table beside it, a leg under each corner that stands alone.
// The top reaches the block's edges, so tables side by side are one long table.
const top = m => m.box(null, "tabletop", [-8, 12, -8], [16, 2, 16], { plain: true, name: "top" });
const long = m => m.box(null, "brass", [-8, 14, -8], [16, 0.7, 1], { plain: true, name: "rail" });                    // to the north
const short = m => m.box(null, "brass", [-7.98, 14, -7.98], [1, 0.68, 15.96], { plain: true, name: "side rail" }); // to the west; a little within the long one at the corners
const leg = (m, x, z) => { m.c(null, "iron", [x * 6, 6.3, z * 6], [2, 11.7, 2], { plain: true, name: "leg" }); m.c(null, "brass", [x * 6, 0.5, z * 6], [3, 1, 3], { plain: true, name: "foot" }); };
module.exports = (piece, about) => ({
  about, particle: "iron",
  build(m) {
    m.mat("tabletop", { ramp: ["#5F6A74", "#7A858E", "#8E989F", "#A9B2B8", "#BCC4C9", "#DCE3EA"], b: 3 });
    if (piece === "top") top(m);
    if (piece === "edge") long(m);
    if (piece === "side") short(m);
    if (piece === "leg") leg(m, -1, -1);
    if (piece === "whole") {
      m.box(null, "tabletop", [-7.9, 12, -7.9], [15.8, 2, 15.8], { plain: true, name: "top" });
      m.box(null, "brass", [-8, 13.7, -8], [16, 1, 1], { plain: true, name: "rail" });
      m.box(null, "brass", [-7.97, 13.74, -7.05], [1, 0.92, 14.1], { plain: true, name: "side rail" });
      m.box(null, "brass", [-8, 13.7, 7], [16, 1, 1], { plain: true, name: "far rail" });
      m.box(null, "brass", [6.97, 13.74, -7.05], [1, 0.92, 14.1], { plain: true, name: "other side rail" });
      for (const x of [-1, 1]) for (const z of [-1, 1]) leg(m, x, z);
    }
  },
});
