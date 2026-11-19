## 2026-11-18: one unreadable dust share no longer stops a Fabricator job
A known issue from the Fabricator answers (PR 17, 2026-11-14, `docs/known-issues.md`): a job's `from_players` (who paid how much of its dust) was a plain map, so one entry that can't be read, such as a malformed player id from a hand edit, failed the whole job. The queue kept it as saved (unread), so it never ran and nothing was given back.

- `registry/ModCodecs.eachEntryOnItsOwn` (new): a map read entry by entry, where an entry whose key or value can't be read costs that entry alone and is logged, as `eachOnItsOwn` does for a list.
- `fabricator/FabricatorJob`: `from_players` reads through it. A left-out share goes back into a block with the blocks' share on a cancel or a break, as `from_storage`'s left-out notes go back to the body; the job's own dust stays whole and the job runs.
- Unit test `FabricatorJobTest.aShareThatCannotBeReadCostsThatShareAlone`, seen to fail.
- `docs/design/replicator-and-tools.md` (storage links) says so; the known-issues line is gone.

Not seen in a client: no text, a save path only.
