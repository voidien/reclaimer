## The pad is the way into the Launch Controller, for hands and belts (2026-11-23, pad-click-loads)

The owner's answers on the Running page: row `n1123c-pad-click-loads` ("Build it") and row `n1123d-controller-belt-input` ("Any block of the pad's edge passes payloads to the controller"). In the playtest the assembled controller was hard to find (one block of 225, inside the drawn pad) and no belt could reach it: its four sides are two ring blocks, the pad and its shaft. Both rows are one rule in `launch/` and share one lookup, so they are one PR.

**Built:**
- A payload clicked on any Launch Pad block loads the controller, as a click on the controller does (`LaunchPadBlock.useItemOn`, `LaunchControllerBlock.load`). A sneaking click and any other item are left alone.
- A Launch Pad block, and a ring block while a complex is assembled round it, give the controller's own insert-only item handler (`LaunchComplex.intake`), so a funnel at a belt's end against the ring, a hopper or a chute puts payloads into the controller from anywhere on the pad. Nothing but a payload goes in and nothing comes out, as at the controller.
- `LaunchComplex.controllerOf(level, cell)` finds the assembled controller whose pad holds a cell, from the loaded chunks round it; `LaunchPad.onPad` is the geometry, pure.
- Assembling, setting down and a controller's first tick after it loads tell the ring's handlers to be asked again.
- `docs/design/plans.md`, "Launch complex".

**Tests:** `LaunchPadTest.onPadIsTheRingAndTheInteriorAndNothingElseWhicheverWayTheControllerFaces`; GameTests `LaunchComplexGameTests.aPayloadClickedOnThePadLoadsTheController` and `theRingPassesPayloadsToTheController` (the handler of a ring block and of a pad block, a stick refused, nothing given back, a pack's frame block, a real Hopper on a ring block, and no handler once set down or for a Scaffold block on no pad).

CHECKS

CLIENTLOOK

**Defaults taken alone:** the whole ring and every pad block pass payloads, not only the outer row; a click loads only on the Launch Pad blocks, not on the ring's blocks (they are the player's own blocks, with their own clicks); a ring block that has an item handler of its own (a pack that tags a chest as a frame) may keep its own.

**How the ring gets a handler:** tags are not loaded when capabilities are registered, so the handler is registered for every block and `LaunchComplex.intake` reads `#void_reclaimer:launch_frame` first; a block a pack adds to the tag passes payloads like ours (`docs/design/extension-points.md`; the test pack adds Chiseled Tuff).

The known-issues lines "An assembled Launch Controller is hard to find" (playtest-dyson-tier1) and "A belt cannot reach the Launch Controller" (playtest-belt-line) are deleted.

- Closes: n1123c-pad-click-loads, n1123d-controller-belt-input
