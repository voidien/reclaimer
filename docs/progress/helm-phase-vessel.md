## 2026-11-17: `getAutopilot()` names the vessel it matches and the phase of a docking (`n1116z-ap-autopilot-match-vessel`, `-autopilot-phase`)
The owner answered both of the Running page's rows "Build it" (2026-11-17). Both are one more key in the table `getAutopilot()` gives, so one PR.

- **`vessel` (ap-autopilot-match-vessel):** for a `matchVelocity` command, the name of the vessel it keeps pace with, as `getMatchedVessel()` names it (`""` for one with no name); left out while there is no match. A script no longer needs a second call, which can disagree with the first by a tick.
- **`phase` (ap-autopilot-phase):** for an `approachDock` command, `"approaching"` (the clamp would not take the vessel yet and the hull is still on its way to the spot it waits at), `"waiting"` (at that spot, off a clamp that would not take it) or `"closing"` (the clamp would take it and the hull flies in to its face). The rule is one pure function, `Autopilot.ApproachDock.phase(Dock)`, beside `waiting`, which it uses; the Helm records it each tick (`HelmBlockEntity.dockPhase()`, not saved), so the key is left out until the Helm has ticked once after the command is given.
- **Tests:** `AutopilotTest.aDockingIsInOneOfThreePhasesByTheClampAndWhereTheHullIs` (unit); the matchVelocity and approachDock GameTests read the two keys (`AeronauticsGameTests`); the tests that print the table print it through `unnumbered(...)`, which now drops `serial`, `vessel` and `phase`.
- **Docs:** `docs/CC_PERIPHERALS.md` (`getAutopilot()`).
- **Client look:** none needed; no screen or player text changed.

### Decisions pending (for the owner)
- **The phase names and how many there are.** The row said "which phase a docking is in" and named none. The default is three words by the two things the Helm already knows (the clamp would take the vessel, the hull is at its waiting spot): `approaching`, `waiting`, `closing`. A finer split (a lined-up check, the last block in) would need the Helm to count more; a rename is mechanical.

### Ideas for the owner
- None.
