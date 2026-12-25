// A round stool half a block high: a padded seat on a brass post, a broad foot that holds to the deck and a ring for the feet.
module.exports = {
  about: "a round stool: a padded leather seat, a brass post, a foot ring and a broad iron foot", particle: "brass",
  build(m, P) {
    m.mat("leather", { ramp: ["#2A160E", "#44261A", "#623828", "#804E38", "#A06C50", "#C09074"], b: 3, metal: 0 });
    m.drum(null, "iron", [0, 0.5, 0], 4.5, 1, "y", { name: "foot" });
    m.drum(null, "brass", [0, 3.4, 0], 1.2, 5, "y", { name: "post" });
    m.ring(null, [0, 2.6, 0], 3.2, 0.7, 0.7, "y", "copper", { name: "foot ring" });
    for (const a of [0, 1]) m.c(null, "copper", [0, 2.6, 0], a ? [6, 0.5, 0.6] : [0.6, 0.45, 6], { plain: true, name: "spoke" });
    m.drum(null, "iron", [0, 5.75, 0], 4.2, 0.6, "y", { name: "seat plate" });
    m.drum(null, "leather", [0, 7, 0], 5, 2, "y", { name: "seat" });
  },
};
