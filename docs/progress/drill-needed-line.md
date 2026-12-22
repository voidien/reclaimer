## 2026-12-21: Rock says it needs a drill (`drill-needed-line`)

Found in the survival pass of 2026-12-20 (finding 38): a new Drone held the mining key on an asteroid with the Nanite Swarm chosen, and nothing broke and nothing was said.

- The game had the line, "This rock needs a powered Mechanical Drill or Matter Harvester.", but sent it only when the rock breaks, and without a drill it never does (the break speed is 0). It now comes on the action bar as the body starts on the rock, as a heavy part already names its cutter.
- Not said with a digging tool chosen: a busy hand has "EMPTY HAND NEEDED" and an empty battery "LOW POWER" on the HUD. Not in Creative, nor to a turtle.
- Docs: `docs/design/ui.md`.
- Test: `MiningLaserGameTests.startingOnRockWithNoDrillSaysWhatItNeeds` (a new Drone on rock and on dirt; a Mining Laser with a free hand and a busy one).
- Faults (`tools/fault.py`): caught (2 of 2, in the ship that merged this): the line never sent as it starts; the line sent with a laser and a busy hand too.
- A row on the Running page (decided alone, yours to undo): `n1221j-da-drill-needed-line`.

Client look: a Drone with no drill holding attack on Silicate Asteroid Rock reads "This rock needs a powered Mechanical Drill or Matter Harvester." (2026-12-21).
