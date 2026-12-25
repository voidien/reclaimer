## 2026-12-25: a look whose client did not start fails instead of passing (`look-start-fails`)
- **Was:** `look_start` failed when the client did not come up, but a look script that did not check for it went on, took empty pictures and ended with 0. The Hangar Door's look "passed" that way with nine pictures of 250 bytes: another client held the debug port.
- **Now** the look says why, takes no shot after a failed start (the client, or the window `LOOK_WINDOW` asks for), puts everything back and ends with 1 from `look_done` (`tools/client-test/look_lib.sh`).
- Tests: `tools/test_look_lib.sh` with a client that does not start; two faults (the failure forgotten, a shot taken all the same) are caught.
Client look: not needed, no game code. The first look after it is the check that a good one still passes.
