## Body: the Tractor Beam drags by size class (2026-12-08, tractor-pull-by-size)

- The size class data gains an optional `tractor_most_mass` (data first): the Drone 50, the Mech 200; the bigger classes set none and take the Mech's (the biggest smaller class that sets one), then the config `tractorMostMass` (200) as the fallback (the owner's answer, row n1207c-more-min-size, asked in chat). The rule is `ship/TractorRules.mostMass` (no level); `TractorBeam.mostMass(player)` reads the body's size class.
- A vessel too heavy says its mass and this body's limit in the action bar ("Tractor Beam: that vessel weighs 100; this body drags up to 50."); the tooltip names both numbers.
- Tests: `TractorRulesTest` (the Drone 50, the Mech 200, the bigger classes take the Mech's, the nearest smaller class's number, the config when none sets one, the tooltip's numbers are the built-in ones); `AeronauticsGameTests.aDroneCantDragWhatAMechCan` (a 100-stone vessel: a Drone's beam does not move it, the same body as a Mech drags it in).
- Docs: `docs/design/body.md` ("Limits by size"), `docs/design/extension-points.md` (the size class's new field).
- Not seen in a client: an action-bar line and a tooltip line, both covered by the tests above.
- Known issues: none.

## Decisions pending
- n1208j-da-tractor-inherit (decided alone): a size class with no `tractor_most_mass` takes the number of the biggest class of its rank or below that sets one, then the config; why: "bigger inherit 200 unless set" from the plan, and a pack's new class behaves like the class it grew from.
