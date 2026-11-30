## Tests: the held wall-climb GameTest keeps its spider from despawning (2026-11-30)
- **What was wrong:** the full CI on a36bc86cf (the Omen, shuffled batch order seed 586555849) was red on one test, `HeldPlayerGameTests.aHeldWallClimberClimbsABareWallInItsFrame` (held-climb-tag, 81e33b2d9): "the spider did not climb the wall", the spider at 0.000 while the sheep rose 2.4 as in every fixed-order run (the spider 2.640 there). A spider is a monster, and vanilla's `Mob.checkDespawn` discards a monster that does not require persistence at once while any player is in its dimension more than 128 blocks away; an animal's `removeWhenFarAway` is false, so the sheep and the pig stay. In that order a test player left in deep space by an earlier batch was enough.
- **The fix:** the test's mobs are made persistent (`setPersistenceRequired`), as the slime and magma cube tests in `HeldRuleGameTests` already are, and a new check fails with "the spider was gone before the climb ended (despawned?)" should one go again. No game code changed. The other GameTests that make a monster in space are already persistent, and `BodyHarmGameTests`' zombie is never added to a level.
- **Checked:** lane 1 of the failing order replayed (`tools/gametest.sh --chunk-saves --lane 1/2 --shuffle 586555849 main`) before the fix: red again, the same test alone, the same numbers (spider 0.000, sheep 2.400); after it: green, all 1004 required tests, the spider 2.640 as in the fixed order. In the fixed order the test passed in all four runs of the day (the spider 2.640).
- **The idea the end docs meant to close:** the end docs' note (end-docs-1130b) wrote its Closes line with a bracketed comment holding commas, which the fold reads as more ids, so the idea stayed in "Ideas for the owner". It is closed here with the id alone.
- Closes: n1129o-guard-fault-read-warning

Not seen in a client: a test only.

## Ideas for the owner
- (n1130x-test-player-outlives-batch) **Find the GameTest that leaves a player in deep space past its batch, and check for it:** nothing removes a test player between batches (`WarmRuns.clean` does it only for warm runs), and one left in space despawns any monster a later test makes there that is not persistent, which made this red. A debug line or a check after each batch naming the players still online (and the test that made each) would find the one that leaks, and keep it from turning another test red. Later is fine: every monster made in space by the GameTests is persistent now.

## Decisions pending (for the owner)
- None.
