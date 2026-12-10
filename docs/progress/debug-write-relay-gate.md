## debug control write says which of the network gate's two reads stopped a write (debug-write-relay-gate)

2026-12-10, debug aid, read-only. The idea of both `grid-relays` reviews (the post-merge review and its fix's builder): a write stopped at the network gate printed "stopped at gate 7" whether the block was out of reach or reached but listed on no far grid, and telling them apart took a test.

## What was built
- `debug control write`, stopped at the network gate, adds two lines (`ControlWriteDebug.networkLines`): the network's reading from the body at the block (reached or not, strength, hops), and, for a block let past the listed gate only as a far grid's row (`RelayGrids.mayList`), whether a far grid the answer sends lists it (`RelayGrids.lists`), else "not asked". Both read as the gate reads them; nothing is loaded or written beyond what the command already did.
- `docs/debug-commands.md`'s row says so.

## Tests
- `GridRelayGameTests.aLitRelayInReachListsItsShipsGridAndOneOutOfReachDoesNot` reads the lines for the chest a listener dropped (reached, listed on a far grid: no) and for it out of reach (not reached). Fault-checked: the far-grid line always "yes"; the reading always "reached".

## Decisions pending (for the owner)
- (Decided alone: debug aid.) Built under the standing yes for read-only debug commands, while the stretch's approved PRs waited on their lanes; the lines' wording.

Not seen in a client: a debug command's chat lines.
