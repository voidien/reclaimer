## Flight: a flying body scraps its shell and saves over a Blueprint with thrust down (2026-12-17)

Known issue L22, the first of the "can strand a player or lose items" group, taken up in the 12-17 stretch on the owner's "strand/loss bugs first" (the row `n1126f-sneak-helper-for-shell-and-blueprint` had said Later).

- `link/BodyHost`: a click on a shell counts as sneaking when the thrust-down key is held (`FlightSneakUse.sneaking`), so a flying body scraps its own shell as a sneaking player does; in flight the client clears the sneak, so it never could.
- `body/part/BlueprintItem`: a use with thrust down held saves the body over the Blueprint's design, as a sneaking use does.
- GameTest `aFlyingBodyHoldingThrustDownScrapsAShellAndSavesOverABlueprint` (`RemoteShellGameTests`), both halves faulted and caught.
- Docs: `docs/design/ui.md` (the flight sneak paragraph); `docs/known-issues/L22.md` deleted.

Not seen in a client: no player text changed.

## Decisions pending
- None.
