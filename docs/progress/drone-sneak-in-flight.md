## drone-sneak-in-flight: a flying body takes a Helper Drone back and links its item (2026-11-26)

The owner's answer to `n1126e-sneak-key-in-flight` (briefing of the 16:03 stretch): fix the Helper Drone's two uses.

- **A click on a drone is the hand's.** `HelperDrone` is `HandUsable`, so an empty-hand click on it no longer goes to the body's active tool (`ClientNaniteController.onUseKey`): a plain click reads its status line, which no body with a tool chosen could reach, and a sneaking one takes it back.
- **Thrust down stands for the sneak.** `FlightSneakUse.sneaking(player)` is the game's sneak or a flying body's thrust-down key. `HelperDrone.interact` and the four sneak checks of `HelperDroneItem` ask it: the watch and repair links at a Charging Pad, the source, destination and mine links, the collect point in the air.
- **The clicked block is skipped.** A new item tag `#void_reclaimer:sneak_use` (`ModTags.SNEAK_USE_ITEMS`, the Helper Drone) makes `FlightSneakUse.setsABlock` true for the drone's item as for a block in hand, so a flying Shift-click with it on a chest links the chest and does not open it.
- Test: `HelperDroneGameTests.aFlyingBodyHoldingThrustDownGivesTheDronesSneakingUses` (the chest opens with no key and stays shut with thrust down; the source and collect links; no drone released; the drone read with no key, taken back with thrust down; the tag and `HandUsable`).

Known issues:
- A shell scrapped and a Body Blueprint saved over by a sneaking use still cannot be given in flight (the line in `docs/known-issues.md` now names only these two).

## Ideas for the owner
- (n1126f-sneak-helper-for-shell-and-blueprint) **The shell and the Body Blueprint could ask the same helper.** One helper now answers "is this use a sneaking one" for a flying body (`FlightSneakUse.sneaking`). The shell's scrap and the Body Blueprint's save-over could ask it too, two lines each; they wait on your yes because scrapping a shell while sinking past it with Shift held is a use you may not want.
