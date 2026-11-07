## UI 5.2b: the prograde marker, and the vertical speed on Earth (2026-11-07)
- The plan's 5.2, second part. While piloting, the centre slot shows where the ship is going: `client/hud/ProgradeLayer` (layer `void_reclaimer:prograde`, over the crosshair) turns the velocity the Helm already sends (along the Helm's forward, right and up) back into the world with the ship's pose as drawn (`ship/Prograde.world`, pure), and projects it with `ScreenProjection` like the markers. No new network data.
- A ring with a dot and three fins, 11 px square. While the way is behind the camera, the retrograde instead, the ring crossed through. Off the screen it waits at the edge in its direction, dim (24 px from the sides, 72 from the bottom, as the markers). Nothing under 0.1 b/s. Hidden by F1 and F3, and by id (`hud.hiddenLayers`).
- On Earth (`void_reclaimer:ruined_earth`), a new pilot row above the speed: "Vertical +1.2 b/s" (short "VS +1.2"), the world's up part of the same velocity, "0.0" when level.
- Checked: NeoForge 21.1's `Camera.setup` puts the event's roll into the camera's up and left vectors, so the projection already follows the ship view's roll (rule 5).
- Tests: `ProgradeTest` (the Helm's axes back into the world, a nose-up ship climbs at its forward speed, which way is ahead, the vertical speed's format), `ProgradeLayerTest` (both marks square, mirrored, different), `HudShortFormsTest` (the "VS" short form fits GUI 320; the test's font table now knows + and -), `HudSlotsTest` (the pilot stack one row taller). A grouped fault (no pose, `>` for `>=`, no level band) was caught: 3 failed.
- Seen in the client (vrui1, `scene ship`, `debug sit`): no marker at rest; after W the ring sits on the crosshair at 6.8 b/s; after D it moves right; off the screen it waits dim at the edge.
- **In-game checklist:** sit at a Helm, press W: the ring shows on the crosshair; press D: it slides right; look back with Free Look: the crossed ring shows; on Earth at a Helm, "Vertical" reads + climbing and - sinking.
- Still to come in 5.2: the vessel's name and docked state (5.2c).

## Decisions pending (for the owner)
- **The prograde marker's look** (made without the owner): a ring with a dot and three fins, as flight instruments draw it, and the retrograde a crossed ring, both cyan like the pilot's rows; off the screen it is pinned to the edge, dim, rather than hidden, so a pilot always knows which way the drift goes. Hidden under 0.1 b/s.
- **Its own layer id `prograde`** (made without the owner), so a player can hide it and keep the attitude box (`pilot`).
- **The vertical speed** (made without the owner): only in `ruined_earth`, always while on a ship there, normal colour (no warning colour for a fast sink yet: there is no ground-distance data to judge it by).

## Known issues
- (Fixed 2026-11-07, `docs/progress/fix-joml-rotation-x.md`: both tests use `rotateX`, and `QuaterniondRotationXTest` guards it.) In JOML 1.10.5 (Minecraft's), `Quaterniond.rotationX` sets z where it should set w, so it is a half turn about a tilted axis, not a turn about X; `rotationY`, `rotationZ`, `rotateX` and `rotationAxis` are right. The main code doesn't use it; `BodyBoxesTest` (line 161) and `BodyBoxesResolveTest` (line 159) do, for a box "tilted 45°", so those two tests check a different box from the one they describe.
- In vrui1 the scene ship kept rolling at the Helm with the RCS lock on and no roll key held (roll -63, -127, -33 over a few seconds), its RCS thrusters at full throttle; it had hit other ships first. Not looked into.
