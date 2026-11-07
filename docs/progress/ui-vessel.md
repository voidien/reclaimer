## UI 7.1b: block ships are vessels (2026-11-07)
- The owner's call on the plan page (2026-11-06): a ship built from blocks (a Sable sub-level with a Helm and thrusters) reads **vessel**, so "ship" no longer means two things beside the Frigate size class (7.1a). Display text only: ids, keys, payloads and debug output keep "ship".
- `datagen/ModLangProvider`: "ship", "ships" and "block ship" in every lang value become "vessel", "vessels" (messages, the pilot HUD's "NOT ON A VESSEL" / "NO VESSEL", the key names "Vessel: Roll Left" and the rest, "Toggle RCS Lock (vessel)", the Helm hint, the Gyroscope's goggles line, the hull, thruster, Helm, clamp, envelope and Tractor Beam descriptions, the ship portal's messages). 54 lines.
- The Titan saucer's tooltip says "a body over 60 blocks long", not "a vessel": a Titan is a body.
- `client/ponder/MachineScenes`: the Ponder titles and texts for the Chemical Thruster, the Forge Energy parts, the Docking Clamp and the Helm (15 lines), and `docs/ponder-catalog.md`'s three titles.
- New `ShipWordsTest`: no lang value says "ship" or "ships" but the relic and schematic logs (`log.*`, the story's own ships); the size class reads Frigate. Config tooltips are left out until 7.1c.
- **In-game checklist:** Options > Controls: the Helm keys read "Vessel: Roll Left" and so on; `scene ship`, `debug sit`: the Helm hint says "The mouse turns the vessel"; sit in a Helm placed in the world, not on a vessel: the pilot HUD says "NOT ON A VESSEL"; the Helm's Ponder title is "Flying a Vessel from the Helm".

## Decisions pending (for the owner)
- **What reads vessel** (made without the owner): every lang value but the relic and schematic logs (`log.*`: the story's ships stay ships) and the body socket names. The config screen's names and tooltips (40 entries such as "Ship frame range") get their own PR, 7.1c.
- **The Titan saucer's tooltip** says "a body over 60 blocks long" (it said "a ship"): a Titan is a body, not a vessel.
- **Ponder scene ids stay** (`ship_parts` and the rest); only their titles and texts change.
