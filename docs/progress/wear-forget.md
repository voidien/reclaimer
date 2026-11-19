## 2026-11-19: gathered wear is forgotten as a player leaves
A known issue from module wear (2026-11-13, `docs/known-issues.md`): `Wear` gathers each player's wear on each section and module until it reaches a 1% step, in two maps (`GATHERED`, `GATHERED_MODULES`) that were never cleared. In a singleplayer game the integrated server stops and a new one starts in the same JVM, so what one world gathered under a step carried into the next world opened, and the warm GameTest server kept it from run to run.

- `body/Wear` is an event subscriber now: a player's gathered wear goes as the player logs out (`onLogout`), and all of it as the server stops (`onServerStopped`). `Wear.gathered(player, socket)` reads what is gathered on a section, for tests and readouts. Under a step it is at most 1% of one part, so nothing a player could see is lost.
- `gametest/WarmRuns.SESSION_STATE` names `body.Wear`, as `WarmRunsTest` asks of every class with a listener of the server's stop, so a warm run begins with none gathered.
- `SectionCareGameTests.wearGatheredUnderAStepIsForgottenAtLogout` (new): wear under a step is gathered and takes no step; once the player is removed through the player list it reads 0.
- The known-issues line is gone whole. Its other half, "`Wear.lastThrust` reads section condition only, not a thruster module worn to 0", can't happen in play: only G-force (down to 50%) and a black hole's inner band (thruster modules keep `FLOOR_FROM_USE`, 1%) lower a module's condition, so a thruster module reaches 0 only by the debug command `/void_reclaimer wear <player> 0`.
- `docs/design/body.md` ("Wear") says so.

Not seen in a client: nothing on screen changes; the test covers the logout, and the server stop is the same two lines run by every warm run.
