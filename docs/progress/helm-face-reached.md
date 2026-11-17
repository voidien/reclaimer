## 2026-11-17: `getAutopilot()` says when the nose is on the way a facing command wants it (`n1116z-ap-face-reached`)
The owner answered the Running page's row `n1116z-ap-face-reached` "Build it" (2026-11-17). A script that turned the ship with `faceDirection` or `faceVelocity` had to read the nose itself and work out when the turn was done.

- **The change:** `getAutopilot()` gains `reached`, a boolean, for `faceDirection` and `faceVelocity`: true while the nose is within `Autopilot.FACING_REACHED_DEGREES` (2 degrees) of the way the command wants it, as of the Helm's last tick (`Autopilot.onWay`, pure; `HelmBlockEntity.faceReached()`, not saved). It is left out until the Helm has ticked since the command changed, so a script never reads the old command's answer for a new one; the same command given again (a script renewing its dead man's switch) keeps it. It is also left out for a `faceVelocity` with no way to face (going nowhere, slower than 0.1 blocks a second) and for the other commands.
- **Only the nose:** it says nothing of the roll (a command's `level`) or of the spin: a ship still swinging past the way reads true for the tick it crosses. A script that wants the ship settled reads `getAngularVelocity()` too.
- **Tests:** `AutopilotTest` (`theNoseIsOnTheWayWithinTwoDegrees`, `aWayThatIsNotAWayIsNeverReached`) and the GameTest `AeronauticsGameTests.aFacingCommandSaysWhenTheNoseIsOnItsWay` (spot 424_000: absent before the first tick, false five ticks into a quarter turn, false when the command is renewed mid-turn, true at the end, absent at once for a new way and false three ticks on, absent for `holdPosition`). The helper `unnumbered(...)` drops `reached` as it does `vessel` and `phase`, so the older tests that compare the table stay as they were.
- **Docs:** `docs/CC_PERIPHERALS.md` (the `getAutopilot()` row).

### Decisions pending (for the owner)
- **Is 2 degrees the right band?** The row named a "reached" field and no number. The default is the 1-degree-and-a-bit the aero tests already hold the nose to, rounded up to 2 so a ship that is still settling reads true. A looser or tighter band is one constant (`Autopilot.FACING_REACHED_DEGREES`); `ap-face-hysteresis` (a band against flicker at the edge) is a separate item still to build.

### Ideas for the owner
- None.
