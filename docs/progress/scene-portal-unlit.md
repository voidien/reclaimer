## Tests: the portal scene test takes its two portals down when it ends (2026-11-30)
- **What changed:** `TestScenesGameTests.thePortalScenesDriftAShipAtALitPortal` built the `portal_loose` and `portal` scenes and took away only their ships. Their two lit portals (144 panes) stayed on deep space's pane list for the rest of the run. Every 2 ticks while a ship existed, the ships' look at portals searched them, which is what made every batch after `scene_portal:0` slower from 11-29 on (verify's main suite went from about 315 s to 485-560 s; the cause and the game-side fix are in portal-scan's note). The test now takes both portals down after removing the ships, which takes their panes off the list. It also checks that none of their panes is still listed.
- **Tests:** test only.
  - `tools/fault.py` with the two take-downs removed: the test fails on "the portal scenes left 144 of their panes on the level's list".
  - The scene test passes with them (`tools/gametest.sh main thePortalScenes`).
- **Not changed:** the `scene portal` and `scene portal_loose` debug commands still leave their portal lit, as a scene should for a player to look at.

## Decisions pending (for the owner)
- None.
