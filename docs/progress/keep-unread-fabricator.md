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
