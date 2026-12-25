// The small things that get loose in a cabin. Each lies on the block's floor, as it does where there is gravity; the game lifts and turns it where there is none.
const THING = {
  mug: ["a red enamel mug with a brass rim", (m, P) => {
    m.drum(null, "enamel", [0, 2, 0], 1.9, 4, "y", { name: "mug" });
    m.drum(null, "brass", [0, 4, 0], 2.1, 0.42, "y", { name: "rim" });
    m.drum(null, "coffee", [0, 4.24, 0], 1.45, 0.4, "y", { name: "coffee" });
    m.pipe(null, "enamel", [[1.6, 3.2, 0], [3.2, 3.2, 0], [3.2, 1.2, 0], [1.6, 1.2, 0]], 0.7, { name: "handle" });
  }],
  spanner: ["a steel spanner, a ring at one end and a jaw at the other", (m, P) => {
    m.box(null, "chrome", [-0.7, 0.2, -3.2], [1.4, 0.8, 6.4], { plain: true, name: "shank" });
    m.ring(null, [0, 0.6, 4], 1.5, 0.9, 1.1, "y", "chrome", { name: "ring" });
    m.box(null, "chrome", [-1.7, 0.05, -4.2], [3.4, 1.1, 1.6], { plain: true, name: "head" });
    for (const x of [-1.75, 0.75]) m.box(null, "chrome", [x, 0.1, -6], [1, 1, 2], { plain: true, name: "jaw" });
  }],
  notebook: ["a blue notebook with a strap and a pencil", (m, P) => {
    m.box(null, "cover", [-2.6, 0, -3.4], [5.2, 0.4, 6.8], { plain: true, name: "back cover" });
    m.box(null, "page", [-2.4, 0.35, -3.2], [4.6, 0.8, 6.4], { plain: true, name: "pages" });
    m.box(null, "cover", [-2.6, 1.1, -3.4], [5.2, 0.4, 6.8], { plain: true, paint: { top: P.panel(1, 1, 3, 2, "tan", false) }, name: "cover" });
    m.box(null, "cover", [-2.8, 0.05, -3.35], [0.5, 1.4, 6.7], { plain: true, name: "spine" });
    m.box(null, "enamel", [1.5, -0.05, -3.5], [0.6, 1.65, 7], { plain: true, name: "strap" });
    m.box(null, "amberwood", [2.5, 0.3, -2.4], [0.7, 0.7, 5], { plain: true, name: "pencil" });
  }],
  pouch: ["a silver food pouch with a green label and a straw", (m, P) => {
    m.box(null, "foil", [-2.2, 0, -2.8], [4.4, 1.6, 5.2], { plain: true, name: "pouch" });
    m.box(null, "foil", [-2.6, 0.5, -3.5], [5.2, 0.5, 6.6], { plain: true, name: "seam" });
    m.box(null, "leaf", [-1.4, 1.4, -1.6], [2.8, 0.35, 2.8], { plain: true, name: "label" });
    m.box(null, "copper", [-0.5, 0.45, -5.2], [1, 0.7, 2], { plain: true, name: "straw" });
  }],
};
module.exports = thing => ({
  about: "loose in a cabin: " + THING[thing][0], particle: "metallic",
  build(m, P) {
    m.mat("enamel", { ramp: ["#5C1418", "#8C2226", "#A83030", "#C8423A", "#E8685A", "#FFC4A8"], b: 3, metal: 0 });
    m.mat("coffee", { ramp: ["#120A06", "#1E120A", "#2E1C10", "#40281A", "#5A3A26", "#7A5236"], b: 2, metal: 0 });
    m.mat("chrome", { ramp: ["#3C444C", "#5F6A74", "#8A949D", "#B8C2CC", "#CBD3DB", "#EEF2F5"], b: 3 });
    m.mat("cover", { ramp: ["#14204E", "#1E3276", "#2C4C8C", "#3E66A8", "#5E88C4", "#A8C4F8"], b: 2, metal: 0 });
    m.mat("page", { ramp: ["#A89C84", "#C4B8A0", "#DAD0BA", "#EAE2D0", "#F2ECDE", "#F8F4E8"], b: 3, metal: 0 });
    m.mat("foil", { ramp: ["#50575F", "#7E868E", "#A9B1B9", "#C4CBD1", "#DCE1E5", "#F4F7F9"], b: 3, metal: 0 });
    m.mat("leaf", { ramp: ["#16351C", "#1F4D27", "#2C6A34", "#3F8A44", "#5FA957", "#8CC873"], b: 3, metal: 0 });
    m.mat("amberwood", { ramp: ["#6E3A0C", "#9A5E14", "#C88420", "#E6A828", "#F7C850", "#FFF2A8"], b: 3, metal: 0 });
    THING[thing][1](m, P);
  },
});
