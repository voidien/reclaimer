const { hoop, stub } = require("./_b1.js");
module.exports = {
  about: "the heavy ship engine: a square mount with a shaft socket in its back, a banded iron combustion chamber fed by two bent copper pipes, a deep stepped copper bell with an ember throat. Nozzle +Y, back y 0; the bell ends at y 17",
  particle: "andesite",
  build(m, P) {
    // mount: four pieces round the shaft hole
    m.box(null, "andesite", [-8, 0, -8], [5, 4, 16], { mirror: true, name: "mount", plain: true, paint: { sides: P.band(1, 2, "iron") } });
    m.box(null, "andesite", [-3, 0, -8], [6, 4, 5], { name: "mount front", plain: true, paint: { front: P.band(1, 2, "iron") } });
    m.box(null, "andesite", [-3, 0, 3], [6, 4, 5], { name: "mount back", plain: true, paint: { back: P.band(1, 2, "iron") } });
    stub(m, P, 6, 1.6);
    for (const x of [-6.9, 6.9]) for (const z of [-6.9, 6.9]) m.c(null, "brass", [x, 4.2, z], [2.1, 1.4, 2.1], { name: "corner bolt", plain: true });
    // combustion chamber and its bands
    m.drum(null, "iron", [0, 5.9, 0], 4.8, 4.2, "y", { name: "chamber" });
    m.drum(null, "brass", [0, 4.6, 0], 5.3, 1.1, "y", { name: "band low" });
    m.drum(null, "brass", [0, 7.6, 0], 5.3, 1.1, "y", { name: "band high" });
    // fuel pipes: out of the mount, up past the chamber, into the throat
    for (const x of [-1, 1]) m.pipe(null, "copper", [[6.7 * x, 3.4, 0], [6.7 * x, 8.95, 0], [2.6 * x, 8.95, 0]], 1.7, { name: "fuel pipe" });
    // the bell: narrow throat, then three steps out; the walls inside go dark, the lowest one catches the fire
    m.drum(null, "copper", [0, 9.2, 0], 3, 2.4, "y", { name: "throat", paint: { sides: P.fill("copper:2") } });
    const wall = (top, low) => c => { for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) c.set(u, v, v === 0 ? top : low); };
    hoop(m, "copper", 10, 12.2, 4.7, 1.3, { inner: P.fill("copper:1"), name: "bell 1" });
    hoop(m, "copper", 12.2, 14.6, 6.3, 1.8, { inner: wall("copper:1", "copper:2"), end: P.fill("copper:2"), name: "bell 2" });
    hoop(m, "copper", 14.6, 17, 7.8, 1.7, { inner: wall("copper:1", "iron:1"), end: P.fill("copper:4"), name: "bell mouth" });
    m.drum(null, "copper", [0, 11.05, 0], 3.6, 1.7, "y", { name: "bell floor", paint: { all: P.fill("copper:0") } });
    m.c(null, "ember", [0, 12.1, 0], [4, 1, 4], { name: "fire", paint: { sides: P.fill("ember:1"), top: P.pixels(0, 0, ["2332", "3443", "3443", "2332"], { 2: "ember:2", 3: "ember:3", 4: "ember:5" }) } });
    m.c(null, "ember", [0, 11.9, 0], [4.4, 1, 4.4], { rot: [0, 45, 0], name: "fire edge", paint: { all: P.fill("ember:2") } });
  },
};
