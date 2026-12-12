## HUD: the Orbital Computer's passes row never reads "Infinity" or a minus (2026-12-12, orbit-passes-finite)
Found in the stretch's batch client look (look-batch-1212b), by a giant rock: falling in, the row read "PASSES 0-InfinityM b, HITS" (an unbound path's farthest pass is infinite, and `PilotHudLayer.compact` printed it as "InfinityM"); at rest against the rock it read "PASSES 0 TO -46 b OFF THE ROCK" (the closest pass was clamped at 0, the farthest was not).
- `client/hud/OrbitalComputerLines.passes`: a path that falls in with no finite far point gets a row of its own naming only its closest pass, `hud.void_reclaimer.orbital.falls_straight` ("PASSES %s b OFF THE EDGE, FALLS IN"; mid "PASSES %s b, FALLS", short "LOW %s b") and `falls_straight_rock` ("PASSES %s b OFF THE ROCK, HITS IT"; "PASSES %s b, HITS"; "LOW %s b"); a farthest pass under the surface or past the edge reads 0, as the closest does.
- Lang: six lines, provider and the generated `en_us.json` in their sorted place.
- Docs: `docs/design/ui.md` (the Orbital Computer's rows round a giant rock).
- Tests: `OrbitalComputerLinesTest.aPathWithNoFarPointOrOneUnderTheSurfaceReadsNoInfinityAndNoMinus` (an unbound falling path's row, at a rock and at a hole, names only "0"; a falling and a lapping path under the surface read "0" for the farthest).
- Seen to fail: `tools/fault.py`, 2 of 2 caught: the falls row back for an infinite farthest ("expected falls_straight_rock but was falls_rock"), and the farthest unclamped ("expected [0, 0] but was [0, -46]").
- Client look: in a client with this branch (look-batch-1212b, worktree w98 with heavy-part-says-why beside it), a Mech with the Orbital Computer falling into the same giant rock: "PASSES 0 b OFF THE ROCK, HITS IT" (was "PASSES 0-InfinityM b, HITS"), and at rest against it "PASSES 0 TO 0 b OFF THE ROCK, HITS IT" (was "0 TO -46 b"). Shot: ~/Projects/reclaimer-audit/solo-1212b/looks/orbit-passes-finite.png.
- Known issues: none.
- Ref: `orbit-top-here`'s client look; row n1212b-da-orbit-passes-finite.

## Decisions pending (for the owner)
- (n1212b-da-orbit-passes-finite) The Orbital Computer's passes row for a path that falls in with no far point names only its closest pass ("PASSES 0 b OFF THE ROCK, HITS IT"), and a pass under the surface reads 0; wording, decided alone: it read "PASSES 0-InfinityM b" and "0 TO -46 b".
