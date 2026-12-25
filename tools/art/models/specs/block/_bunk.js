// Half a bunk against a wall: a drawer base, a mattress and a red blanket. The head has the pillow and a tall board, the foot a low one.
module.exports = head => ({
  about: head ? "the head of a bunk: a pillow, a board and a reading lamp" : "the foot of a bunk: a blanket over drawers and a low board", particle: "iron",
  build(m, P) {
    m.mat("blanket", { ramp: ["#4A1013", "#6B191C", "#8C2226", "#A82C30", "#C8363B", "#E8605A"], b: 2 });
    m.mat("sheet", { ramp: ["#5F6A74", "#8A949D", "#B8C2CC", "#CBD3DB", "#DCE3EA", "#F2F6FA"], b: 3 });
    m.box(null, "iron", [-8, 0, -6], [16, 1, 14], { plain: true, name: "plinth" });
    m.box(null, "andesite", [-8, 1, -7], [16, 5, 15], { paint: { front: [P.panel(1, 1, 14, 3, "iron", true), P.pixels(6, 2, ["bbbb"], { b: "brass:4" })] }, name: "drawers" });
    m.box(null, "sheet", [head ? -8 : -6.5, 6, -7.5], [head ? 13 : 14.5, 1.5, 15.5], { plain: true, name: "mattress" });
    m.box(null, "brass", [-8, 5.5, -8], [16, 1.5, 0.5], { plain: true, name: "rail" });
    if (!head) {
      m.box(null, "blanket", [-6.5, 7.5, -7.8], [14.5, 1.25, 14.8], { plain: true, name: "blanket" });
      m.box(null, "andesite", [-8, 6, -7.5], [1.5, 4, 15.5], { plain: true, name: "foot board" });
      m.box(null, "brass", [-8, 10, -7.8], [1.8, 0.75, 15.8], { plain: true, name: "foot cap" });
      return;
    }
    m.box(null, "blanket", [-8, 7.5, -7.8], [5, 1.25, 14.8], { plain: true, name: "blanket" });
    m.box(null, "sheet", [-3, 7.5, -7.7], [2, 1.5, 14.6], { plain: true, name: "fold" });
    m.box(null, "sheet", [0, 7.45, -5], [4.5, 2, 10], { plain: true, name: "pillow" });
    m.box(null, "andesite", [5, 6, -7.5], [3, 9, 15.5], { paint: { right: [P.seam("h", 0.5)] }, name: "head board" });
    m.box(null, "brass", [4.6, 15, -7.8], [3.4, 1, 15.8], { plain: true, name: "cap" });
    m.box(null, "iron", [4, 12, 3], [1.2, 2, 4], { plain: true, name: "lamp seat" });
    m.box(null, "amber", [3.4, 12.4, 3.5], [0.7, 1.2, 3], { plain: true, name: "lamp" });
  },
});
