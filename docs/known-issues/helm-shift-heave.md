area: Ships and stations (Sable, Aeronautics, the ship layer)

At the Helm, a Shift+key binding (the Ore Prospector's Shift+K) still heaves the ship down for the ticks between Shift going down and its key going down, as flight still thrusts for them (`client/input/ShiftThrust`): about 2 to 5 ticks at a typical chord. And while Leave Seat is unbound, Shift+K with no other axis held still gets the pilot up, as Shift alone does: the getting-up rule reads the raw Shift, and the server dismounts on the first sneaking tick, the chord's lead included. (`helm-shift-heave`, 2026-12-03)
