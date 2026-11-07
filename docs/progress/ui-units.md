## UI 2.4a: one set of units and words (2026-11-07)
- **Distances are in blocks** everywhere the player reads them: "19 b" on the HUD (the Dust Sensor's CORE and EDGE, the tether, the wreck marker, station markers, the Relic Scanner, the Ore Prospector, the Signal Mapper's height range, the Wreck Finder's three marks), "blocks" in screens and tooltips (the Probe screen's range, the respawn cards' "N blocks from here"). `debug prospect` says blocks too.
- **Speeds are in b/s** (blocks a second) everywhere: the flight and pilot readouts, the thruster and lander tooltips, the Body tab and `body get`.
- **Health is in health points, the health bar's own count**, never hearts. The hull plating's tooltip, a section's "+N health", the Body tab's health and the assembly view's "Health" row no longer halve the points. The hull plating's Replicator descriptions say 4, 12 and 40 health (were 2, 6 and 20 hearts).
- `docs/design/ui.md`: a new "Units" section.
- Tests: new `UnitsInTextTest` (2): no line in the generated `en_us.json` gives a distance in metres, a speed in m/s or health in hearts, and the check catches what it should (and lets "the dust meter", "+%s more" and "mB" through). `StatDeltaTest` now expects the assembly view's health in points. Fault-checked with `tools/fault.py`: a generated `m/s` put back is caught.
- **Seen in the client** (world vrui1, a Mech): the HUD reads "0.0 b/s", "WRECK 55 b" and the map's "±256 b"; the Body tab "12.7 b/s" and "20 health · reach +1" beside the bar's "18 / 20"; the Hull Plating Mk I tooltip "+4 health"; `body get` "top speed 12.7 b/s".
- **In-game checklist:** fly: the speed reads "b/s"; inside a cloud with a Dust Sensor: "CORE 12 b"; hover a Hull Plating Mk1: "+4 health"; the Body tab: "20 health · reach ..." for the Drone, matching the bar's "20 / 20".

## Decisions pending (for the owner)
- **HUD distances are "19 b", screens and tooltips say "19 blocks"** (my call, from the plan's "blocks and b/s everywhere"): the HUD has no room for the word. Speed is "b/s" in both.
- **Health is counted in the bar's points** (my call): the HUD bar already showed "20 / 20", while tooltips and the Body tab showed hearts (10). The alternative was hearts everywhere, the bar included, which halves every number and gives halves.
- **Debug readouts keep m/s** (my call): `HandlingReadout` and the speedway are for building the mod, not play, and their tests read the numbers. A block is a metre, so the numbers are the same.
