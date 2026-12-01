## Replicator: two jobs saved with one id are told apart as they load (2026-12-01)
- Part of known issue L132. A cancel or a move from the screen names a job by its id (`ReplicatorLogic.named`), which took the first job with that id. Queueing never gives an id twice (`freshId`), so a repeat comes only from an edited or damaged save, but then a click on the second job acted on the first.
- **The fix:** `ReplicatorLogic.distinctIds` gives a job whose id a job before it already has the first id from 1 up that no job in the queue holds (a later job's too), and `ReplicatorData.CODEC` calls it on the jobs it loads. Every job is kept in its place; a job saved before ids (no id) keeps none, as it is named by its place and recipe. Nothing else changes: no payload, no saved field, and a queue whose ids are its own loads as before.
- `docs/design/replicator-and-tools.md` says so, beside how ids are given.
- **Tests:** `ReplicatorLogicTest.jobsSavedWithOneIdAreToldApartAsTheyLoad` loads a queue saved with ids 7, 7, 1, 2 and two jobs with none: the jobs keep their places, the ids come out 7, 3, 1, 2 and none twice, and a click with id 3 names the second job. fastTest passed. Three faults with `tools/fault.py`, after a green baseline, all caught, each failing that test with `the second 7 gets the first id no job has, a later job's too; jobs saved before ids keep none ==> expected: <[7, 3, 1, 2, 0, 0]> but was ...`:
  - The load no longer calling `distinctIds` (the jobs as read).
  - The fresh id chosen against the jobs before it alone, so it could take a later job's id.
  - Jobs saved before ids given an id too.
- L132 is narrowed, not closed: what is left is the owner's (the in-flight cancel shift of `moveNamed`, which would change a payload, and `CANCEL_GAP_MS`, a number).
- Not seen in a client: no player text.

## Ideas for the owner
- (n1201d-replicator-save-check) **A log line when a loaded queue had an id twice**, naming the player and the jobs given new ids, so a damaged save shows up in a check instead of only being mended quietly.

## Decisions pending (for the owner)
- None.
