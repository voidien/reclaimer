## 2026-12-23: the Shift that gets you out of a seat no longer flies you down (`seat-shift-spent`)
- A body in flight thrusts down on Shift, and Shift is also what gets a passenger out of a Create seat. The rest of that press drove the body down, and with the view tilted back too, into the deck it had just left (play run 28: a press of 0.3 s, and the passenger was left behind by the ship).
- That press is now spent once the body is out of the seat, until Shift is let go (`ShiftThrust.seated`), as after a Shift+key binding. Pressed again it thrusts down as ever.
- Client only. No numbers, saves or networking changed. Row `n1223e-da-seat-shift-spent`.
- Tests: `ShiftThrustTest.theShiftThatGetsABodyUpFromASeatDoesNotThrustUntilLetGo`. Seen to fail: 2 of 2 faults.
- Client look: a Shift press of 0.3 s got a passenger out of a Create seat on a deck going 8 b/s, and the body did not fly down: no speed but the ship's, 0.0 blocks from it 10 seconds later (play run 54, with `passenger-keeps-speed` and `hull-touch` in too).
