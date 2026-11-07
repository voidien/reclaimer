## UI 5.3b: docking mode on the pilot's HUD (2026-11-07)
- Plan step 5.3 (docking mode), part b: the client draws the way in that part a works out on the server (the Helm's `Readout.approach`).
- **The target** (`client/hud/DockingLayer`, layer `void_reclaimer:docking`, over the prograde marker): on the cell in front of the clamp's face, four corners round a dot, 11 px square like the prograde marker so the two read apart. Green when the clamp would take the vessel, red for two seconds after it turned the vessel away, otherwise cyan. Off the screen it waits at the edge in its direction, dim. It moves out of the top pieces' boxes like every other mark (`HudKeepOut`). It is drawn after the rows, with the text flushed first (text is batched and would land on top), because close in the clamp's front cell is often just under the crosshair, where the block is.
- **The block**: four centred rows, 14 px under the crosshair, top first:
  - the station and how far the hull is from that cell ("DOCK DockAhead: 3.5 b");
  - the closing speed ("CLOSING 0.8 b/s", or "BACKING OFF 0.4 b/s");
  - the alignment against the tolerance ("YAW 3° LEVEL 1° MAX 10°"), amber past it;
  - the verdict:
    - a refusal first, red ("TURNED AWAY: LINE UP", "TURNED AWAY: NO ROOM");
    - else what the clamp still needs, amber (power, then a clear face, then lining up);
    - else "READY: TOUCH THE CLAMP", green.
- Code:
  - `client/hud/DockingLayer` (new);
  - `ProgradeLayer.draw`, shared;
  - the layer in `VoidReclaimerClient`;
  - `hud.hiddenLayers`'s comment lists `docking`;
  - eleven `hud.void_reclaimer.docking.*` lang keys.
- **Tests:**
  - `DockingLayerTest`: the target's shape; the verdict's order and its colours; the rows; every row within the block's 188 px (the hotbar and its gaps); every verdict within the 136 px left at GUI 320 x 240.
  - `HudSlotsTest.theBottomOfTheScreenClearsAtAnyWidth` now puts the block on screen at every GUI size, for a pilot on a ship.
- **In-game checklist:**
  1. `showcase build station`, `showcase tour station`, `debug sit`.
  2. The block reads the station, 0.0 b, and "CLAMP NEEDS REDSTONE".
  3. The target sits on the clamp's front cell.
  4. Pull the lever: the vessel docks and the block goes.
  5. Fly off: it comes back within 64 blocks.
  6. `hud docking` while seated: the block clear of everything at all eight GUI sizes; at 320 x 240 only the station row is cut.
- **Seen in the client (2026-11-07):** steps 1 to 3 and 6. The block read "DOCK Showcase station: 0.0 b", "CLOSING 0.0 b/s", "YAW 0° LEVEL 0° MAX 10°" and an amber "CLAMP NEEDS REDSTONE"; with the bow already in the front cell, the target waits dim at the bottom margin over the verdict, like the prograde marker. Not seen: step 4 (the lever could not be reached from the seat in the headless client); the block going while docked is 5.3a's server rule (`HelmBlockEntity` sends no approach while docked).

## Known issues
- A hint card above the hotbar (for example "Helm linked" on first sitting) covers the block's top rows until it goes, about 20 seconds. Both are short-lived; left as is.

## Decisions pending (for the owner)
- **The block sits under the crosshair, in the centre slot** (made without the owner). Putting it in the stack right of the hotbar would make that stack too tall for the smallest GUI. Under the crosshair, the eye is already on the target.
- **The colours are the kit's green, amber and red for the verdict, with the pilot's cyan for the rest** (made without the owner). This follows the owner's "one red" answer.
- **On the smallest screens the rows are cut** (made without the owner). Under 382 x 287 GUI px (320 x 240, 341 x 256) the edge pushes the attitude rows in beside the block, so its rows get the 136 px between them and the middle. The verdicts were shortened to fit that ("CLAMP NEEDS REDSTONE", "TURNED AWAY: NO ROOM"); the alignment row at its widest is cut there. The other way, moving the block over the crosshair, would meet the top-centre stack.
- **The chat draws over the block** (made without the owner), as it does over the crosshair: at its default width it crosses the screen's middle under 640 GUI px, so the block does not push the chat up (that would lift it over the crosshair). `HudSlotsTest` lets the two meet and nothing else.
- **No drift rows** (made without the owner). The sideways drift is in CC's `getApproach().drift`. The target shows where to steer.
