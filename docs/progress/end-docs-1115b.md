## The 2026-11-15 afternoon stretch's end: three tool ideas (docs only)
- The stretch closed the "not tested" lines it set out to close: the last were `wall-check-turned`, `second-clamp` and `scrap-wake-outbox`. The lines still open in the known issues need Sable's sleep state, a client, or a plot entity, and were left as hard.
- Full CI ran on `1a805a9ad`, straight after `scrap-wake-outbox` (it adds a restart test): green in 1055 s, the new restart pair among them.

## Known issues
- None new.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- **`tools/ship.sh` could print the failing `fastTest` case.** Today it says "fastTest failed: run ./gradlew fastTest to see it", which costs a second run of about 5 s and a read of its output. It could keep the output and print the failing test's name and first assertion line, as it already does for `tools/verify.sh` (`grep -E "FAIL|failed at"`).
- **The found-scripts line conflicts when the two machines land at once.** Item 11 of `docs/design/ships-and-stations.md` ("Old scripts found in wrecks") is one long line that every found-script PR adds to. On 2026-11-15 an Omen branch (`contact-map-holding`) conflicted on it twice while the T14 landed found scripts, and `tools/ship.sh` stopped each time (mended by hand, `767fade57`). One bullet per script under item 11 would let both machines' merges go through by themselves.
- **Two small traps in the heavy-job tools.** `tools/heavy.sh` lets the lock go when its `flock` is killed even if the job under it is still running, so a second heavy job can start beside it. It could refuse to release while a child of the killed `flock` lives. And `tools/fault.py`'s usage error (exit 2, a FILE missing before a second old/new pair) reads like "NOT caught" in a job summary. It could print "usage:" as its first word and exit with a code of its own.
