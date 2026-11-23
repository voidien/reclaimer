## The pad is the way into the Launch Controller, for hands and belts (2026-11-23, pad-click-loads)

The owner's answers on the Running page: row `n1123c-pad-click-loads` ("Build it") and row `n1123d-controller-belt-input` ("Any block of the pad's edge passes payloads to the controller"). In the playtest the assembled controller was hard to find (one block of 225, inside the drawn pad) and no belt could reach it: its four sides are two ring blocks, the pad and its shaft. Both rows are one rule in `launch/` and share one lookup, so they are one PR.

**Built:**
- A payload clicked on any Launch Pad block loads the controller, as a click on the controller does (`LaunchPadBlock.useItemOn`, `LaunchControllerBlock.load`). A sneaking click and any other item are left alone.
- A Launch Pad block, and a ring block while a complex is assembled round it, give the controller's own insert-only item handler (`LaunchComplex.intake`), so a funnel at a belt's end against the ring, a hopper or a chute puts payloads into the controller from anywhere on the pad. Nothing but a payload goes in and nothing comes out, as at the controller.
- `LaunchComplex.controllerOf(level, cell)` finds the assembled controller whose pad holds a cell, from the loaded chunks round it; `LaunchPad.onPad` is the geometry, pure.
- Assembling, setting down and a controller's first tick after it loads tell the ring's handlers to be asked again.
- `docs/design/plans.md`, "Launch complex".

**Tests:** `LaunchPadTest.onPadIsTheRingAndTheInteriorAndNothingElseWhicheverWayTheControllerFaces`; GameTests `LaunchComplexGameTests.aPayloadClickedOnThePadLoadsTheController` and `theRingPassesPayloadsToTheController` (the handler of a ring block and of a pad block, a stick refused, nothing given back, a pack's frame block, a real Hopper on a ring block, and no handler once set down or for a Scaffold block on no pad).

Faults caught, three of three after a green baseline: the pad's far edge moved one cell out (`LaunchPadTest`: "past the far edge ==> expected: <false> but was: <true>"), the ring's blocks left out of `intake` ("a ring block gives null and a pad block ...Handler"), and the pad's click without its load ("a payload clicked on the pad at ...: the hand holds 3 ... (want 3 payloads in the controller)"). A fourth showed dead code and it went: the pad block also refused a sneaking click itself, and with that taken out the sneaking click still loaded nothing, because the game does not ask a block about a click made sneaking with an item in the hand; the test still checks that such a click loads nothing.

Client look: in `scene launch` (16 payloads loaded, one launched while looking) a use of a Launch Pad block four cells in with 5 payloads in a survival hand emptied the hand; a real right-click straight down on another pad block from a creative hand loaded 4 more and the hand kept its stack, as on the controller; a Hopper set on a ring block with 2 payloads was empty three seconds later, and one with 2 sticks kept them. The controller then held 26 (16 + 5 + 4 + 2 less the one launched). Jade on a Launch Pad block now lists the controller's payloads ("26x Dyson Swarm Satellite Payload"), since the pad gives the controller's handler.

**Defaults taken alone:** the whole ring and every pad block pass payloads, not only the outer row; a click loads only on the Launch Pad blocks, not on the ring's blocks (they are the player's own blocks, with their own clicks); a ring block that has an item handler of its own (a pack that tags a chest as a frame) may keep its own.

**How the ring gets a handler:** tags are not loaded when capabilities are registered, so the handler is registered for every block and `LaunchComplex.intake` reads `#void_reclaimer:launch_frame` first; a block a pack adds to the tag passes payloads like ours (`docs/design/extension-points.md`; the test pack adds Chiseled Tuff).

The known-issues lines "An assembled Launch Controller is hard to find" (playtest-dyson-tier1) and "A belt cannot reach the Launch Controller" (playtest-belt-line) are deleted.

- Closes: n1123c-pad-click-loads, n1123d-controller-belt-input
