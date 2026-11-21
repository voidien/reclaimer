## mine-plurals: one stack, one section, one kind of dust (2026-11-21)
The plurals in my areas that the T14's plural pass left to me, and one found in the survival run's client pass:
- **The first objective** a new player sees, First Dust, read "0 of 1 kinds of dust": a count of one reads "0 of 1 kind of dust" (`objective.void_reclaimer.dust_kinds_one`, `MilestoneProgress`). Test: `ObjectivesTest.oneKindOfDustReadsInTheSingular`.
- **Salvaging a wreck** said "Salvaged 1 stacks": the count is its own line, "1 stack" or "3 stacks" (`message.void_reclaimer.wreck.stacks`, `_one`; `Wrecks.stacks`).
- **A Body Blueprint's tooltip** said "1 sections · 1 modules": each count is its own line (`item.void_reclaimer.body_blueprint.sections`, `.modules`, each with `_one`).
- **The config comment** of `blockWear.crashStageStep` said "a block that wears wears it a stage": now "a block that can wear wears it by one stage".

## Decisions pending

## Ideas for the owner
