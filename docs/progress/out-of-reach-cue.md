## The tool line says its reach, and "OUT OF REACH" while the trigger is held past it (2026-11-23, out-of-reach-cue)

The owner's answer on the Running page (row `n1123d-out-of-reach-cue`, "Build it"). In the belt-line playtest a tool held on rock past its reach did nothing and said nothing: a Mech's hand reaches 5.5 blocks and the Mining Laser 16, and the only cue was vanilla's block outline.

**Built (client only):** the active tool's line right of the hotbar (`client/hud/ModuleHudLayer`) reads the tool's name and the body's block reach, "Mining Laser 16 b"; the name alone where that does not fit, the short form at the smallest GUI, as before. While the attack or use key is held with the hand free, nothing is under the crosshair in reach, and a block stands along the view within 64 blocks, the line reads "OUT OF REACH 23 b" in amber: the distance to that block. `ToolReach` holds the rule and the numbers' form, pure. The long look runs once a tick and only while a key is held on nothing.

**Tests:** `ToolReachTest` (the numbers' form, when the cue shows, the cue never naming the reach's own number).

Faults caught, three of three after a green baseline: the "past the reach" rule dropped ("nothing ahead ==> expected: <false> but was: <true>"), the trigger not asked for ("no trigger held ==> expected: <false> but was: <true>"), and the cue free to name the reach's own number ("just past 16 is not '16' ==> expected: <16.1> but was: <16>").

Client look: on a Mech in the playtest world the line read "Mechanical Drill 5.5 b"; standing 9.5 blocks from the Fabricator with the hand free and the attack key held it read "OUT OF REACH 8.6 b" in amber.

**Defaults taken alone:** every tool shows the reach and the cue, not only the ones that dig (a Tractor Beam's line reads the block reach too); the cue needs a block within 64 blocks along the view, so a trigger held at empty space says nothing; both keys count as the trigger; the amber of the pilot rows.

The known-issues line "A tool held on rock past its reach does nothing and says nothing" (playtest-belt-line) is deleted.

- Closes: n1123d-out-of-reach-cue
