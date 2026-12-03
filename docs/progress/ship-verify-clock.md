## Tools: ship.sh's verify limit counts only verify's own run, not a GameTest's wait for a lock (2026-12-03, ship-verify-clock)
- Page row: n1203s-i-ship-verify-timeout, answered Build it (the owner's "Build it (recommended)" of 2026-12-03 on the Running Decisions page).
- **What was found first:** run as `tools/heavy.sh tools/ship.sh`, the wait in the heavy queue was never on the clock: `tools/heavy.sh` starts `ship.sh` only once it holds the lock, and `tools/verify.sh` takes no heavy lock of its own. The only waits inside the 400 s were `tools/gametest.sh`'s: its checkout's suite lock and the machine's GameTest slots. The one ship stopped at the limit on 2026-12-03 (`uplink-aboard` in reclaimer-w9, 09:00:41, heavy job log) waited for nothing. A test client started in reclaimer-w5 at 08:59:20 ran beside it, so its aero suite took 118 s (90 s on the re-ship) and its main suite was still running when it was stopped, 348 s in (281 s on the re-ship). This change would not have saved that ship (see the ideas below).
- **What changed:**
  - `tools/ship.sh` gives `tools/verify.sh` the same limit (400 s, or `SHIP_VERIFY_TIMEOUT`), but counts only verify's own run. A second in which a check waits for a lock is left out. A watch next to verify keeps two counts, its own run and its waits, from `$EPOCHREALTIME` every 0.2 s. When either one reaches the limit, the watch sends `timeout` SIGALRM, which is `timeout`'s own alarm. So the stop is the same as before: status 124, and verify's whole process group is stopped. `timeout`'s own clock stays as a backstop, at twice the limit plus a minute, in case the watch dies.
  - `tools/gametest.sh` leaves a file (`gametest-<suite>-<pid>`) in `$VR_WAIT_DIR` while it waits for its checkout's suite lock or a slot. It takes the file away once it holds both, or when it is stopped while it waits (an EXIT trap). `ship.sh` sets `VR_WAIT_DIR` to `build/ship-verify-waits` and removes that folder afterwards. With no `VR_WAIT_DIR`, nothing changes.
  - A run stopped by its own run's limit prints the same line as before. When it also waited, the line adds how long the wait was ("another N s it waited for a lock were not counted"). A run stopped by its waits says "was stopped after waiting N s for a GameTest slot or its checkout's suite lock" and names `tools/heavy.sh --queue` and `tools/stretch-status.sh`.
  - `SHIP_VERIFY_TIMEOUT` is read as whole seconds, or with `m`, `h` or `d` as `timeout` read it. `0` is still no limit. Any other value stops the ship at the verify step and says what it should be. Before, `timeout` refused it and the ship said "tools/verify.sh failed". Either way, nothing is pushed.
  - `docs/debug-commands.md`: the `tools/ship.sh` row and the `tools/test-slots.sh` row (`VR_WAIT_DIR`) say so.
- **Tests:**
  - `tools/test_ship.sh` (its stand-in verify now runs `$VERIFY_DOES` first) has five new checks:
    - a verify past a 1 s limit is stopped with the old line, within 5 s, and lands nothing, and its child `sleep` is gone;
    - 2 s waiting (a file in `$VR_WAIT_DIR`) and 1.5 s of work land under a 3 s limit, which the old clock stopped, and the waits folder is gone afterwards;
    - a wait that never ends is stopped at the limit with the wait line;
    - `1m` is a minute;
    - `soon` is refused.
  - `tools/test_gametest.sh` has three new checks, on its own slot lock folder (`VR_SLOT_LOCK_DIR`) and a held suite lock in its made-up checkout:
    - a run waiting for a slot, and one waiting for the suite lock, leaves its file;
    - the file is gone while the run's stand-in server still runs, and the run still passes;
    - a run killed while it waits leaves no file.
  - The new checks never touch the machine's heavy lock or `/tmp` slots.
- **Seen to fail:** 10 of 10 faults were caught. Each was put in by hand in /home/void/Projects/reclaimer-w17, the test run there, the failure read, and the file put back with `git checkout` (a script in this session's scratch folder):
  - waits counted as own run ("2 s waiting and 1.5 s of work were stopped by a 3 s limit");
  - TERM in place of the alarm ("a verify past its limit says so": it said "failed");
  - `timeout --foreground` ("the stopped verify's sleep still runs");
  - no cap on waits ("a wait that never ends went on");
  - `m` read as seconds ("1m read as less than 2 s");
  - a word taken as 400 ("a limit that is no number went on");
  - no file while waiting for a slot, or for the suite lock ("leaves a file", expected 1, got 0);
  - the file kept after the wait ("takes it away once it holds the lock, while its server runs", got 1);
  - no EXIT trap ("a run stopped while it waits takes its file away", got 1).
- Not seen in a client: a tool, no player text.
- **Known issues:** none new.

## Decisions pending (for the owner)
- (n1203s-ship-verify-clock-wait-cap) **How long waits may last** (a number, so a question). The waits left out of the limit are held to the limit too: a run that has waited as long as the limit (400 s by default) is stopped, saying so. `timeout`'s own clock stays as a backstop at twice the limit plus 60 s.
  - Options, recommended first: (a) waits held to the same limit, with that backstop; (b) waits never stop a run, only the backstop does; (c) a limit of their own, a new `SHIP_WAIT_TIMEOUT`.
  - Why (a): a ship holds the heavy lock the whole time, so a wait that never ends (a lock a dead run left held) would hold every other lane's queue. The old clock stopped such a run at 400 s too. It is the safest reversible choice: one number to change.
- (n1203s-da-ship-verify-clock-marker) Decided alone, a tool: a wait is marked by a file `tools/gametest.sh` leaves in `$VR_WAIT_DIR`, not by reading `/proc` or the lock table. Any check's wait pauses the own-run count, even while the other suite runs beside it, which errs on the side of a longer limit. Any later lock wait inside verify can mark itself the same way.
- (n1203s-da-ship-verify-clock-alarm) Decided alone, a tool: the stop is SIGALRM sent to `timeout`, which `timeout` handles as its own alarm. The exit status (124) and the kill of the whole process group stay exactly as before. `tools/test_ship.sh` pins both, so a coreutils change would fail it.
- (n1203s-da-ship-verify-clock-words) Decided alone, wording: the own-run stop line is the old line, word for word, when nothing waited. The wait stop has its own line, naming the two tools that show who holds the lock. A `SHIP_VERIFY_TIMEOUT` that is no number gets a line saying what it should be.

## Ideas for the owner
- (n1203s-i-client-counts-heavy) **A running test client slows a ship's verify past its limit:** the one limit stop of 2026-12-03 came from a client started a minute before the ship in another worktree, not from a wait. `tools/ship.sh` could say so when it stops a run, by naming any client or warm server running beside it (`pgrep` for the run folders). Alternatively, `quick.sh start` could hold the light lock while its client runs.
- (n1203s-i-verify-limit-from-log) **Set ship's default limit from the run log:** today's full verifies took 330 to 390 s against the fixed 400 s. A default of the run log's 90th percentile for `verify all` on this machine plus 25% would follow the machine (the T14 needs about 600) without each lane remembering `SHIP_VERIFY_TIMEOUT`.
