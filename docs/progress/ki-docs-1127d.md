## ki-docs-1127d: the thruster watch closed, four Later ideas filed (2026-11-27)

Docs only. The owner's answers of 2026-11-27 (about 13:00) on the Running Decisions page.

- **Row `n1127d-close-thruster-watch` ("Close the watch"):** the known-issues line that kept watch on the Aeronautics thruster
  tests (`aChemicalThrusterPushesItsShip`, `anIonThrusterPushesItsShip`) is deleted: fourteen full CIs in a row were green
  since the flaky run of 2026-11-23. The tests still write the thruster's state into a failure, so a new failure opens it
  again with its log.
- **Four ideas answered Later, now on `docs/approved-ideas.md` under "Later":** `n1127d-photo-fields-pose`,
  `n1127d-debug-held-outside-push` (Debug tools), `n1127d-client-config-snapshot` (Workflow and tools),
  `n1127c-heater-asks-by-recipe` (Drones and machines).
- **Two known-issues lines made current,** from the read-only sweep agent of 2026-11-27 (read, not run): the G-force line on a
  moved ship is wider than a `/tp` (the jump drive and `debug shipjump` too); `Ghosts.of`'s readers are few in practice.

Not seen in a client: docs only.

**The full CI's reset rides along:** `tools/ci-local.sh` ran green on `3025e1f10` (the Omen, 1183 s, 2026-11-27 12:57), which
covers the twelve game-code merges counted since `ec7900288`. `HANDOFF.md`'s count goes to 3, the three game-code merges since that run (`body-charging-shade`, `bigring-eight-chunks`, `hole-edge-log-once`), and `docs/testing.md`'s record
gains the run.
