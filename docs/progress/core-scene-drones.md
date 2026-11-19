## 2026-11-19: the Station Core's Ponder scene names the drones
A known issue from the Charging Pad's Ponder scene (i077, 2026-11-12, `docs/known-issues.md`): only the Charging Pad's scene had a Helper Drone, the Station Core's said nothing of drones, and the drones had no scene. The drones have had their own scene ("Ferrying Items with a Helper Drone", `helper_drone`) since 2026-11-14, so only the Core was left.

- `client/ponder/MachineScenes.station`: after the Backup Core line, a fourth line, "Helper Drones near it charge, and a drone running low flies home to it, as to a Charging Pad", pointing at the Core. It says what `docs/design/plans.md` has built (the drones' battery: a Core within `helper.coreRange` charges them; going home: below `helper.homeBelow` a drone flies to the nearest Core or Charging Pad with power). Its words are `text_4` in `datagen/ModLangProvider` (where every Ponder line is written by hand, by its place in the scene), and the three after it move down a place to `text_5` to `text_7`.
- The known-issues line is gone, and so is the Artificial Mass line "goggles and Jade energy line is ungrouped (15000 / 20000 FE)": checked, both read `EnergyLine.goggles` (`ArtificialMassBlockEntity.goggleLines`, which `addMachineLines` gives Jade), so it was stale.

Client look: in the test client (`quick.sh ponder station_core 2 14`) the new line shows at about 16 s beside the Core's top, "Helper Drones near it charge, and a drone running low flies home to it, as to a Charging Pad", in four lines that fit the box; the Docking Clamp lines follow it.

Three more lines of `docs/known-issues.md`'s "Still to look at" go, seen in the test client on 2026-11-19 (main at 80d1d9ff4):
- the "Standing" log's words: opened with R after `milestone grant @s void_reclaimer:monolith_risen`, the Journal shows "Log: Standing" and its text ("Printed stone on ground that was ash. Nothing I carried up from the void: it stands..."), and the toast before it reads "Log: Standing / Press R to read it in the Codex.";
- JEI's "+" on the Fabricator's own recipe category, opened over `debug screen fabricator`;
- a real map beside a long storm line: a Mech with a Signal Mapper in head 0 and a Storm Scanner in head 1, an ion storm started, swept over the eight GUI sizes (`quick.sh hud`): the map's square and its "±256 b" stay clear of "Ion storm in 9 s: take cover, strength 78%" at every size, and at 320x240 the storm line wraps to two lines short of the map.

The helper drone's nose line stays: from 2.2 blocks at the eyes, one shot of six caught the drone, parked, side on (its pointed end ahead, the exhausts behind), which says nothing of whether it faces its travel.
