## Machines: the earlier minds' Dyson ruins, dead satellites, truss pieces and shell plates (2026-12-08, dyson-ruins)

- The ambience plan's `dyson-ruins` (the owner's answer n1207d-dyson-ruins, both: the earlier minds' failed shell, whose plates drift far out, and their unfinished swarm, dead satellites and trusses in a band nearer home). Three hand-drawn templates in `tools/relic_templates/` (`dead_satellite.txt`, `truss_piece.txt`, `shell_plate.txt`; `.nbt` written with `python3 tools/relic_templates.py`), built-in relic designs of the mind kind, one per relic region like any wreck: the dead satellite (weight 4) and the truss piece (weight 3) from 6,000 to 14,000 blocks from spawn, the shell plate (weight 3) from 25,000 out. A new `templateIn` in `BuiltinRelics` gives a template design a distance band.
- Each holds one locker with the parts it was built from (new loot tables `prize/dyson_satellite`, `prize/dyson_truss`, `prize/dyson_shell`), never a finished payload, so a launch still takes the Assembly Rig's work; their blocks salvage as any wreck's. No core: like the comms buoy, opening the locker darkens the wreck's beacon.
- Tests: GameTest `DysonRuinGameTests.eachRuinGeneratesWholeAndSalvagesToDysonParts` (each is a registered mind design from its template, lies in its band, comes out whole at damage 0 with its panels, rails or hull and one locker, and its prize over 40 fixed rolls gives exactly its parts and no payload).
- Seen to fail: 3/3 GameTest faults on the generated data: the dead satellite's loot table giving a swarm satellite payload in place of the solar sail ("dead_satellite's locker gave …"), the truss piece drawn from the dead satellite's template ("truss_piece has 28 of relic_casing, not 52"), and the shell plate's least distance cut to 2500 ("shell_plate does not lie from 25000.0").
- Docs: `docs/design/machines-and-materials.md` ("Older ruins").
- Not seen in a client: the three ruins' look (`/void_reclaimer relic build dead_satellite`, `truss_piece`, `shell_plate`), for the stretch's batch client check.
- Known issues: none. The swarm's band is a distance from spawn, as deep space has no place for the sun; the ruins are not in the showcase's relic room.

## Decisions pending (for the owner)

- (n1208k-dyson-ruin-places) Numbers: the swarm's ruins from 6,000 to 14,000 blocks from spawn (deep space has no sun to lie near, so spawn stands for home), the shell's plates from 25,000 out; weights 4 (satellite), 3 (truss), 3 (plate). Default: these.
- (n1208k-dyson-ruin-loot) Balance: each ruin's locker gives the parts it was built from (solar cells, composite plates, now and then a solar sail; alloy sheets, shielding tiles, now and then a precision frame; shielding tiles and alloy sheets), never a finished payload. Default: these.
- (n1208k-dyson-ruin-shapes) Art: the three shapes as drawn (two panel wings on a bus; a braced girder torn off; a curved plate with a broken edge). Default: these until changed.
