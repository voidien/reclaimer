## Fix: a scrapped or killed shell stays a wreck after a crash (2026-11-11)
The last open link bug of the 2026-11-06 review. `Wrecks.scrap` saved the owner's list at once ("wreck") while the shell's chunk waited for an autosave. A crash in between brought the chunk's shell back whole under a list that said wreck, whenever the chunk held the shell (no outbox, or an outbox already seen in one save): the picker would not offer it and the Replicator took its jobs for gone, until the next level save with it loaded, or an order, corrected the list.

- **The fix:** a scrap now ends with `Links.salvaged(shell)`, as a salvage in part does: the wreck's link number goes up by one and its copy goes in the outbox, marked as made, before `Links.saveNow`. After a crash the chunk's shell is an old copy: `Outboxes` rebuilds the wreck and the old copy goes (`BodyHost.restore`, or its own check through `Links.replaced`). No new save field.
- **A parked shell killed by a command** (`BodyHost.die`) had the same fault one step later (found by the reviewer): nothing is saved at the kill, but the next link, wake, salvage or scrap anywhere saves the whole list. It gets the same line.
- **Also better:** a shell scrapped while its wake's outbox was still there used to be rebuilt through `Wrecks.make(host, true)`, which leaves out issued parts; it is now rebuilt as the wreck it was (read from the code, no test of its own).
- **Tests:** the restart pairs `aScrappedShellStaysAWreckAfterACrash` and `aKilledShellStaysAWreckAfterACrash` (both in the CI matrix): a shell through two level saves, wrecked, the list saved, crash. Afterwards the chunk alone is seen to hold the one old shell; then the owner joins, and there is one wreck, its sections counted once, the list still saying wreck. Faults: without either `Links.salvaged` line its pair fails ("no newer copy of the wreck is in the outbox"; the first version of the test said "came back as a SHELL").
- **Reviewed once** by the reviewer agent (saved data): no bug in the fix; its findings were the `die` case, the test's unproven precondition and wording, all taken in.

## Known issues
- A shell's wreck rebuilt from its outbox after a crash drifts (`Outboxes.rebuild` calls `Wrecks.setDrifting` for every made outbox), though a scrapped shell's wreck otherwise stays still. It was already so for a wreck salvaged in part; now any scrap followed by a crash does it. The outbox does not say whose wreck it was or how it moved. Left as it is.
- If the owner's snapshot can't be written (`Links.saved` returns null), a scrap is as before this fix, and the log line says "stays where they are", which is wrong for a scrap.
- Of the 2026-11-06 review's link and helper bugs, still open after this: helper drones serving chests on ships or in another dimension (a design call), a miner that may eat a base's rock (suspected), and the death card bypassing the signal (a design call).

## Ideas for the owner
- (The reviewer's.) `/void_reclaimer link shells` shows only the list's link number. With each shell's outbox (number, saved, made) and the loaded copy's number and role beside it, every crash bug in this area could be read in one command.
- (The reviewer's.) One helper, say `Wrecks.finish`, for "this is a wreck now, or its items changed: new generation, outbox", used by scrap, salvage and die, so the next path cannot forget it as `die` did.
- (The reviewer's.) `Links.salvaged` raises the copy's own number by one; `Links.link` takes the highest of the copy, the list and the outbox, plus one. Using the same in `salvaged` would stop an old copy's bump ever equalling a lost newer copy's number. No route to doubled items was found today.

## Decisions pending (for the owner)
- Should a shell's wreck that a crash brings back keep still, as it was? Default taken: left drifting, as wrecks salvaged in part already did; changing it needs the outbox to say whose wreck it is (a save field).
