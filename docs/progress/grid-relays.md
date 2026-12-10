## Control Panel PR 61: Grid part 4, the grids your relays reach, listed below your own (2026-12-10, `grid-relays`)
`control/RelayGrids` reads every level's relay list (`Relays.of`): a lit relay aboard a ship whose place the body's signal reaches (`Signal.fromBody`, read once for the whole answer) names that ship. Each ship once, by its strongest relay, the strongest first, then by ship id, at most 8 (the owner's answer `cp-relay-grids`); the player's own grid's ship never. A loaded ship that can be a grid is listed by the player's own gather (`GridCensus.gather`, after `GridGatherEvent`), at most 64 rows, with a cut count; a ship not loaded is a header alone, named by its relay's place ("x, y, z": `RelayList.Entry` keeps no ship name), and nothing is loaded for it.

`ControlRows` sends each far grid as a section of its own between your own grid and Remote, kind `void_reclaimer:relay_grid` (`ControlRowsPayload.RELAY_GRID`), or `relay_grid_unloaded` for a ship not loaded. The tab draws them through the generic sections: the header reads "VIA RELAY: name", its count against 64, and a ship not loaded gets a "Ship not loaded" line under its header. A row listed above (your own grid, a far grid before) is not listed again, and a far list machine a far grid lists is left out of Remote, as one on your own grid is. A far grid's row does not light its open button from the `far_screens` tag (a far open reads only your own grid); it opens when it is on the far list.

**The answer's row cap:** `ControlRowsPayload.MOST_ROWS` stays 512 (a full grid and a full far list fill it, and the 1 MB packet holds no more at the caps), so the far grids share what is left after your own grid and the far list, in order. No codec changed, so `PROTOCOL_VERSION` is not bumped: the two section kinds are new `ResourceLocation` values in a field that already carried any.

**Writes (`ControlReach`, widened, control/CLAUDE.md):** the listed gate lets a block aboard a loaded ship with a lit relay of its level by (`RelayGrids.mayList`, no network); the network gate's one read (`Signal.fromBody`) then checks both that the block is reached and that it is on a far grid the answer lists (`RelayGrids.lists`: its relay reached, within the 8 grids and 64 rows). The network is still read once and last. A row past the far grid's cap is refused as out of reach.

`debug grid` gains the relay lines (shown with no grid too): every lit relay aboard a ship, reached (with strength) or not, and the far grids listed, each loaded or not, with rows kept and cut.

**Where the plan differed from the code:** the plan's lang value "VIA RELAY: %s" would not work through the generic section title (it takes the kind's words with no argument and puts the name after them with `control.named`), so the kind's words are "VIA RELAY" and the header still reads "VIA RELAY: name". The plan had one section kind; a second (`relay_grid_unloaded`) lets the tab say "Ship not loaded" without a payload field. `ControlLayout` changed a little (the cap shown, the not-loaded line, no tag-lit open), which the plan did not list.

Tests:
- `RelayGridsTest` (unit): each ship once by its strongest relay, strongest first, ties by id, capped; a far grid's rows capped at 64 and at what the answer has left; rows listed above skipped, the cut counted, a ship not loaded a header alone named by its relay's place.
- `ControlLayoutTest.aRelaysGridIsItsOwnSectionAndOneNotLoadedSaysSo` (unit): the far grid's header against 64, its machine lit only off the far list, the not-loaded header and its line.
- `GridRelayGameTests` (aero, batch `grid_relays`): the test deck's Relay lit and a player 20 blocks off on no grid: the deck's grid is a far grid listing its chest, a write to the chest passes every gate, `debug grid` names the far grid; carried 100,000 blocks off, the far grid is gone and the write stops at the network's gate. Nine lit relays on ships not loaded and a dark one: 8 headers alone named by their relays' places, nearest first, the dark one never, no chunk loaded.

Fault checks: see the PR body.

Client look: see the PR body.

## Decisions pending (for the owner)
- The far grids share what the answer's 512 rows leave after your own grid and the far list, so with both full no far grid row is sent (only cut counts); `MOST_ROWS` stays 512 because the packet holds no more at the caps (kind: implementation detail at the edge a player can see; reversible).
- Far grids ordered by their strongest relay's signal, strongest first, then ship id; past 8 they are left out with no line saying so (kind: screen layout, decided alone).
- A ship not loaded is named by its relay's block place, "x, y, z", with no dimension (kind: wording, decided alone).
- Header words "VIA RELAY" for both kinds, with "Ship not loaded" as a line under a not-loaded header (kind: wording and layout, decided alone).
- A far grid's row opens its screen only when it is on the far screens list, not from the `far_screens` tag as your own grid's rows do (kind: a gameplay rule, still a question: say if far grids' machines should open from afar too; that widens `FarMenus`).
- A write to a block past a far grid's 64-row cut is refused with "No signal reaches that block from here" (the network gate's words), since the gate that knows it is the network's (kind: wording, decided alone).
- A far list machine a far grid lists shows in the far grid, not Remote, as with your own grid (kind: screen layout, decided alone).
