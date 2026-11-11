## HUD: Create's goggles readout shrinks on a small screen (2026-11-11)

- The second half of the owner's ask of 2026-11-11. On a GUI under 520 px wide at GUI scale 2 or more, Create's goggles readout is drawn a whole GUI-scale step or two smaller, about the crosshair (`client/hud/GogglesFit`: a scaled pose round the `create:goggle_info` layer between NeoForge's layer events; nothing of Create's is touched). The steps are `OverlayFit`'s, as for Jade's box.
- Seen in the test client on the eight-size sheet, wearing goggles and looking at a Station Anchor: two thirds at 427x240, half at 320x240, sharp, beside the crosshair; full size at 640 wide and up. Half size at 480x270 is by the unit test only: the limit was moved after the sheet so the readout shrinks where Jade's box does.
- `OverlayFitTest.theGogglesReadoutShrinksUnderGui520Wide`; one fault caught (a narrower usual width).

## Known issues

- The readout's real size is not known, so a short readout shrinks on a small GUI as a long one does.
- At GUI scale 1 nothing shrinks: there is no sharp size under it.

## Decisions pending (for the owner)

- The limits for both boxes, taken alone: a box may take half the GUI's width or a third of its height; the goggles readout counts as 260 px wide. Both are constants (`OverlayFit.MAX_WIDTH`, `MAX_HEIGHT`, `GogglesFit.TYPICAL_WIDTH`). Say so if you want them tighter, looser, or in the client config.
