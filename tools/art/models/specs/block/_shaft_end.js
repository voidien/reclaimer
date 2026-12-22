// The end of a kinetic drum, painted by the distance from the shaft's line, so the drum's four cubes agree: a dark well with an iron track
// under the turning cross (6.2 out), and beyond `rim` the drum's own metal.
module.exports = (rim = 9) => c => { for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) { const d = Math.hypot(u - (c.w - 1) / 2, v - (c.h - 1) / 2); if (d < rim) c.set(u, v, d < 2.9 ? "iron:3" : d < 4.4 ? "pit:0" : d < 5.6 ? "iron:2" : "pit:0"); } };
