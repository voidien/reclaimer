## Tooling: debug far held and debug spires claims (2026-12-09, debug-claims-held)

- Two small read-only readouts from `docs/debug-tools-backlog.md`, "Next", built under the owner's standing yes for read-only debug tools (both ideas answered Later on 2026-11-28). The third named there, n1201g-randomtick-in-wear, was built already (`debug blockwear`'s random tick line, 2026-12-03); the backlog now says so.
- `debug far held` (t1128a-far-held-debug, `debug/FarHeldReadout`): the chunks of the level a far screen holds now, read from the chunk tickets of `FarMenus`' ticket type (`FarMenus.screenTicket()`), each with its corner block and whether it is a machine's own (ticking, 2 chunks round) or a cable run's (loaded, not ticking), by the strongest such ticket.
- `debug spires claims` (t1128a-spire-claims-debug, `SpiresReadout.claimLines`): each sector held by a Spire's pulse, by sector, where its Spire stands and whether that tower is at work, idle or not in loaded chunks. Read with `getExistingDataOrNull`, so a level with no claims stores none.
- Tests: `FarHeldReadoutTest` (3) and `SpiresReadoutTest` (3 more) read the lines; `FarHeldReadoutGameTests.debugFarHeldListsTheChunksAFarScreenHolds` puts a far screen's tickets on the test's chunk and reads it listed, first as a run's chunk, then as a machine's, and not before.
- Seen to fail (`tools/fault.py`, 6 of 6 caught): any ticket taken as a far screen's; a weaker ticket's level read; the radius label off by two; the full level off by one; the claims left unsorted; an unloaded tower called idle.
- Docs: `docs/debug-commands.md` (two rows), `docs/debug-tools-backlog.md` ("Built on 2026-12-09").
- Not seen in a client: debug commands' chat output; no player text changed.
- Known issues: none.
- Closes: t1128a-far-held-debug, t1128a-spire-claims-debug

## Decisions pending (for the owner)

- (n1209m-da-claims-held) Tooling: `debug far held` and `debug spires claims` built under the standing yes, read only, as sub-commands of the existing `debug far` and `debug spires`.
