# Hit boxes for big bodies

The owner's decision (2026-11-01): every big body, meaning the Ship, Shuttle and Titan, gets several small boxes along its model that turn with it. They hit blocks, ships and other bodies. A turn into something pushes the body away, and stops if it is still blocked. The view turns at once, and big bodies turn with weight. This replaces the rule against custom hit boxes for big bodies once built.

This is the plan from the old PC's reading of the code and the Sable 2.0.6 jar, checked by the spike below, with what has since been built marked in the list of steps. Costs are estimates unless they say measured.

The owner's further answers: a portal takes a Shuttle, while Ships and Titans stay in orbit. Thrust follows where the body points. Helper drones steer around big bodies. Wanted with this: a test that boxes match the model, a collision event with speed and contact, bodies pushing ships they hit, and debris rocks on the same collision code.

**Built so far:** the data and the pure maths (`api.body.HitBox`, `Socket.boxes`, `body/BodyBoxes`) with the Ship, Shuttle and Titan lists; flight reads them through `body/BoxCollision` and `body/BodyTurning`, which stop a body at blocks, ships and other bodies and turn it with weight. What is left is at the end of the list of steps.

## How it works
- **Hook:** `ThrusterFlight.travel`, between `step` and `move`, calls `BodyBoxes.resolve(body, blocks, velocity)`, with every block within the length of the velocity of the boxes. No mixin is needed, and it can't clash with Sable's `@Redirect` on `collide`. Collision is client side today: `LivingEntityTravelMixin` runs only for the local player, and the server's `handleMovePlayer` re-runs `move` with the vanilla box only. Creative vanilla flight stays boxless.
- **Own box test:** vanilla's `collideBoundingBox` sweeps axis-aligned boxes, so it can't handle boxes that turn. We write a pure box-against-box test of about 60 lines, unit-tested in `fastTest`. A world block is the same test with no pose, so blocks and ships share one path. `resolve` sweeps each pair: it works out when the gap on each axis closes, so the contact is exact, the axis that closed last is the one the move loses, and a thin block can't be stepped over. Each step is swept, so the 0.5 block limit on a step isn't what stops a fast body. Against a wall it costs under 10%, and no test can tell it is there.
- **Ships:** `SubLevelEntityCollision.collide` reads the vanilla box and changes entity state (kicking, tracking sub-level, ground flags, step-up), so it can't be called per box. Leave it for the vanilla box. Use the public pieces: `SableCompanion.getAllIntersecting(level, bounds)`, `SubLevelAccess.logicalPose()`, `lastPose()`, `boundingBox()` and `Pose3d.transformPositionInverse`. Turn each box into the ship's plot frame, read blocks there, and turn the push back.
- **Other bodies:** `level.getEntities(player, union, Player or BodyHost)`, then box pairs after a quick union check. Each client moves itself out. A small body counts as one box, its vanilla box. `BodyHost` needs its pose read from its own yaw and pitch.
- **Heading:** `body/BodyHeading` (yaw, pitch and a roll, positive to the right as a flight roll is) steps toward the view at the top of `travel` by the shortest rotation between the two whole turns (`rotation`, a slerp; `degreesTo` is that rotation's angle), with yaw, pitch and roll arriving together; so a view that loops over the top with the free mouse turn, its yaw and roll turned half round, is followed over the top rather than spun round the nose (2026-11-09). The view's flight roll is part of the view it follows (`BodyTurning.turn`), and the boxes are placed by the whole turn (`BodyHeading.rotation`), so a rolled big body's boxes roll with it. The server has the roll from the client: `BodyHeadingPayload` carries the heading's roll while it lags and the view's roll while it doesn't, kept in `BodyTurning.Heard` (a rolled body that caught up still tells it once a second), and the roll a lagging body claims is held to its turn rate with the yaw and pitch. Thrust follows a big body's heading, its roll too (`ThrusterFlight.attitude`). The rate is `factor × turn rate ÷ mass`, so weight scales it; the owner's numbers for a half turn are Shuttle 1.5 s, Ship 4 s and Titan 12 s, set by the turn rates of their sections. A body moved more than 16 blocks in a tick starts again at its view. Screens that pose a body say so (`BodyRenderer.setPosed`). The Drone and the Mech stay 1:1. **The mouse turns a big body itself (2026-11-09, the owner's answer: big bodies act just like ships, Space Engineers style; client config `camera.craftMouseTurn`, on by default):** the mouse asks the view to turn, the view gets the body's turn rate for the time since the mouse last turned it, and what the mouse asks past that is dropped, not remembered, so a Titan needs long sweeps (`body/CraftTurn`, pure; applied in `ClientFlightRoll.turn`). The view is then fixed to the body: the heading goes straight to it with no easing (the transient `direct_turn` attachment, which the client sets from the option; `BodyTurning.turn`), and a view whose body is held back by a block or a ship gets no further ahead of it than three ticks of turn, though it may always turn back. Off, the view turns freely and the body follows, eased, as before. Where we differ from Space Engineers: the rate comes from the body's sections and mass, not from gyroscopes. Free look on a held key (Left Alt) is built for bodies as it was for the Helm (`docs/design/body.md`, Orbit camera).
- **Turning:** `BodyHeading.turn` builds the boxes at the next heading and asks `BodyBoxes.turnPush`. The pushes are taken one at a time, deepest first, each from where the last left the body, up to four of them and 0.25 blocks a tick in all, to stay inside `checkSpeed`'s 1.5 tolerance. They aren't added up at once, because that counts one wall once for every block of it. A push more than 120 degrees from the pushes so far means wedged. If the whole step can't clear, half of it is tried, then a quarter and an eighth, because a long body's nose swings much further than it turns: a basic Titan's moves about 0.7 blocks a tick at full rate, so without this it would stop dead at a wall and never push off it. If no share fits, the heading stays and the view keeps going. The push is a move, not a speed, so it must not reach `deltaMovement`.
- **Never trap:** a box that starts a tick inside something (a bigger chassis fitted in a tunnel, a spawn, a shell unfolding) can go no deeper into anything than it started. The depth is per box, not per block: a per-block rule traps a body too big for a tunnel, because the next wall block ahead wasn't overlapping at the start. A hair of overlap from rounding gives only a hair of room, so it opens no way through a wall. Going that deep into something new is allowed, which is how a body leaves the tunnel at all. A box buried in solid rock can't cross the block grid along its thinnest axis, because its depth rises and falls with the grid there, but it can leave along the others. A body with buried boxes thin on all three axes can stick, and step 8's teleport covers that. Until step 6, the view turns the body at once, so turning into a wall gives a box as much room as it turned in.
- **Server:** a heading payload while turning, and while rolled the view's roll once a second and on each change, clamped to the rate × 1.5 per tick and synced to trackers for rendering. Every 10 ticks it runs the same overlap test, and deep overlap held for 2 seconds teleports back, like `checkSpeed`.
- **Cost, estimated for a Titan:** 19 boxes. Skipping empty chunk sections makes open space about 100 cheap checks. Against a rock wall, perhaps 8 touching boxes × 200 solid blocks = 1,600 tests, about 0.3 to 0.5 ms a tick on the client. **Measured for `resolve`:** a Titan against a wall of 9,963 blocks takes 0.8 to 1.6 ms a tick, turned or not, at speeds up to the Helm cap, and 0.03 ms with 300 blocks out of reach. That was on the old PC, in a unit test, and doesn't include reading the blocks. A turn takes 1.4 ms with the nose on the same wall, and 3.7 ms wedged between two walls of 6,700 blocks, where every share is tried. It runs only while the heading is off the view.

## Boxes as data
On `Socket`, so a removed section loses its boxes, and the chassis is already synced and common:

```json
"boxes": [{"at": [0, 13.5, 14], "size": [14, 8, 14]}]
```

`at` is right, up, forward from the feet, and `size` is width, height, length. Store them at scale 1, multiplied by the size class scale, like `cockpit`. The tables below are at body scale, so divide by the scale for JSON. Optional, default none, with a row in `extension-points.md`. The model turns about the feet and then rises by `originHeight`, so `at` must include that: the Shuttle's up is 0.5 lower, as noted.

**Titan (19 boxes), scale 8, measured** (right is the pilot's: `_l` sockets are negative. Measured as GeckoLib draws the cubes, turned ones included.)

| Socket | at (right, up, forward) | size |
|---|---|---|
| saucer | 0, 13.5, 14 | 16, 8, 32 |
| saucer | ±12, 13.5, 14 (2) | 8, 8, 22 |
| bridge | 0, 18, 14 | 4, 1.2, 4 |
| neck | 0, 11, 0.8 | 3, 3, 10 |
| neck (hull `root`) | 0, 5.25, -17 / -7 / 1 (3) | 10, 10.5, 10 |
| bay_door | 0, 5.5, -23.5 | 6, 5, 3 |
| pylon_l, pylon_r | ±4.75, 10.9, -16 and ±9.25, 16.6, -16 (4) | 4.5, 5.7, 4 |
| nacelle_l, nacelle_r | ±11, 19, -26.5 / -17 / -7.5 (6) | 5, 5, 10 |

**Shuttle (14 boxes), scale 2, measured, then 0.5 lower for the pivot**

| Socket | at | size |
|---|---|---|
| body | 0, 2, 2.5 and 0, 2, -2.5 | 4.2, 3.9, 5 |
| nose | 0, 1.8, 6.4 | 3.6, 2, 2.8 |
| dome | 0, 4.25, 2.4 | 2, 0.7, 2 |
| aft | 0, 2.5, -5 | 5, 3.4, 2 |
| nacelle_l, nacelle_r | ±5, 1.25, -4.7 and -0.2 (4) | 1.6, 1.5, 4.6 |
| strut_l, strut_r | ±3.25, 1.75, -1.6 | 2.5, 0.5, 1.5 |
| strut_l2, strut_r2 | ±3.25, 1.75, -3.6 | 2.5, 0.5, 1.5 |
| ridge | 0, 4.12, -1.8 | 1.5, 0.5, 5 |

**Ship (29 boxes), scale 3, measured.** 21.4 long, 17.6 wide, 7.8 tall, from the rig's pivots and each section's model as they are drawn. `BodyBounds` and `/vrphoto handling` read 15.4, because a composed rig's box only reaches each section's pivot, so don't size anything from them. `up` is from the feet, with the rig's origin 2.7 above them. `wing_port` and every odd numbered pair member are on the pilot's left, and the keel is the rig's own frame, not `ship_keel`. The RCS clusters have no box: they sit inside the keel and bow.

| Socket | at | size |
|---|---|---|
| keel | 0, 2.815, -2.44 | 3, 1.35, 10.88 |
| bow | 0, 2.915, 7.97 | 3.56, 1.75, 9.94 |
| bridge | 0, 5.42, 1.66 | 1.68, 3.94, 2.68 |
| hull_1 to 6 | ±1.265, 2.69, 2.25 / 0.75 / -0.75 | 1.41, 1.1, 1.5 |
| wing_port, wing_starboard | ±5.365, 2.69, -2.865 | 6.89, 0.54, 7.39 |
| nacelle_1 to 4 | ±1.5, 3.265 and 2.135, -5.065 | 1.34, 1.05, 6.75 |
| hardpoint_1 to 6 | ±2.3, 2.325, 2.25 / 0.75 / -0.75 | 1.22, 0.37, 0.38 |
| cargo_1 to 4 | ±0.75, 1.555, 0.77 and -0.35 | 1.12, 0.89, 1.08 |
| mast_port, mast_starboard | ±1.125, 3.97, 0 | 0.57, 1.78, 0.56 |
| dorsal_spine | 0, 4.53, -2.435 | 0.56, 2.9, 5.63 |
| ventral_fin | 0, 0.97, -3.095 | 0.56, 2.72, 3.57 |

## PRs, each working alone
0. **Spike, done 2026-11-02, code not kept.** A client command probed a grid of points round the player through `SableCompanion.INSTANCE.getAllIntersecting` and `logicalPose().transformPositionInverse`, then read `level.getBlockState` at the plot position, against a real 5 x 5 ship made with `/sable assemble connected`:
   - No ship before assembly, one after. All 25 blocks read on a level ship, and again after a restart. On a ship tilted with `/sable teleport @e x y z 45 30`, 24 of 25 were hit by the world-aligned sample grid, which is the grid landing unevenly on a tilted plate.
   - About 0.2 µs a point at 15,625 points (2.5 to 3.5 ms) and 0.07 µs at 274,625 (18 ms). That covers looking up the block, so the estimate of 1,600 tests a tick stands.
   - The Ship is about 21 long and 18 wide on the 16-block floor grid, which matches the rig pivots. `BodyBounds` read it short then; it now measures each section's model, and reads 21.4.
   - Not answered: whether a body resting on a deck jitters (`trackingSubLevel`). That needs real collision, so it falls to PR 4.
1. **Data:** `Socket.boxes`, the built-in lists, a pure `BodyBoxes` pose, a common copy of the turn maths, and unit tests. No behaviour change.
2. **Debug view (done, `debug/BoxOverlay`):** in the `overlay` group (`O`, `/vrphoto overlay`). `DebugShapes.box` takes eight corners, so turned boxes draw correctly. Green free, red touching, plus a heading line. Update `docs/debug-commands.md`. It comes early because it proves the data before anything can block a player.
3. **Blocks (done, `body/BoxCollision`):** `BodyBoxes.resolve` as pure logic, with sub-steps of at most 0.5 block and the never-trap rule (done). Next, reading the blocks and calling it in `travel`, with the client checks.
4. **Ships (done, `BoxCollision.ships`).**
5. **Bodies (done, `BoxCollision.bodies`).**
6. **Heading (done, `body/BodyTurning`):** the renderer draws it and thrust follows it. Syncing it to the server is step 8.
7. **Turn test, push and stop (done, `BodyBoxes.turnPush`, `BodyHeading.turn`):** called in `travel`.
8. **Server checks:** the heading is heard (done, `BodyHeadingPayload`, `BodyTurning.heard`, `ModAttachments.BODY_HEARD`, synced to everyone but the flying client, so others draw it and stop at it). The overlap check runs every 10 ticks (`ServerFlightHandler.checkOverlap`): a body 0.5 blocks or more into something for 2 seconds goes back to where it was last clear, and a body that has never been clear here, such as one fitted in a tunnel, is left alone. The speed check allows for a turn's pushes.

10. **Bodies and ships push each other (done, `ship/ShipPush`, `BodyTurning.shovedBy`):** a big body stopped by a ship reports the speed it lost, and the server finds the ship by its own boxes and passes the speed on as a hit that doesn't bounce, so a ship never ends up faster than the body. A block on a ship carries its ship's motion (`BodyBoxes.Box.speed`), so a body stopped by it keeps the hull's speed along the contact, and what it lost is the closing speed. A ship that moves into a still big body shoves it, up to `MOST_PUSH` a tick, and an overlap too deep for one tick is worked off over several. One unit of body mass counts for `bodyPushMass` of a ship's.
9. **Helper drones (done, `BoxCollision.bigBodiesNear`):** a drone looks for big bodies every 10 ticks and treats their boxes as blocks, so a parked Titan is flown round like a wall. A body flying into a drone doesn't stop for it, and the drone leaves straight towards its target as it does from inside a block.
11. **Turned boxes for held bodies and any up (held bodies plan step 3.1, done as maths only):** `BodyBoxes.place` takes a whole turn (`Quaterniondc`), not only a yaw and a pitch, and `BodyBoxes.turn(boxes, by, about)` turns placed boxes as one, so a body can be stood along a frame's up or rolled. `BodyBoxes.Moved.normals` says which way out of each thing a move met, and `grounded(up, steepest)` whether it came to rest on something it can stand on with that up. A held body off its face's axis moves by them (point fields and curved ground, step 3.2c, `space/hold/TurnedSweep`); big bodies aboard (Phase 6) will too. A rolled flyer's boxes roll with it (2026-11-09: the heading's roll, from its client; `TestScenesGameTests.aRolledBigBodysBoxesRollWithIt`).
12. **Big bodies aboard (held bodies plan Phase 6).** 6.1a, done as maths only: `space/hold/BigBoxes.stand` places the boxes in a frame's coordinates, upright along its up and turned by the body's yaw there only, so the body stands flat on its deck; `fits` says whether it is whole inside a field and clear of blocks, the rule for holding one (the page's `big-fit`, unanswered: its first option). 6.1b part one, done: a hold made with `Holds.holdParked` is a big body's (`Hold.yaw`, the way it pointed when taken, laid onto the face by `BigBoxes.yaw`; NaN for a body of one box). `Holds` moves it by its boxes (`bigSweep`, through `TurnedSweep`'s list sweeps): flat on its face's axis whatever the field's exact up, among its ship's blocks and the world's, pushed out of the world's as any held body is, with no step, no walk, no jump and no climb, on the client's own move and the server's measure of it alike. The yaw rides in `HeldStatePayload` (a flag bit and a float, sent only for a big body) and in the saved hold (`yaw`, optional), so a client sweeps the same boxes and a parked body comes back parked. A body whose boxes are gone since it was taken stops being parked: the server takes its yaw away and says so, and it is held as one box from there. 6.1b part two, done, the rule: X switches any body's thrusters off (`ThrusterFlight.hasSwitch` is true for all; boots still need legs or a Mag Boots module, `hasBoots`), and `Holds.decide` parks a body with hit boxes whose thrusters are off or has no thrust, in plane fields only (`flat`; never by boots or spin), when its size class says `parks_aboard` (the Shuttle's; data, so the Frigate and the Titan are a line each later) and `parkLift` finds it a place: `BigBoxes.fits` against the ship's blocks, the world's and the frame's plane fields, where it is or up to half a block higher (`PARK_LIFTS`, so one hovering low is still taken). The fit is asked only at the take, so a parked body resting a hair deep in its deck is not dropped each tick; it is kept while its frame stays the same and let go when the thrusters come on. A big body is only ever parked: one that doesn't fit, or whose class doesn't park, flies or drifts and is never held as one box. 6.1b part three, done: a parked body points where its frame carries it. `Holds.parkedHeading` is the turn its boxes stand by (`BigBoxes.turn`) carried out by the ship's pose and read back as a heading (`BodyHeading.of`), and `BodyTurning.of` answers with it before anything else, so what flies into a parked body, the box overlay and the nose all meet it where it stands, whatever its view does. It is drawn the same way (`HeldClient`: the whole frame's turn, then its parked yaw, no pitch). Let go, it keeps that heading (`BodyTurning.resume`: the flying client's turn starts there and the server takes it as the last word heard) and turns to its view at its own rate; one that is let go and doesn't fly drops back to its view. Next: the Frigate and the Titan and its halves later (6.2).

## For later
- **If collision costs too much:** merge the Ship's tiny boxes first. 10 of its 29 are hardpoints and cargo bays, at the cost of a removed part keeping its box. Measure with real timings before doing this.
- **Titan separation:** boxes follow sockets, so they split cleanly, except the hull's three, which live on `neck` because the rig's `root` does. The drive half needs those to go with it.

## Colossus (planned, 2026-11-11)
The owner's answers for the Colossus (`docs/design/body.md`, "Colossus"): **one box, as the Mech**, and **turns with weight, like the big bodies**. Nothing is built. What the two answers mean together, to settle before the build:
- **One box** is the vanilla box at scale 5: 3 blocks wide and deep, 9 tall, upright and axis-aligned. It never turns, pitches or rolls, so it needs no box list, no `BoxCollision` pass and no server overlap check, and vanilla walking, step-up and deck riding work as they do for the Mech.
- **Turning with weight** today lives in `body/BodyTurning`, which runs for bodies with a box list. A one-box Colossus needs the lagging heading without the boxes: the heading steps toward the view at a rate from its stats, and nothing pushes back, since a square upright box sweeps nothing when it yaws.
- **What one box misses at this size:** the arms and anything held out past 1.5 blocks from the centre pass through walls, and in zero-g the box stays upright while the model pitches with the view. The Mech has both gaps already; at 2.16 blocks tall they are not seen, at 9 they would be.
- **The owner's answer (2026-11-11, row `n1111h-colossus-box`): one box, plus boxes for the arms only.** So the Colossus keeps the vanilla box for its trunk and legs (walking, step-up and deck riding stay the Mech's), and its arm sections carry `boxes` as a big body's sockets do (`Socket.boxes`), turned with the heading. To settle in the build's file list: the arm boxes go through `BoxCollision` with the trunk left to vanilla (today a body is either all vanilla or all boxes); whether an arm box stops the body or only the turn; and the server's overlap check for the arm boxes alone. The nose-down gap stays, as on the Mech.

## Not confirmed
What `OrientedBoundingBox3d.sat` returns, jitter on a deck, `MergedMassTracker`, how `ShipOverlay` is wired in, and timings for the full collision pass.
