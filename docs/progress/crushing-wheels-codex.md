## The Codex warns that Crushing Wheels crush a body (2026-11-28, `crushing-wheels-codex`)
Known-issues sweep, Machines and materials. Nothing of ours said that turning Crushing Wheels kill a body that drifts into their gap: in the replay of 2026-11-27 a Mech went from 20 health to dead within seconds ("was processed by Crushing Wheels", Create's own harm; known issue from `replay-1127`).
- **Fix (wording, decided alone):** the Codex's Machines page gains a sentence: "Turning Crushing Wheels crush whatever drifts into the gap between them, a body too: I keep clear of a working pair." (`ModLangProvider`, `codex.void_reclaimer.machines.text`; the generated `en_us.json` regenerated.) Logged as the decided-alone row `n1128z-da-crushing-wheels-codex` (Keep / Undo it). Making a body proof against the wheels would be a gameplay rule, so it is not done here.
- **Test:** `CrushingWheelBodyGameTests.turningCrushingWheelsHurtABodyThatDriftsIntoTheirGap` holds the rule the line states: two Crushing Wheels a block apart, turned opposite ways each tick, and a body drifted into the controller between them (the block's own `entityInside`, as a move through it would) loses health; it passed in 27 ticks.
- **Faults (`tools/fault.py`):** every damage made harmless to a body (`BodyHarm`'s tag check dropped, so a body took nothing): caught ("took no harm in 300 ticks"). 1 of 1.
- Not seen in a client: the Codex page; it goes in the night's batch client look.
- `docs/known-issues/L149.md` (the issue, under "Machines and materials") is deleted, and the list rebuilt (`tools/known_issues.py`).
- Rides along (docs only): `docs/known-issues/L181.md`, the issue of a Spire's claim lost to a crash, now says why the forced save tried for it was withdrawn (the reviewer's read of `spire-claim-crash`, 2026-11-28) and names the row `t1128a-spire-claims-own-file`.
- Decisions pending: none.

## Ideas for the owner
- `t1128a-spire-claims-debug`: a read-only `debug spire claims`, listing each sector's claim, its holder, whether the holder's chunk is loaded and whether the holder bears the claim out (the reviewer of `spire-claim-crash`, 2026-11-28). Later recommended.
- `t1128a-saves-util`: move `Links.saveLevelDataNow` to a neutral util with the warning that `getDataStorage().save()` only queues the write, and a check that flags a bare `save()` in main code (the same review). Later recommended.
