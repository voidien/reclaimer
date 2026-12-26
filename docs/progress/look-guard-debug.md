## 2026-12-25: a landing that only changes a debug command skips the look check (`look-guard-debug`)
The owner's "Build it" of 2026-12-25 (`q-dexb5`). The look check takes about 16 minutes and the whole machine; the goggles command waited for it and could change no look.
- `tools/look_guard.py due` leaves out a class under `client/debug/` that nothing outside that folder reaches, by name, through other debug classes too, and `ClientResetEvents` when every line changed there is a comment or registers a debug class. 37 of the 49 debug classes are reached by something and still get the check. So does a debug class that is taken away.
- Tests: `tools/test_ship.sh`; 4 of 4 faults caught (nothing left out, a class reached through another debug class, one line of two in `ClientResetEvents`, a class taken away).
- Not seen in a client: nothing a player sees changed.
- Closes: q-dexb5
