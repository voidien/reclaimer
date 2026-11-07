## UI 6.3c: goggles lines for the Holo Projector (2026-11-07)
- The plan's 6.3, last part (a: Helm and Docking Clamp; b: Station Core and Anchor; both done). Create's goggles and Jade now read the **Holo Projector**: what it shows ("Empty: a program or a Display Link writes to it", "Showing: N lines of text" (or "one line"), "Showing: Mission clock" and any readout by its lang name, "Showing: the model <id>", "Showing: the viewer's own body", the Ruined Earth or Dyson Sphere globe, "Showing: its vessel in miniature", "Showing: a map of the blocks around it", "Showing: the relay network"), then "Sneak-use: the next readout".
- New `display/HoloGoggles` (pure: the display to lines). The client already has the whole display in the projector's update tag, so nothing new is sent and no ticker is needed. `HoloProjectorBlock.sourceName` now asks it.
- Tests: `HoloGogglesTest` (3: empty and text, every mode, an addon readout named from the lang file or its id); GameTest `GogglesGameTests.theGogglesReadAHoloProjector` (main suite, at 219_280: empty, a clock readout, a relay map, and the update tag still carries the display).
- Fault caught: a relay map read as a block map (main GameTest). Not seen in a client (Jade shows any `Readout` the same way, seen for 6.3a and 6.3b).
- **In-game checklist:** look at a Holo Projector with Engineer's Goggles or Jade: "Empty: ..."; sneak-use it: "Showing: Mission clock"; `/void_reclaimer holo <pos> line 0 HELLO`: "Showing: one line of text".

## Decisions pending (for the owner)
- **The lines** (made without the owner): what it shows and the one thing a player can do to it (sneak-use for the next readout). Not shown: its colour, size, height or whether it turns to the viewer; say if any should be.
