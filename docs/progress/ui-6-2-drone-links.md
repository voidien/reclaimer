## UI 6.2: helper drone links you can see (2026-11-07)
- The first step of Phase 6 (tools in the world). Linking a Helper Drone had no picture: the links were only chat lines when clicked, and a drone in flight showed nothing of what it was doing.
- Now, while a Helper Drone item is in either hand (`client/render/HelperLinksRenderer`, drawn after entities as lines and labels, so chunk rendering is untouched):
  - the item's own links are outlined in AI cyan, with a label each ("Source", "Mine near here", "Collect point", "Destination") and the route between them;
  - every drone within 64 blocks shows its links and route fainter, a line to where it is flying now in its status colour, and a mark over it: a glyph and a word, "✓ Working", "… Waiting", "▲ Low: going to charge", "▲ Blocked", "+ Charging", "- Idle: no links".
- The drone syncs its four links (`OPTIONAL_BLOCK_POS` entity data) and its status (`helper/HelperStatus`, worked out on the server each tick, since blocked and going home are server-only state). The pure parts are `helper/LinkMarks`: the marks, the legs between them and the link the drone is heading for.
- **Fix on the way:** the client never had a drone's links before, so `moving()` always read the ferry phase there, and miners and collectors never played the thrust animation in flight. They do now.
- `HelperStatus` is a fixed set (each value is a word over the drone, not content), listed in `docs/design/extension-points.md`.
- Tests: `LinkMarksTest` (6: marks, legs, heading for each job, the status order, an unknown id reads as idle); GameTest `aDronesLinksAndMarkAreSynced` (a ferry's and a half-linked miner's synced links equal their links, the ferry goes Working then Waiting at an empty chest, the half-linked one is Idle); the steering test now checks Blocked, the battery test Going home and Charging.
- Seen in a client (`/void_reclaimer scene drones`, 1280x720): link boxes, routes and the heading lines draw; marks read "✓ Working" and "… Waiting"; ✓ ▲ … + - all draw in the game's font (✓ from the fallback font, thinner). The first labels drew at about 60 % brightness, because they were drawn only in the see-through pass; they now draw like vanilla name tags, faint through blocks and in full colour in front. The labels are in the world, so the GUI scale does not change them. Fault checks: a status stuck at Working fails the sync, steering and battery tests; a miner's mine link not synced fails `aDronesLinksAndMarkAreSynced`.
- **In-game checklist:** place two chests, link a Helper Drone (source, destination) and release it. Hold a second Helper Drone item: the two chests are outlined faintly with a line between them, the drone has a line to the chest it is flying to and "✓ Working" over it. Empty the source: "… Waiting" in grey. Link the held item to a chest: a bright box labelled "Source". Put the item away: everything disappears.

## Decisions pending (for the owner)
Made without the owner; look and wording:
- **The glyphs and words** of the marks (above), from the style guide's shapes, so a status reads without its colour.
- **Colours and shapes (reclaimer's ruling as UI owner, 2026-11-07):** green ✓ for Working; caution amber ▲ for Blocked and for going to charge, since both are fixable, not broken (red ■ stays for empty or broken, and 6.2 shows nothing broken); a neutral grey "…" for Waiting, since a drone waiting for work is not a problem, which keeps it apart from Blocked; cyan + for Charging; grey - for Idle.
- **64 blocks:** drones further away show nothing.
- **Placed drones at 45 % opacity**, so the held item's own links stand out.
- **Labels are seen faintly through walls**, like name tags, so a drone behind a station still says what it is doing.

## Ideas for the owner
- A miner's mine radius drawn as a faint sphere around its mine point, so the player sees which rocks it will take.
- A mark for a low battery while still working ("✓ Working, low"), before the drone turns for home.
