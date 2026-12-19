## CC: vr_repair_short, a Repair Bay tells its computers when it goes short

- Closes: n1218k-idea-repair-short-event
- A Repair Bay whose work on the vessel it holds goes short now tells it: the API event `RepairBayEvent.WentShort` (the dust kind, the item or the FE a block it lacks), and through `CCEventBridge` the CC event `vr_repair_short` to the computers listening to the bay, with the vessel's name and the same `lack` table `getWork` gives (`{dust = kind}`, `{item = id}` or `{energy = FE a block}`). A factory script feeding a bay waits on it instead of polling `getStatus`.
- Told as the bay goes short, again when what it lacks changes, and for the same want again only after it has worked 20 ticks without going short (`RepairBayBlockEntity.SHORT_QUIET`): a bay on a trickle of power goes short after every block and tells it once.
- Docs: `docs/CC_PERIPHERALS.md` (the bay's events), the ROM help pages (`tools/cc_wiki.py --rom`), `docs/design/extension-points.md` (`RepairBayEvent`).
- Tests: `BayCCGameTests.aBayGoingShortTellsItsComputerOncePerWant` (spot 1_545_000: short of an item or dust, then of energy, then fed 200 FE every 4 ticks with no third event, then done; the addon event heard each short with the bay reading short); `aRepairedVesselTellsItsComputerAndGetsItsCopy` now expects the short before the done.
- Not seen in a client: the only text a player reads is the CC help page, written by `cc_wiki.py --rom` from the same table.

- Review: the bay remembers every want it told for the vessel it holds (not only the last), so dust and energy taking turns are each told once; emptied once it works 20 ticks unshort or holds another vessel. The two resets and the turn-taking case have no test of their own (the trickle test never works 20 ticks unshort).

## Decisions pending (for the owner)
- (n1219b-da-short-event-api) The event goes through a new API event, `RepairBayEvent.WentShort`, as every other CC event does (an addon can hear it too); the same want is told again only after 20 ticks of work without going short, so a trickle-fed bay tells it once. Undo: a CC-only event, or a different quiet time.
