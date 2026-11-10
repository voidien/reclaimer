## Spin gravity 5.1: the pull on loose things (2026-11-10)
Held bodies plan, Phase 5 (the owner's order on "Stretch Calls 11-10b": G1, G2, then spin gravity as time allows), part one of two. A ship turning faster than config `gravity.spinThreshold` throws the loose things inside its bounds outward from its axis: the spin squared times the distance from the axis, up to normal gravity, no Coriolis.

- `space/SpinGravity` (pure): `pull(spin, centre, at, threshold)`. `space/SpinFields.pull(level, at)`: every ship whose bounds hold the place, its angular velocity from Sable's `RigidBodyHandle`, its axis through the centre of mass. `GravityFields.pull` adds it, so `ZeroGravity.update` pushes mobs, items, XP and parked shells. Config `gravity.spinThreshold` (0.1 rad/s).
- Server only. No saved data, no packet, no new extension point.
- Files (workflow rule 2's list, written here because the stretch was unattended): `space/SpinGravity`, `space/SpinFields`, `space/GravityFields`, `Config`, `SpinGravityTest`, `gametest/SpinGravityGameTests`, `docs/design/world-and-dust.md`.
- Tests: `SpinGravityTest` (straight out and growing with distance, four times for twice the spin, a tilted axis, the threshold and the axis itself, the cap); `SpinGravityGameTests.aSpinningShipThrowsWhatIsAboardOutward` (X 335_400: nothing at rest, thrown outward when spun, nothing above the bounds).
- Faults caught, three of three: `GravityFields.pull` without the spin, a pull under the threshold, a pull along the axis.

## Known issues (spin gravity)
- **A body on thrusters does not feel it.** A player's move is its client's, and a client reads no spin pull yet. Part two: the spin from `ShipMotion` history on the client.
- **Nothing is held by it.** A mob thrown to a ring's rim is pressed against it but not held in the ship's frame, so it does not walk the rim as a floor. Part two: a pull for `Holds.pulls` whose up points at the axis.
- "Inside its bounds" is Sable's world-aligned box round the ship: wider than a tilted hull, so a loose item just outside a tilted spinning ship is pushed too.
- Each pulled entity asks Sable for the ships at its place every tick. Not measured on a busy world.
- Not seen in the client.

## Decisions pending (for the owner)
- **The slowest spin that makes gravity.** Default taken: 0.1 radians a second (about one turn a minute), config `gravity.spinThreshold`. At that speed a ring 30 blocks out gives about 1% of normal gravity; normal gravity at 30 blocks needs about 1 radian a second (ten turns a minute).
- **May spin gravity throw the loose things on any spinning ship, a tumbling wreck or a small fast drone-ship too?** Default taken: yes, every ship over the threshold. The other way is a block that switches it on for its ship (a "spin hub"), which would also give it a recipe and a place in progression.

## Ideas for the owner
- **`debug spin`:** a readout of the ship you are in: its spin in radians a second and turns a minute, its axis, and the pull where you stand. It would make ring stations quick to tune.
