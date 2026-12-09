## Tests: a seeded test that a turned box's bounds hold all its corners (2026-12-09, bounds-encloses-test)

Built under the owner's standing yes for test helpers (2026-11-16), from the debug-tools backlog, when the stretch's approved work was used up.
- `src/test/java/com/voidreclaimer/body/BoxBoundsTest.java`: 2,000 seeded random boxes (any place, any size from 0.1 to 16, one in eight unturned, the rest under a uniform random turn) per test. `boundsHoldEveryCornerOfATurnedBox` checks every corner lies inside `Box.bounds()`; `boundsAreNoBiggerThanTheCornersNeed` checks each face of the bounds sits on a corner, so the bounds are the smallest box. `Holds.meets` skips a pair whose bounds do not meet, so bounds that left a corner out would let a held body pass through what it should hit.
- `BodyBoxes.Box`: the javadoc "The smallest box along the world's axes that holds this one" stood over `moved`, above that method's own javadoc; it now stands over `bounds()`. No code changed.
- Closes: n1201d-bounds-encloses-test
- Tests: the two new unit tests pass in `fastTest`. Seen to fail: `tools/fault.py` dropped the `Math.abs` on the first axis in `Box.reach` (which `bounds()` uses): both tests failed, 1 of 1 caught.
- Not seen in a client: a unit test.
- Known issues: none.

Also in this branch: `docs/debug-tools-backlog.md`'s "Next" list named three picks that `docs/approved-ideas.md` already strikes as built, so they leave it: `n1201c-debug-commit` (built 2026-12-03 as `crash-report-commit`), `n1116z-ideas-built-dates` (2026-12-03, `ideas-built-dates`) and the line of `n1201d-docking-tests-leave-players` and `n1201d-portal-frames-left-lit` (2026-12-03, `docking-tests-remove-players` and `portal-frames-down`). Left: the readout line naming `n1201g-randomtick-in-wear` (built 2026-12-03 as `blockwear-random-tick`) belongs to lane G2's work this stretch, so it stays for that lane's PR.
