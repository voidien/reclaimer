## Docs: the 12-13 night stretch's end (2026-12-14, stretch-end-1213b)
- Known issue L226 reopened, narrowed: the 2026-12-14 full camcheck sweep on 1833c494b (`~/Projects/reclaimer-audit/solo-1213b/camera-harness/sweep-final.txt`) still found `asteroid-lap` as a Drone in first person turning 2.1° and 3.4° past the ease at one crossing (x0.5, x2.0), though x1 passed; `l226-closed` had closed it on one passing sweep.
- The full sweep went from 112 to 135 PASS of 174 over the stretch (ABORTs 37 to 14). What it still finds that is the camera's, not the harness's: board-leave's let-go jump off the feet (Titan 22.6 to 25.1 b, Drone 0.75 to 1.24 b: `let-go-eye-jump`, being eased by `camera-letgo`), and L226 above. orbit-hole as a Titan is never put aboard (the scene's 5x5 deck has no room for a 14.4 b body): a harness gap.
- Parked (pushed, not landed), for the next session:
  - `rejoin-hull-place` (3236cba5d, w290): the owner's "Build it" for `n1213a-idea-rejoin-hull-place`. Review found one must-fix: the place and kick are sent at login, before the client confirms its login teleport, so vanilla's absolute resend after 20 ticks zeroes the kick (`bh5-kick-resend` again); defer until the teleport is confirmed, as the orbit catch-up does, with a GameTest that leaves it unconfirmed. The review: `~/Projects/reclaimer-audit/solo-1213b/rejoin-hull/review.md`.
  - `station-marks-own` (72dca5791, w310): the owner's "Build it" for `n1213a-idea-station-marks-own`; built, never compiled (the heavy queue had no room). It changes the station list's synced codec, so it bumps the protocol to 11 when it lands (the pack holds 10). Its faults: `~/Projects/reclaimer-audit/solo-1213b/station-marks/faults.txt`.
- Tests: none (docs).

## Decisions pending (for the owner)
- None.
