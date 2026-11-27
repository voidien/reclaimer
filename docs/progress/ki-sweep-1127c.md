## ki-sweep-1127c: the rest of the known issues rechecked, twelve lines brought up to date (2026-11-27)

Docs only. The second half of the stretch's sweep of `docs/known-issues.md`: every line of "World, flight and dust", "Held bodies", "Body", "Ships and stations", "Remote control", "Black holes", "Block wear", "CC", "Earth", "Extension points", "Tests and tools" and "Still to look at in a running game" read against the code at 351b66b3d by four read-only agents, each line's cited classes checked for commits since the recheck of 2026-11-23. About 150 lines: all but the ones below still stand as written, and none had been fixed without its line going.

- **Brought up to date:** the two pocket lines (the owner's answer was the hint, built 8a2f6e9d0: `client/hold/BoxedIn`; the trap itself is unchanged); the far rock's kind (the Rock and ore page and the echo's dust name came since); the two sneaking uses out of a flying body's reach (the calls named rightly; the owner's Later); the warm server's reset list (`FarRocksGameTests` joined); the stale-config list (`heater.fuelTicks`); the art page (its ticked-row commands do run in node since f3d3f2ea5).
- **Names put right:** `FlightAttitude.rollToward`; `RockJoints.isRock` and `AsteroidTugBlockEntity.ROCK_NAME`; the Anchor's `holds()`; "about seventy" static collections.
- **Gone:** "A survival run with nothing stood in by command" (Still to look at): the vrfirst6 replay was played from a fresh spawn to the Starship milestone with nothing given or set by command (playtest-first-hours, replay-1125b to replay-1125d).
- **Fixed in its own PR:** the hull over a glass roof (`hull-shade-past-world-blocks`).
- **Small fixes the agents named, not built here** (each its own PR if taken): the scanner's cloud lookup once a tick (`PerTick`); a held stalactite that falls when a generator lights; landing cover for horses, llamas and camels; `AsteroidTugBench`'s settings put back in an `@AfterBatch`; a test that a worn vessel taken apart keeps its wear; an enum default in the stale-config snapshot; `/vrphoto scale` saying the scale it got; the in-a-block screen for a held body's own eyes; the held view's roll after the orbit camera's turn.

Not seen in a client: docs only.

Known issues: none new.

## Ideas for the owner
- (agent) **`/vrphoto fields` says which pose placed each field** (own view or the server's place): the client check a held-bodies line asks for would be one command.
- (agent) **`debug held` and the photo facts print a push from outside a held body's walk,** as `debug flight` does for flight since today.
- (agent) **A GameTest pinning a solar flare's harm per second on a Mech in the open:** the flare can kill alone and nothing holds the owner's number.
- (agent) **The body's and the Helper Drone's charging read raw sky light,** not the 8-block shade rule the panels got on 11-26 (`Sunlight.lit`): a lone block high overhead costs a body a fifteenth of its charge and a panel nothing. The owner's answer was "one rule for all sunlight".
- (agent) **`scene bigring` waits for 6 chunks where its test found 8 are needed** (`SceneArrival.BIG_RING_RADIUS`).
- (agent) **The black hole's edge takes a shell whose wake fails again every tick and logs each time:** log once a body.
- (agent) **A snapshot of the client config's defaults,** as the common config has: `ConfigStale` skips the client config whole.
- (agent) **Close the watch on the Aeronautics thruster tests:** fourteen green full CIs in a row since 2026-11-23.
- (agent) **Lines that record what `javap` showed inside Sable's jar** (random ticks in a plot, the plot's block codec): one agent asked whether that sits within the owner's rule on Sable; the design docs have such facts since 11-11.
