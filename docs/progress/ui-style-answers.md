## UI 4.3c: the owner's answers to 4.3a and 4.3b (2026-11-07)
- The owner answered six of the 4.3 calls on the decisions page (https://claude.ai/artifact/CMS2fv2ALcGZQ365tAcaLG), each against the default built:
  - **One red for text and marks alike:** `Kit.CRITICAL` is the status red `#C8363B`, not the lighter `#F27270`. `KitColoursTest` holds it to a 2.5:1 floor (it reads at 2.68:1 on the plum) instead of 4.5:1, so it can't get darker.
  - **Worse stats dim, with a down arrow, no colour:** in the assembly view a stat a swap makes worse reads `5.0 > 4.2 ↓` in `Kit.DIM`; better stays green.
  - **A pulsing outline for a Blueprint's wanted sockets:** the socket keeps its own marker colour (by kind, or a worn part's tint) and gets an 11x11 ring round it whose alpha rises and falls every 1.2 s (`AssemblyMarkers.pulse`).
  - **Sunlight back to yellow:** the Backup Core's sunlight bar is `#FFE08A` again.
  - **The reserves back beside the body:** the inventory's dust reserves sit under the body preview on the right again, where they were before 4.3b (the box ends at 152); the band stays closed, so the preview starts at the tab bar and is 132 px tall, 20 more than before 4.3b. The space under the hotbar is empty again, as before 4.3b.
  - **The blueprint grid back to steel blue** `#4C7FA8` on the view's navy.
- Tests: `AssemblyMarkersTest.aWantedSocketsRingPulsesInItsOwnColour`; `KitColoursTest` with the critical floor.
- Seen in the client (1280x720, GUI 3): the steel-blue grid; the ring pulsing round the Back socket after a Blueprint of the basic mech was saved and two thrusters taken off; the reserves under the body; the yellow sunlight bar; Core Mk II's preview reading `4.3 > 4.6 ↓` and `0.035 > 0.033 ↓` dim beside green energy and sun charging.
- **In-game checklist:** carry a saved Body Blueprint, take a part off, open the assembly view: the socket that differs pulses. Hover a heavier part: the worse rows are dim with ↓. Open the inventory: the reserves are beside the body. Open a Backup Core: the sunlight bar is yellow.

## Known issues
- **The change box can run past the view's left edge:** with a long label and a long value (Core Mk II: "Sun charging" and `0.035 > 0.033 ↓`) it is about 14 GUI px wider than the view at 1280x720, so it covers the tree's edge. It draws on top, like a tooltip, and stays readable. The arrow added about 10 px of that. Shortening "Acceleration" doesn't help, because "Sun charging" is as wide. A fix would put a value under its label when the box doesn't fit.

## Decisions pending (for the owner)
- **Which red is the one red** (made without the owner): the status red `#C8363B`, the one already in the style guide's palette and the textures. If you meant the lighter `#F27270` for both, it is one constant in `Kit`.
- **The grid's label stays dim** (made without the owner): the answer was about the grid lines; the label was steel blue too before 4.3b, but a text colour comes from the one set.
- **Better stats stay green with no up arrow** (made without the owner): the answer named worse stats only.
- **The pulsing ring is the marker's own colour** (made without the owner), not white, since white was the colour you set aside.
