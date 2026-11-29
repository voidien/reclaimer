## roll-lock-test: a test that the RCS lock stops a roll alone (2026-11-28)

The known-issues sweep (the owner, 2026-11-28), L82: a scene ship kept rolling at the Helm with the RCS lock on and no roll key held, its RCS at full throttle, after hitting other ships, and the code did not show why. No test spun a ship about its length with the lock on; the holds tests spin it about the vertical.

- **Tests.** `AeronauticsGameTests.theRcsLockStopsARollSpin`: the holds ship (`holdShip`: a stone keel, a Helm, an ion engine each way and RCS jets for the drift, the yaw and the roll), its pilot seated with no key held and the dampener and the lock on, is spun at 1 radian a second about its length; 160 ticks later its spin is under `STOPPED_SPIN`. Measured: 0.0.
- Known issues: L82 stays open, with what the test rules out: for a free roll, neither a sign in the lock nor too little authority; the contact with the other ships is what is left.
- Nothing in the game changes.

Faults caught: 1 of 1 (`tools/fault.py`, aero suite): the Helm asking no roll hold with the lock on (`settings.rcsLock()` passed as false to `AimController.Request`): the ship rolled on at 1.00 radian a second.
