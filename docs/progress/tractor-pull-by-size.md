## Body: the Tractor Beam drags by size class (2026-12-08, tractor-pull-by-size)

- The size class data gains an optional `tractor_most_mass` (data first): the Drone 50, the Mech 200; the bigger classes set none and take the Mech's (the biggest smaller class that sets one), then the config `tractorMostMass` (200) as the fallback (the owner's answer, row n1207c-more-min-size, asked in chat). The rule is `ship/TractorRules.mostMass` (no level); `TractorBeam.mostMass(player)` reads the body's size class.
- A vessel too heavy says its mass and this body's limit in the action bar ("Tractor Beam: that vessel weighs 150; this body drags up to 50."); the tooltip names both numbers.
- Tests: `TractorRulesTest` (the Drone 50, the Mech 200, the bigger classes take the Mech's, the nearest smaller class's number, the config when none sets one, the tooltip's numbers are the built-in ones); `AeronauticsGameTests.aDroneCantDragWhatAMechCan` (`aTractorBeamWontDragAHeavyShip` now drags a 200-mass vessel with a Drone, no config set; a vessel of 75 stone, 150 mass: a Drone's beam does not move it, the same body as a Mech drags it in).
- Docs: `docs/design/body.md` ("Limits by size"), `docs/design/extension-points.md` (the size class's new field).
- Not seen in a client: an action-bar line and a tooltip line, both covered by the tests above; owed to the stretch's batch client look (the owner's rule of 2026-11-16 lets it wait to the stretch's end).
- Old wording: none.
- Seen to fail (`tools/fault.py`, 3 of 3 caught): the Drone's `tractor_most_mass` 50 to 500 in the generated `drone.json` ("a Drone drags up to 500.0"); the drag reading the config again ("a Drone dragged a vessel of 200.0"); the rule taking a bigger class's number (three of `TractorRulesTest`'s four rule tests).
- Known issues: none.

## Decisions pending
- n1208j-da-tractor-inherit (decided alone): a size class with no `tractor_most_mass` takes the number of the biggest class of its rank or below that sets one, then the config; why: "bigger inherit 200 unless set" from the plan, and a pack's new class behaves like the class it grew from.
