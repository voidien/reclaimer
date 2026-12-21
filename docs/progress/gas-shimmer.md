## 2026-12-21: Poured gases are faint and shimmer (`gas-shimmer`)

- The owner's answer of 2026-12-21 (n1221h-fluid-look): the gases see-through and shimmering. A block of a fluid lighter than air (`FluidType.isLighterThanAir`: Oxygen Gas, Hydrogen Gas; any addon gas of ours too) poured into the world is now drawn at alpha 0x60 (about three-eighths), and each block is lightened toward white by its own share, 0 to 35%, taken from its position, so a cloud of gas blocks is speckled over water's moving still texture rather than one flat colour (`machine/FluidLook.worldTint`, through the client fluid extension's per-block `getTintColor`). The liquids keep their plain tint.
- **Glints:** near the player a gas block gives off faint motes of its colour lightened (a redstone-dust particle at half size, `PouredFluid.glint`, from the fluid's display tick, which the client calls for blocks near the player as it does water's). Only gases; never in a tank.
- Tanks, pipes and basins still draw every fluid in its plain tint (Create calls the stack's tint, not the block's).
- No CC peripheral (no block, item or state added). No new enum, registry or extension point.
- Docs: `docs/design/machines-and-materials.md` (the Fluids paragraph), the `PouredFluid` and `VoidReclaimerClient` javadocs.
- Tests: unit `FluidLookTest` (5): a liquid keeps its tint, a gas is drawn at `GAS_ALPHA` (under half), 16 gas blocks in a square get at least 8 tints and each the same at every ask, a gas is only lightened (never past 35%, never recoloured), a glint is the gas colour at its lightest. No GameTest: the tint and the glints are client-side only (the display tick runs on the client); the client look checks them.
- Faults (`tools/fault.py --file`, the list in `~/Projects/reclaimer-audit/playthrough-1220/faults/gas-shimmer.txt`): 4 of 4 caught: a gas at its tint's own alpha (the faint test failed), every gas block lightened alike (the speckle test), the gas check turned round (3 tests), a glint in the plain colour (the glint test).
- Client look: Coolant, Oxygen and Hydrogen poured in deep space before a stone wall (`build/client-shots/gas-shimmer-pour.png`, Sodium on): the Coolant is tinted water as before; the two gases are faint, the stone wall plain through them, with small glints of their colour in them; block to block the speckle is slight at this alpha.

## Decisions pending (for the owner)
- (n1221i-gas-shimmer-alpha) A poured gas is drawn at alpha 0x60 of 255 (about 38%), each block lightened toward white by 0 to 35% by its position; liquids unchanged.
- (n1221i-gas-shimmer-glints) The shimmer's movement is water's own moving texture under the tint plus faint glints (half-size dust motes of the gas's colour) near the player; a tint that changed with time would need every chunk with gas in it redrawn each few ticks, so it is not done.
- (n1221i-gas-shimmer-tanks) Tanks, pipes and basins draw the gases as before, in their plain tint: only the world block is see-through.
