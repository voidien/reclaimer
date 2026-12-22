// The Diver's Brass Trim: a bone for the module `brass_trim`, in the Diver's own page units (entity/_diver_page.js) and measured from the pivot of its
// chest bone. Its rig names it (`part` in body_rigs/diver.json). Shared code, not a model: `require("./_brass_trim_diver.js")(m, P)` in the trim's build.
const F = 0.62 / 0.68, HIP = 9;                              // what one of the page's units is in the file's, and the height its chest turns about
module.exports = (m, P) => {
  const bone = m.bone("brass_trim_diver", "brass_trim", [0, 0, 0]), free = "it lies on the body's plates", at = ([x, y, z]) => [x * F, (y - HIP) * F, z * F];
  const c = (name, mat, p, size, o = {}) => m.c(bone, mat, at(p), size.map(v => v * F), { name, free, ...o });
  // a belt round the barrel, shut by a plate in front
  m.ring(bone, at([0, 12.1, 0]), 5.55 * F, 1.5 * F, 0.5 * F, "y", ["brass"], { name: "belt", free, plain: true });
  c("plate", "brass", [0, 12.1, -5.95], [3.6, 2.6, 0.7], { paint: { front: P.fill("brass:4") } });
  c("stud", "copper", [0, 12.1, -6.35], [1.5, 1.5, 0.5], { plain: true });
  // two braces from the belt up to the collar, with a bolt at each foot
  for (const x of [-3, 3]) { c("brace", "brass", [x, 13.7, -5.35], [1.2, 2.6, 0.6]); c("bolt", "iron", [x, 12.1, -5.95], [0.9, 0.9, 0.5], { plain: true }); }
};
