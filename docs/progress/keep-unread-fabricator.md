## Fix: the Fabricator keeps the items it can't read (review step 6b, part 2)
- Extensibility rule 9: a Fabricator job's paid item or result from a mod that has gone was dropped at load (`ModCodecs.eachOnItsOwn`), and so was a whole job that couldn't be read; an output slot's item was dropped by `ItemStackHandler`. Now all of them are kept as saved and written back.
- `fabricator/FabricatorJob` gains `unreadResults` and `unreadPaid` (raw tags, through `ModCodecs.keepingUnread`), and `unreadDelivers()`, the unreadable half of `delivers()`: a job that can't make anything readable gives back what it took, readable or not. A 7-argument constructor keeps new jobs as before.
- `FabricatorBlockEntity` keeps `unreadJobs` (written back after the rest of `jobs`) and `unreadOutput`, saved as `unread_output`: the output's own unreadable stacks (read from its saved `Items`, which `ItemStackHandler` skips), and what a cancel (a body's, `Fabricator.cancel`, or a computer's, `cancelIntoOutput`) or a finish hands on. One that can be read again goes back into the output on a server tick when there is room (`bringBackReadable`, after a load and whenever the output changes), or waits. Sable's `clearContent` empties them with the rest, after the copy.
- A broken Fabricator can't drop them as items: it logs how many it loses (`unreadHeld()`).
- Test: `FabricatorGameTests.aGoneModsItemsWaitInTheFabricator`: the parse, the write-back of jobs and a whole unreadable job, the output's unreadable stack, a kept item coming back on the next tick and not in the load, a vanilla item with a gone component kept whole (in the output and in `unread_output`, not read stripped), the client's update tag carrying nothing unread, both cancels, work ticks and a finish.
- Fault checks (`tools/fault.py`), all 8 caught, each by its own assertion but the last: a job's unread paid items dropped at read; the hand-on dropped from a body's cancel, a computer's cancel and a finish; whole unreadable jobs not written back; the output's own unreadable stacks not read; a kept item that can be read again never coming back; `advanced` dropping a job's unread lists (caught by the finish check).
- Not tested: `clearContent` emptying the lists (Sable's copy; the old block goes anyway, so it only stops a false break warning), and the break warning.

## Decisions pending (for the owner)
- **"Can't be read" is strict everywhere** (the review's finding 1): an item with one component whose mod has gone is kept whole as saved, unusable until that mod returns, rather than read at once without the component (which loses it for good). Default taken, as the safe and reversible one; lenient would need every kept list to drop the component on purpose.
- **A broken Fabricator loses what it keeps unread** (a gone mod's items in its jobs and output), with a warning in the log, since they can't drop as items. Default taken. The alternative is to carry them on the dropped Fabricator item (a data component) so they come back when it's placed again; say if that's worth building.

## Ideas for the owner
- **A Fabricator goggles or Jade line "N kept for a missing mod"**, from `unreadHeld()`, so a player sees why items seem gone before breaking it.

## Review fixes (reviewer agent, 2026-11-06)
- **One rule for "can't be read": strict.** `keepingUnread` was strict while the output scan and the `unread_output` comeback used the lenient `ItemStack.parse`, so an item with only a gone *component* was read stripped of it and the component lost for good. Now every read is whole or not at all (`readWhole`, `ItemStack.CODEC` without partial results), and an output stack kept raw is also taken out of its slot, where `ItemStackHandler` had read it stripped, so it isn't counted twice. The Replicator (`keep-unread-jobs`) was strict already. One consequence, as before for an unknown id: a job whose only result has a gone component gives back what it took.
- **The comeback is server-only, and retried.** It ran in `loadAdditional`, which the client runs at every update (ghost stacks in the client's output and goggles), and once only, so an entry that found the output full stayed raw until the next load. Now a flag set at load and on every output change makes the server's next tick look again.
- **The client is sent nothing unread** (`getUpdateTag` drops `unread_output`, and sends the jobs through `withoutUnread()`, without unread jobs), so it no longer logs a warning per entry at every update.

## Known issues
- (Low, from the review) a readable output entry with a bad or duplicate `Slot` is lost; a whole unread job that comes back can overflow the queue (unreachable today); a whole unread job's dust and readable paid items are never owed on a break (older); `advanced()` copies the unread lists every tick (cheap while they're empty, which is almost always).

## Ideas for the owner (from the review)
- A `fabricator unreadable <pos> [id|component]` debug command like `replicator unreadable`; `link census` counting Fabricators' unread entries; the strict rule for "can't be read" stated beside extensibility rule 9 in `CLAUDE.md`.
