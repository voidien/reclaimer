## 2026-12-22: Displays, `display.mirror` forgets a layer its own display let go (`mirror-forgets-gone-layer`)
- `display.mirror` copies a layer from the global's record of what the program made. A display can let a layer go by itself: the world and the HUD when the Mk II leaves the core or the player leaves, a projector or a screen when it comes off the computer's side. The record kept it, so a mirror showed a layer its own display no longer had, and a layer once made `public = true`, then lost and made again without it, still passed onto a public display.
- Every call on a layer now first asks its display whether it still has it. One that is gone leaves the record with its options, its mirrors end, and `mirror` answers `false, "no_such_layer"`.
- A mirror that its display let go is shown whole again by the next `mirror`. Before, that call left it as it was, with nothing there. A `setLayer` no longer makes an empty layer in its place: the mirror ends, with the error that names the display.
- The question is `marks/display/LayerHolder`, which the four built-in displays answer. It is not in the API: an addon's display is taken to keep every layer it took, as before.
- Tests: four in `DisplayMirrorsTest`; `CCDisplayGameTests.aLayerItsDisplayLetGoIsNoLayerToMirror` runs a real computer with all four displays. Seen to fail: 7 of 7 unit faults, and in the game all four displays saying they still hold every layer.
- Not seen in a client: nothing is drawn differently, only which layers a program is told are there.
- Known issues: `display-mirror-kept-copy` is fixed and its file removed.

## Decisions pending (for the owner)
- (n1222z-da-layer-holder) The built-in displays answer a question inside the mod instead of a new method on `DisplayTarget`. Decided alone: no player sees it, no save keeps it and the API does not show it. An addon's display could answer it too if it went into the API; that is the owner's to say.
