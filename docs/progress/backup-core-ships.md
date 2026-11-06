## Fix: a Backup Core built into a station fell off its owner's list
- **Found** going over the repository (the owner's ask of 2026-11-06), checked by hand. A core's block moves into the ship when a station is assembled around it, and is a new block there: the old place was unlisted (`BackupCoreBlock.onRemove`) and nothing listed the new one, except a sunlight charge. A full core never charges, so it was gone from the death screen for good. The same for a core set down again, or carried through the portal. And the owner's reach to rename or charge a core aboard a station was measured against the ship's plot, thousands of blocks away, so it always failed.
- **Fix:** each core has its own id (saved; one made before this gets one when it loads). Each block entity, once its owner is online, makes sure the owner's list has it where it is now (`BackupCores.relist`): `BackupCoreList.with` replaces the same core by its id or its place. A core missing from a full list stays off it, its owner is told in chat (`message.void_reclaimer.core.not_listed`), and it is tried again when it next loads; a sun charge or a rename never adds it to a full list either (`onCoreChanged`). `BackupCoreList.Entry` gains an optional `core` id (saved and synced; a list saved before reads as before). The owner's reach to rename or charge a core, and the core screen's, is `canInteractWithBlock` (`BackupCores.REACH`, 4 past their own reach), which Sable makes work aboard a ship.
- **Tests:** `CoreChargingTest.aCoreThatMovedReplacesWhereItWasAndTheChoiceFollowsIt` and `aListSavedBeforeCoresHadAnIdStillReadsAndAnIdIsKept` (unit); `StationGameTests.aBackupCoreBuiltIntoAStationStaysListed` (aero): a full core assembled into a ship is listed once, at its place aboard, and its owner beside it renames it.
- **Known issues:** a core whose ship is removed while unloaded stays listed as "aboard an unloaded ship" (the list can't tell an unloaded ship from one gone without reading Sable's storage). The choice for the next respawn does not follow a core through assembly or set-down: Sable sets the old place to air, `onRemove` unlists it and clears the choice, and the copy lists itself again with none. It follows only through the portal. The choice lives only between a death-screen click and the respawn, when nothing is assembling, so this was left. The death screen measures a station core's distance from its plot (millions of blocks); see the ideas.

### Reviewer's findings (2026-11-06), and what was done
1. The GameTest's choice assertion and the claim that the choice follows the core through assembly: dropped (see Known issues).
2. Rename and charge aboard a station failed in game, the screen closing at once: the screen and `usable` both use `canInteractWithBlock`.
3. `onCoreChanged` had no full-list check: it has now.
4. A core declined by a full list: its owner is told; it is tried again when it next loads (the default taken, under Decisions pending).
5. Death-screen distances from the plot: left, in the ideas.
6. `/clone` or Ctrl+pick-block gives two blocks one id: creative only, left.
7. Tests: an old list without `core` now has a unit test; a block entity without `id` takes a new one (`loadAdditional`), not tested alone; no portal case with a core aboard yet.

### Ideas for the owner (from the review)
- A debug command `core list <player>`: each entry's id, stored place, place in the world, whether its ship is unloaded or gone, and owned cores in loaded chunks missing from the list.
- Decide what a fourth core means (old saves can have more than 3): tell the player when one can't be listed, or count physical cores instead of list entries.
- Store each core's last known place in the world in its entry at `refresh`, so the death screen shows real distances for station cores.

## Decisions pending (for the owner)
Asked at the start of the 2026-11-06 7-hour stretch; the owner had gone, so these are the defaults taken (each easy to change):
- **Order of work:** land `ship-dust-drag`, `ship-crash-fast` and the three written fixes (Backup Core reworked after its review, railgun double catch, Tether Anchor on a ship); then the medium review fixes (ShipCrash, docked set-down, Replicator refund, machine drops, Spire crash, CogScript mixin, Remote Shell, Q/E, J key, held-body drawing); then Station Anchor A1/A2. Low batches and docs only if time is left.
- **A fourth Backup Core** (old saves can hold more than 3): it waits off the list and its owner gets a chat line saying it isn't listed; it joins when a slot frees and it next loads. (Other choices: take the next free slot at once; count physical cores and refuse placing while 3 exist.)
- **`core list <player>` debug command** (the reviewer's idea): built as its own small PR after the Backup Core fix, listed in `docs/debug-commands.md`.
- **Station Anchor:** A1, then A2 with the reviewer agent and the ship-layer fuzz; each lands once verified and reviewed.
