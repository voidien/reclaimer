## Docs: an idea from reading rehearsal 3's let-gos (2026-12-12, ideas-1212-debug-hold)

- One idea from trying the report's new let-go line on the night's zips: Tester2's client recorded a 14 s hold, the server's `held` column too, but the server's events had no `hold` or `release` line, because `debug hold` (`Holds.hold`, `holdParked`, `release`) posts no `BodyHoldEvent`. Row `n1211w-idea-debug-hold-recorded` on the Running page (Later recommended).

## Ideas for the owner
- (n1211w-idea-debug-hold-recorded) **Record holds made by `debug hold`:** the play-test recorder writes `hold` and `release` from `BodyHoldEvent`, which only the hold rules post, so a hold you make with `debug hold` while reproducing a tester's report leaves no hold or release line and its let-go cannot be timed. Either the recorder also writes the command's holds (debug only), or `Holds.hold`/`release` post the events (an API change: addons would see debug holds too). The first is the small one. Testers don't use the command, so the weekend's data is not short of it.
