## Known issues: the ring's spin reading, narrowed (2026-11-10)
A look in the client at the open note "`debug spin` read the ring at 1.35 rad/s against the 1.5 it was given". No code change.

- On `scene boots` the ring reads 1.500 rad/s, steady, for as long as watched: with its pig aboard, after the pig is removed, and after `debug spin 1.5 z`. A Mech hovering inside it with thrusters on (not held) leaves it at 1.500 to 1.501.
- So the earlier 1.35 came with a Mech taken onto the rim. A body pushes vessels, and a 7-block stone ring is light beside a Mech: the likely cause is the Mech's landing or standing costing the ring a tenth of its spin, which would be the physics as built, not a fault of the readout. **Not confirmed:** in this session the headless client's X key did not switch the thrusters off, so the Mech was never taken.
- To finish it: on `scene boots`, Mech preset, survival, thrusters off, drift to the rim, and read `debug spin` before and after `debug held` says held. If the spin falls at the moment of landing and then stays, it is the push.
- Still open beside it: a held Mech standing still on the rim reads 0.018 b/t into the floor in `debug held`.

### Decisions pending (for the owner)
- **Should a body standing in a spinning ring slow it?** Today a heavy body can (if the reading above is the push). Default: leave it as built. A held body could be made weightless to the vessel that holds it, so a ring keeps its spin whoever boards: say if you want that.
