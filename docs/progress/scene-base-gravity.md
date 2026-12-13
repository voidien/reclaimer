## Debug tools: the base scene's station and vessel have gravity (2026-12-13, scene-base-gravity)
The owner, in the play test: "in the base scene, and other future scenes with vessels or stations, let's make sure there is a gravity generator so the player sticks to the floor."
- `debug/BaseScene`: a Gravity Generator set in the floor of the station's machine room (`STATION_GRAVITY`, a 15 x 8 x 9 box over both decks and out over the porch) and of the vessel's hold behind the bulkhead (`VESSEL_GRAVITY`, 7 x 4 x 5 over the cockpit and the hold), each facing up with Crafts & Additions' endless source beside it in the floor (`FrameScenes.ENDLESS_ENERGY`, now package-visible), so the fields never go dark. Chat says so.
- For later scenes: `docs/debug-commands.md`, "Ready-made setups", now opens with the rule (a scene with a vessel or a station gives it a powered Gravity Generator in its floor); the `scene base` row names both fields.
- Tests: `BaseSceneGameTests` checks each generator faces up, is on, holds energy and has its box.
- Seen to fail: `tools/fault.py` with `~/Projects/reclaimer-audit/solo-1213a/scene-base-gravity/faults.txt` (the station's generator left out; the fields left spheres).
- Not seen in a client: the next pack carries it; the camera check tool is to walk the decks.
- Ref: `scene-base-gravity`.

## Decisions pending (for the owner)
- (n1213a-da-scene-base-gravity) The base scene's generators run on Crafts & Additions' endless source, as the frame scenes' do, not on the scene's Hull Batteries: a battery would carry a 15 x 8 x 9 field for only minutes.
