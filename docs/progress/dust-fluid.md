## 2026-12-21: Dust as a Create fluid (`dust-fluid`)

The owner's answers of 2026-12-21 (rows `n1221c-*`, "Dust as a Create fluid"): dust moves between stations by Create's pipes.

- `dust/DustFluid`: one fluid, `void_reclaimer:dust`, no block and no bucket, and a plain `Fluid`, not a flowing one: Create 6.0.10's open pipe end takes a flowing fluid with no block and pours it into nothing (`OpenEndedPipe.provideFluidToSpace` returns true for it), which the GameTest caught (1.44 dust gone), and refuses a fluid that does not flow; the kind rides in the new data component `void_reclaimer:dust_kind` (an id), so a pack's own dust kind flows with no new fluid. Its name reads "Metallic Dust" and the like, and the client tints it in the kind's colour.
- `dust/DustMeasure`: 100 mB is one dust (pure, `DustMeasureTest`).
- `dust/DustFluidHandler`: a fluid handler over any `DustSource`: one tank per kind held plus one empty, its room the store's. A fill gives dust, a drain takes it; a drain by amount takes the kind held most. Water, or dust with no kind, is refused.
- `machine/MachineSetup`: the Dust Tank offers it both ways; the Matter Extractor only gives (its fill is refused).
- No new block or item, so no new CC peripheral: the Dust Tank's and the Matter Extractor's peripherals already read the dust they hold, which is what moves.
- Docs: `docs/design/world-and-dust.md` ("Dust as a fluid"), `docs/design/extension-points.md` (the component).
- Tests: unit `DustMeasureTest`; GameTests `DustFluidGameTests.aDustTankTakesAndGivesDustAsFluidAndAMatterExtractorOnlyGives` and `aCreatePumpMovesDustWithItsKindAndAnOpenPipeEndLetsNoneOut` (a real pump, pipe and Create Fluid Tank). And `aCreateTankKeepsItsDustAndKindThroughASaveAndLoad`: a Create Fluid Tank filled with 8 ice dust, saved and loaded as a chunk's save does it, still holds 800 mB of ice (its fault, the `dust_kind` component with no saved codec, loaded 800 mB of no kind).
- Found on the way: any of our fluids that flows and has no block is poured away by an open Create pipe end the same way (an idea on the page, `n1221g-idea-open-pipe-fluids`).

Not seen in a client: the fluid shows only inside Create's tanks and pipes and in JEI, and the tint was not looked at.

## Decisions pending (for the owner)
- `n1221f-dust-fluid-names` (decided alone, new names): the fluid `void_reclaimer:dust` and the component `void_reclaimer:dust_kind` (the same id as the dust kind registry, a different registry).
- `n1221f-dust-fluid-drain-most` (decided alone, an implementation detail a pipe shows): a pump that asks for any fluid gets the kind the tank holds most, so a mixed tank empties its biggest kind first.
