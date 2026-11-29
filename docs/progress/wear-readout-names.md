## wear-readout-names: the wear readout names a missing block as the game does (2026-11-28)

The known-issues sweep (the owner, 2026-11-28: worst for a player first, one branch per issue). A holo projector's "Vessel condition" readout named the blocks a vessel misses from their ids, so a Hull Plate read "Hull plating". Its lines are English made on the server, which was thought to know no block's name.

- **`ReadoutKinds.nameOf` (new).** A missing block is named by its English name, which the server has: NeoForge loads every mod's `en_us` into the server's language. A block the server doesn't know, such as a gone mod's, keeps its id's path as before.
- `Readouts.named` is unchanged: it still capitalises and cuts a name to fit a line, now given the real name.
- The deleted known-issues line, and the readout's content as answered on row `n1118c-wear-holo-lines` (share, counts, the three most missing), are unchanged.
- **Test.** `WearReadoutGameTests.aHoloProjectorAboardShowsItsVesselsCondition` now expects "  Hull Plate x1" where it held "  Hull plating x1", so the server's names are read in the GameTest server too. `ReadoutsTest` keeps feeding the pure lines an id's path.

Faults caught: 1 of 1. The block's name not looked up ("aboard it showed [... Hull plating x1]").

Not seen in a client: the name is read in the GameTest from the server's lines, which the holo shows as sent.

## Decisions pending (for the owner)
- None.
