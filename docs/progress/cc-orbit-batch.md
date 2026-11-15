## Test: the orbit keeper's real-computer test has a batch of its own (2026-11-15)
`CCRealComputerGameTests.aRealComputerRunsTheOrbitKeeperAboardAVesselRoundAFoundBlackHole` timed out ("the computer has not written out.txt yet") every time the real-computer tests were run as a filter (`tools/gametest.sh main CCRealComputer`: three runs in three, on this branch and on `main` without it), and passed alone (150 ticks, 0.7 s) and in the full `main` suite that gates a merge.

**Cause (found, not fixed by a re-run).** A real computer's program runs in real time on CC's own computer thread, but a GameTest's timeout counts game ticks, and the GameTest server ticks as fast as it can: the failing run used its 800 ticks in about three seconds. Run beside the dock test's computer, which has the thread for longer, the keeper's four seconds of `sleep` did not finish in that time. The full suite's other tests slow the ticks, so the same pair passes there. This is a race between the game's tick count and the real clock, so it was latent, not new.

**Fix.** The test has its own batch, `cc_real_orbit`, as the shelter test has `cc_real_shelter` (for a different reason: its storm). A batch runs alone, so nothing shares CC's thread with it. The rule is now in the `gametest` skill: a test whose program runs for seconds gets a batch of its own, and a test that fails only in a filtered run or only beside others is this until shown otherwise.

Tests: the filtered run of `CCRealComputer` (all seven tests) passed in three runs in three (152 ticks for the keeper) where it failed three in three before; no code but the batch name changed. No fault run: a flake fix has no behaviour to break, and the "fault" is the three failures before it.

## Ideas for the owner
- A filtered run of a real-computer or real-turtle test could be held to the game's own 20 ticks a second, so real-time tests see the clock they were written for; it would make those runs slower but remove this whole class. Not built (and not checked for how: the GameTest server may have no such switch): it would change how every filtered run behaves.
