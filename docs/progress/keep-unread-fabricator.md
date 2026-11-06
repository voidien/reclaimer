## Fix: the Fabricator keeps the items it can't read (review step 6b, part 2)
- Extensibility rule 9: a Fabricator job's paid item or result from a mod that has gone was dropped at load (`ModCodecs.eachOnItsOwn`), and so was a whole job that couldn't be read; an output slot's item was dropped by `ItemStackHandler`. Now all of them are kept as saved and written back.
- `fabricator/FabricatorJob` gains `unreadResults` and `unreadPaid` (raw tags, through `ModCodecs.keepingUnread`), and `unreadDelivers()`, the unreadable half of `delivers()`: a job that can't make anything readable gives back what it took, readable or not. A 7-argument constructor keeps new jobs as before.
- `FabricatorBlockEntity` keeps `unreadJobs` (written back after the rest of `jobs`) and `unreadOutput`, saved as `unread_output`: the output's own unreadable stacks (read from its saved `Items`, which `ItemStackHandler` skips), and what a cancel (a body's, `Fabricator.cancel`, or a computer's, `cancelIntoOutput`) or a finish hands on. One that can be read again goes back into the output at load when there is room, or waits. Sable's `clearContent` empties them with the rest, after the copy.
- A broken Fabricator can't drop them as items: it logs how many it loses (`unreadHeld()`).
- Test: `FabricatorGameTests.aGoneModsItemsWaitInTheFabricator`: the parse, the write-back of jobs and a whole unreadable job, the output's unreadable stack, a kept item coming back, both cancels, work ticks and a finish.
- Fault checks (`tools/fault.py`), all 8 caught, each by its own assertion but the last: a job's unread paid items dropped at read; the hand-on dropped from a body's cancel, a computer's cancel and a finish; whole unreadable jobs not written back; the output's own unreadable stacks not read; a kept item that can be read again never coming back; `advanced` dropping a job's unread lists (caught by the finish check).
- Not tested: `clearContent` emptying the lists (Sable's copy; the old block goes anyway, so it only stops a false break warning), and the break warning.

## Decisions pending (for the owner)
- **A broken Fabricator loses what it keeps unread** (a gone mod's items in its jobs and output), with a warning in the log, since they can't drop as items. Default taken. The alternative is to carry them on the dropped Fabricator item (a data component) so they come back when it's placed again; say if that's worth building.

## Ideas for the owner
- **A Fabricator goggles or Jade line "N kept for a missing mod"**, from `unreadHeld()`, so a player sees why items seem gone before breaking it.

## Review findings, not yet fixed (reviewer agent, 2026-11-06; fix before landing)
1. **Strict and lenient reads disagree.** `keepingUnread` is strict, but `ItemStack.parse` (output scan, `unread_output` comeback) is lenient: an item with only a gone *component* reads as a partial, stripped. So such a paid item is now lost on a break (it used to drop stripped), comes back stripped one load after a cancel, the output's own stacks are kept only for unknown ids, and a job whose only result has a gone component refunds instead of delivering. Pick one rule (strict everywhere, clearing the handler slot when an entry is kept raw, or lenient everywhere); the Replicator (`keep-unread-jobs`) shares `keepingUnread` and likely has it too. The test uses only unknown ids, so it can't catch this.
2. **A readable entry that finds the output full at load stays raw until the next load**, and a break then destroys it: retry when `roomChanged`, on the server.
3. **The client runs the comeback path** (`getUpdateTag` = `saveCustomOnly`): ghost stacks in the client's output and goggles. Move the into-the-output step out of `loadAdditional`, server only (fixes 2 too).
4. **The client logs every unread entry on every update**, about once a second while a job runs.
5. Low: a readable output entry with a bad or duplicate `Slot` is lost. 6. Low: a whole unread job that comes back can overflow the queue (unreachable today); a whole unread job's dust and readable paid items are never owed on a break (older). 7. Low: `advanced()` deep-copies the unread lists every tick.
- Ideas: a `fabricator unreadable <pos> [id|component]` debug command like `replicator unreadable`; `link census` counting Fabricators' unread; one project-wide rule for "can't be read" (strict or lenient), stated beside rule 9.
