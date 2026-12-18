## Docs: flyer-look, the portal_flyer scene looked at in the test client (2026-12-18, flyer-look)

- Ran `/void_reclaimer scene portal_flyer`, `/vrclient flyroll 30` and readouts every few seconds (`/vrclient orientation`, `debug portal why`, `debug portal crew`, `/data get entity @s Dimension|Pos`) in the headless client, twice. The flyer was never crew ("aboard no ship: a pane sends it alone", "frame: none (not held)"): the ship crossed to ruined_earth with 0 crew and the flyer went through the pane alone, coming out at 0, 274.9, 464 with view yaw 0, pitch 0, roll 0, then died of the fall (no Space held). So the roll through a crewed crossing (`ClientFlightRoll`, `CrossingRoll`) is still unseen: known issue `flyer-roll-crossing` keeps open, with the findings and what the scene needs (the flyer must be crew: standing on the deck as Sable tracks it, or held).
- New known issue `flyer-look`: `debug portal why` said "in the pane ...: sent on alone" for a Mech resting flush against the frame's bottom beam that the game rightly never sent (the readout counts the box's face; vanilla insets the box).
- Client look: two runs of `scene portal_flyer` in the test client, readouts and shots in `~/Projects/reclaimer-audit/solo-1218/flyer-look/` (drive.log, drive2.log, pf-*.png, pf2-*.png).
- No game code changed.

## Decisions pending (for the owner)
- (n1218h-da-flook-open) Kept `flyer-roll-crossing` open, not fixed: the look could not reach a crewed crossing, since the scene's flyer is never crew; recorded what the scene would need rather than changing the scene in a docs PR. Docs, decided alone.
