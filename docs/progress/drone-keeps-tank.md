## drone-keeps-tank: a Helper Drone taken back gives what fits of its tank and its item keeps the rest (2026-11-26)

Replay finding 78 (row `n1126h-drone-take-back-loses-tank`, built on its recommended option under the stretch's brief "fix what the replay finds"; the row stays open for the owner to change it). A collector taken back with 50 Metallic in its tank became an item with no dust: the 50 were gone, with no word.

- `HelperDrone.interact`: the taker gets what fits (`deliver`), as at a handover. `toItem` writes what is left as a new data component, `void_reclaimer:helper_tank` (`DustData`; absent when empty, so a plain drone's item is unchanged and still stacks as before). `HelperDroneItem.release` puts it back in the drone's tank; the item's tooltip says "Tank: 20.0 dust".
- The same `toItem` serves a drone that drops as an item and a drone body's held drones (`DroneBodies`), so those keep their dust too.
- Saved data: one new optional component; items saved before it read as an empty tank. `docs/design/extension-points.md` has its row.
- Test: `HelperCollectGameTests.aCollectorTakenBackGivesWhatFitsAndItsItemKeepsTheRest` (30 in the tank, room for 10: the store at its top, 20 in the item, no component from an empty tank, 20 in the drone set down again). Three faults caught.

Client look: in world `vrtest` a Helper Drone item with 20 Metallic in its tank: the tooltip reads "Battery: 100%", "Tank: 20.0 dust", "Collect dust at: 20100 202 20095 (brought to you)", each on one line. Released with a plain use, the drone's tank read 20.0 Metallic. The take-back itself was not clicked in the client (the GameTest runs it through `interact`). Picture `drone-item-tank-tooltip.png` in the replay's clips folder.

## Decisions pending (for the owner)
- Built without your answer, on the recommended option of row `n1126h-drone-take-back-loses-tank` (give what fits, keep the rest in the item). The row's other options: the rest is lost and a line says how much, or leave it.
