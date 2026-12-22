// A throwaway: a drifting survey buoy. Entities: any size, 2 texels a unit unless density says else, "root" is the bone to hang others on.
module.exports = {
  about: "a survey buoy: an iron drum between brass hoops, a dish on top that sweeps, a thruster below",
  density: 2,
  build(m, P) {
    m.bone("hull", "root", [0, 8, 0]);
    m.drum("hull", "andesite", [0, 8, 0], 4, 7, "y", { name: "drum" });
    for (const y of [5.4, 10.6]) m.ring("hull", [0, y, 0], 4.2, 1, 0.8, "y", "brass", { name: "hoop" + y });
    m.c("hull", "iron", [0, 8, -4.1], [3.4, 3, 1], { name: "eye frame" });
    m.c("hull", "cyan", [0, 8, -4.7], [2, 1.6, 0.5], { name: "eye", paint: { front: P.pixels(1, 1, ["hh"], { h: "cyan:5" }) } });
    for (const x of [-1, 1]) m.c("hull", "iron", [x * 6.4, 8, 0], [5, 0.8, 0.8], { name: "arm" + x });
    m.c("hull", "copper", [-9.4, 8, 0], [1, 5, 3], { name: "sail", mirror: true, paint: { sides: P.coil(3) } });
    m.drum("hull", "copper", [0, 3.4, 0], 2.2, 2.4, "y", { name: "nozzle" }); m.c("hull", "cyan", [0, 2.1, 0], [2, 0.4, 2], { name: "burn" });
    m.bone("dish", "hull", [0, 12.5, 0]);
    m.c("dish", "iron", [0, 12.6, 0], [1.2, 3, 1.2], { name: "mast" }); m.c("dish", "brass", [0, 14.4, -0.4], [2, 2, 1.2], { name: "yoke" });
    m.c("dish", "andesite", [0, 14.6, -1.2], [5, 4, 0.7], { name: "plate", rot: [-14, 0, 0] }); m.c("dish", "brass", [0, 14.7, -2.2], [0.6, 0.6, 1.8], { name: "horn", rot: [-14, 0, 0] });
  },
  anim: { idle: { length: 6, bones: { dish: { rot: t => [0, 40 * Math.sin(t * Math.PI / 3), 0], step: 0.5 }, hull: { move: { 0: [0, 0, 0], 3: [0, 0.8, 0], 6: [0, 0, 0] }, ease: "easeInOutSine" } } } },
};
