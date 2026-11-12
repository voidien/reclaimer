## Input state is emptied on leaving a world, and a Leave Shell bug with it (i102, the last part, 2026-11-12)

- **A bug found and fixed:** `LeaveConfirm` counts by the player's tick count, which starts again in a new world. A first Leave Shell press left waiting in one world sat at a later tick than any press early in the next, and the check `tick - armedAt <= 60` then passed, so a single press could leave the shell. A press at an earlier tick than the armed one now counts as a first press, and leaving a world forgets the first press.
- Five more kinds of client state on `client/ClientResets` (twenty-one now): the Leave Shell first press, the heading last sent (`ClientFlightController`), the flight roll (`ClientFlightRoll`), the tether recall key held (`ClientTetherController`), and the pilot input last sent with the Helm readout (`ClientPilotController`: input equal to the last sent in the old world was not sent in the new one).
- Tests: `LeaveConfirmTest.aFirstPressFromALaterTickCountsForNothing` and `aResetForgetsTheFirstPress`. With the tick check taken out, the first failed (1 of 1698).
- Seen in the headless client: `/vrclient statics` lists the five, each 0.
- **Not seen:** any of them emptied across two worlds (the headless client has one).
- i102 is done and off `docs/approved-ideas.md`.
