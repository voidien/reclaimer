## goggles-box-for-labels: the marks' labels keep off Create's goggles readout (2026-11-28)

The known-issues sweep (the owner, 2026-11-28), L187. The marks' labels kept out of every claimed box (`HudKeepOut`: the top pieces and Jade's box), and nothing claimed Create's goggles readout, so at small GUIs a label pushed under Jade's box, or a mark's label beside the crosshair ("WRECK 97269 b"), could sit on it. `GogglesFit` only shrinks the readout.

- **`client/hud/GogglesClaim`:** while the `create:goggle_info` layer draws (its `RenderGuiLayerEvent.Pre`, last of all, so a layer something hid never counts, to its `Post`), NeoForge's `RenderTooltipEvent.Color` gives the box: Create's drawer (`RemovedGuiUtils.drawHoveringText`, read with javap) fires it once the box is placed, with the text's corner and the lines as drawn, so the claim is the widest line and every line's height with Create's frame round them (`box`, 4 px), a labels-only claim (`HudKeepOut.claimForLabels("goggles", ...)`) in the layer's pose, the one `GogglesFit` scales. A label goes off the readout and its mark stays on its target, as under Jade's box. Every other tooltip is left alone. Nothing of Create's is changed.
- `docs/design/ui.md`, "HUD slots": the readout's claim.
- Known issues: L187 deleted.
- **Tests.** `GogglesClaimTest`: the box round a name and two lines, and the frame alone with no lines; at GUI 320 x 240 a wreck's mark just under and right of the crosshair sends its label onto the readout with nothing claimed, and off it with the readout claimed.

Faults caught: 4 of 4 (`tools/fault.py`, `GogglesClaimTest`): the last line's width taken for the widest (`width = widths[i]`); the last line's height taken for all of them (`height = heights[i]`); no frame (`FRAME = 0`); and no height at all (`y + FRAME` as the bottom: both tests, the label no longer lying on the readout even unclaimed).

Client look: (to come)

### Decisions pending (for the owner)
- None.
