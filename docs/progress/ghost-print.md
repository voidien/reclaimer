## Print mode for ghosts
- With a ghost in reach, holding right-click with the Swarm fills its next cells by itself, as the owner chose: no aiming and no strays, fed from the offhand and then the pack. The T14 found that placing by aim would make four pylons 40 to 75 minutes of clicking, and that a click on stone fell through to placing by hand.
- When the offhand runs out, the Swarm refills it from the pack, for any block.
- The ghost looks at what's left five times a second rather than every frame, and above the layer being filled it draws only the skin, for a pylon's 2,571 cells.
- A click on a block with a block entity still uses it, so the Monolith's screen and a chest open as ever beside a ghost, and sneak still builds by aim.
- From the T14's review in a real client: printing no longer seals in a body standing in the footprint, a block in a ghost's way is named instead of giving wrong advice, a print that places nothing wears no tool, and the Swarm takes the nearest ghost. `debug village` lists the cells in the way.
- **Known issues:** near a ghost, a click on a block with no block entity or menu, such as a lever, a door or the top of a Helm, prints instead: change tool. One pylon's prints wear a section down to its 1% floor. Only vanilla's own checks can refuse a printed block, since `BlockItem.place` fires no `EntityPlaceEvent`, the same as the Swarm's other building.
- **Decided alone:** 2 cells a use, about 3.3 blocks a second measured and 13 minutes a pylon; a reach of 16; a wrong block in a cell stays until the player clears it. All config but the last.
