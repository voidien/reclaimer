// A throwaway: a dust hopper. Blocks: x and z run -8 to 8, y 0 to 16; one turn a cube, by 22.5 or 45; 16 texels a block.
module.exports = {
  about: "a hopper: an iron frame, a brass-lipped mouth with dust in it, a fan (part) in front that a renderer may turn",
  particle: "andesite",
  build(m, P) {
    m.box(null, "iron", [-8, 0, -8], [16, 3, 16], { name: "base", paint: { sides: [P.rivets({ every: 4 })] } });
    m.box(null, "andesite", [-6, 3, -6], [12, 8, 12], { name: "body", paint: { left: P.grille({ u: 3, v: 2, w: 6, h: 4 }), right: P.grille({ u: 3, v: 2, w: 6, h: 4 }), back: P.lamps(4, 3, 3, { on: 2 }) } });
    for (const x of [-7, 7]) for (const z of [-7, 7]) m.c(null, "iron", [x, 7.5, z], [2, 9, 2], { name: "post", plain: true });
    // the mouth: four brass bars round the dust, the front and back ones between the side ones so no two tops share a plane and overlap
    m.box(null, "brass", [-8, 12, -8], [3, 3, 16], { name: "lip", mirror: true });
    m.box(null, "brass", [-5, 12, -8], [10, 3, 3], { name: "lip front" }); m.box(null, "brass", [-5, 12, 5], [10, 3, 3], { name: "lip back" });
    m.box(null, "andesite", [-6.5, 11, -6.5], [13, 1, 13], { name: "neck" });
    m.box(null, "dust", [-5, 12, -5], [10, 1, 10], { name: "dust" }); m.c(null, "dust", [0.5, 13.2, 0.5], [5, 1, 5], { rot: [0, 45, 0], name: "heap" });
    m.ring(null, [0, 7, -6.5], 3.6, 1, 1.2, "z", "copper", { name: "shroud" });
    m.c(null, "iron", [0, 7, -6.2], [6.4, 6.4, 0.5], { name: "fan back", paint: { front: P.fill("pit") } });
    m.part("fan");                                              // goes to example_fan.json, its middle at [0, 7]
    m.c("fan", "brass", [0, 7, -6.8], [6, 1.2, 0.3], { name: "blade", rot: [0, 0, 22.5] }); m.c("fan", "brass", [0, 7, -6.86], [1.2, 6, 0.3], { name: "blade2", rot: [0, 0, 22.5] });
    m.c("fan", "copper", [0, 7, -6.95], [1.8, 1.8, 0.7], { name: "hub" });
  },
};
