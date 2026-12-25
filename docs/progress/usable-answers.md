## 2026-12-25: today's answers on the usable pieces (`usable-answers`)
The owner's answers of the afternoon of 2026-12-25 on `usable-storage`, `suit-rack`, `intake-dust`, `show-shelves` and `signal-link`. Where those notes say otherwise, this one holds.
- **Cargo Crate:** 27 stacks, as a chest (9 before). What a crate of the smaller size held stays in its first row.
- **The Lifter** carries a Crew Locker and a Cargo Crate with what they hold (`#void_reclaimer:lifter_can_carry`).
- **On a Create contraption** a locker, a cabinet and a crate are storage on the way, as a barrel is: its drills, harvesters and deployers fill them and take from them (`#create:simple_mounted_storage`).
- **Wall Shelf and Tool Hooks:** a whole stack on each place. One thing shows as one, more than one as two; goggles and a computer give the number.
- **Hull Redstone Link:** sneaking with an empty hand keeps it to its own vessel, where it hears only links there that are kept so too. Peripheral: `isOwnVessel`, `setOwnVessel`.
- **Intake:** 0.2 dust a block (0.02 before), twice a body's, and Comet Dust in a comet's tail. A server whose config file already has `intakeScoop` keeps its old number, and says so as it loads (`ConfigStale`).
- **Suit Rack:** it shows its suit only while a set hangs there; the icon keeps it. A turtle changes the set for the player who placed it, standing still before the rack: `suit.swap()`, `suit.swapUp()`, `suit.swapDown()` (`docs/CC_PERIPHERALS.md`, "The suit API").
- Tests: `StowageGameTests`, `LifterGameTests`, `ShelfGameTests`, `HullLinkGameTests`, `CometTailGameTests.anIntakeScoopsCometDustInTheTail`, `CCRealTurtleGameTests.aTurtleChangesTheSetOfAPlayerStillBeforeTheRack`, `CCPeripheralGameTests.theHullLinkIsAPeripheral` and `theShelfIsAPeripheral`.
- Seen to fail: 12 of 12 faults caught (`tools/fault.py`), one of them only after its line named the right test: links kept to two different vessels are told apart by `aLinkAboardTalksToOneOffTheVessel`.
- Client look: 2026-12-25, a shelf and hooks with single things and stacks (one shown as one, a stack as two); a Suit Rack bare, with its suit as a click hung four modules there, and bare again as the next put them back on; a link's "Shares only with this vessel's Hull Redstone Links that are set so too", with Jade's line for it.
- Left: a stack of a mod that is gone, in a locker that rides a contraption, is lost if the mod comes back while it still rides: Create writes its own copy of the slots back when it stops.

## Decisions pending (for the owner)
- (n1225w-rack-anyone) **Whose set may a turtle change?** Only that of the player who placed it (taken since `usable-review-fixes`: else a turtle and a bare rack could take every module off a player who is away from the keys) / any player who stands still at the rack / any player who gives a sign there, such as looking at the rack.
- (n1225w-intake-twice) **Is twice as much as a body right for the Intake?** Twice, 0.2 dust a block (taken) / four times / one and a half times.
- (n1225w-link-sneak) **Is sneaking with an empty hand right for keeping a link to its own vessel?** Yes (taken) / undo it.
- (n1225w-shelf-two) **Is two of a thing enough to show a stack on a shelf?** Yes (taken) / undo it.
- (n1225w-rack-icon) **May the Suit Rack's icon keep its suit?** Yes (taken) / undo it.
