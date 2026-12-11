## UI: the Signal Mapper's map says STORM rather than going away (2026-12-11, map-storm)

- The UI audit's top right ("an ion storm blinds the map without saying so on it"; proposal: "a storm draws a static pattern and the word 'STORM' on the map"): while weather scrambles the sensors, a map heard lately now keeps its corner, ground and frame, and its square shows grey static, new each tick (still with `reduceFlashing`), 20 dashes at the least and up to 80 more at full strength, with STORM in the caution colour on a dark strip across its middle. No label or signal words under it; the corner's keep-out box and `bottom()` (where the Swarm Uplink's lines start) shrink to the frame. Before, the map vanished for the storm and came back after. `SignalMapperLayer.face(mapHeard, scramble)` and the fixed set `SignalMapperLayer.Face` (NONE, MAP, STORM; in `docs/design/extension-points.md`).
- Tests: `SignalMapperFaceTest` (a storm's face where the map was, nothing with no map heard; more static the stronger, capped); faults 3 of 3 caught.
- Client look: see below.

## Decisions pending (for the owner)
- n1211x-da-map-storm-face: in an ion storm the Signal Mapper's map keeps its corner and shows static with the word STORM (new lang line `hud.void_reclaimer.signal_mapper.storm`) instead of vanishing; no label under it. (Decided alone: screen layout and wording, the UI audit's proposal.)
