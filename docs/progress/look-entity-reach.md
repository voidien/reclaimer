## look-entity-reach: the bare debug look names the reach for entities (2026-11-26)

From the replay sitting of 21:19: a sneaking click on the Helper Drone did nothing from about 4.5 blocks and worked from 4.1. A check in a copy of the save (a still drone, the Mech set at four distances): a click takes the drone at 2.6 and 3.8 blocks from the eyes and finds nothing at 4.4 and 5.0. The Mech's entity reach is 4.0 (`player.entity_interaction_range`), its block reach 5.5; the look's line printed "(reach 5.5 b)" for the drone too.

- `DebugLookClient.sayOnly` gives the entity reach when the pick is an entity, and `DebugLook.reportLine` says both when nothing is in reach: "nothing in reach (blocks 5.5 b, entities 4.0 b)".
- Test: `DebugLookTest.theBareLookSaysWhatAClickLandsOnAndWhetherTheToolReaches` (the three lines, and an entity's). Client only, a debug tool: nothing a player sees.

Known issues: none. The miss in play was the reach's edge with the Mech still drifting, not a fault.
