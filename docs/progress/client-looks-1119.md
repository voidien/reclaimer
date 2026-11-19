## 2026-11-19: the stretch's client looks, and the fold
**What:** the client looks owed by the 2026-11-19 stretch's notes that said "Not seen in a client", taken in one pass in a test client on main (e418ea424); the fold of the progress notes. Docs only.

**Looked at** (each note's "Not seen in a client" line is now its `Client look:` line): ctrl-enter, nanite-scroll, bh-death-line, death-distance-one, greenhouse, watch-warn and watch-marks. All showed what their tests read; none found a bug. (The death-charges look the same morning found one, fixed in its own PR before it landed.)

**Found:** a saved `options.txt` from before 2026-11-13 keeps the Module Wheel on Left Alt, its old default, beside Free Look and the nanite range scroll. Every checkout's `run/options.txt` had it, the main checkout's too. A line in `docs/known-issues.md` ("UI and HUD"), and the Running page row `n1119j-wheel-alt` asks whether a saved Left Alt should be moved once.

**Also:** `docs/design/plans.md` links the two step 8 pages opened today: Drifting Asteroids and Lightning Calls.

Not seen in a client: docs only, nothing in the game changes.

## Ideas for the owner
- (n1119j-rock-mark-size) **A bigger rock mark.** The Storm Scanner's and the watch drone's rock mark is a square 3 GUI pixels across, in light orange; at GUI scale 2 in the client look it was hard to find on the screen's edge among the stars. A mark of 5 or 6 pixels with a dark outline, or the marker shapes' size, would read at a glance. Not built (rule 10).
