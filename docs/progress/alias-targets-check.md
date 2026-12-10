## Tests: every registry alias points at a registered id (2026-12-10, `alias-targets-check`)
- `registry/AliasTargetsTest` reads every `.addAlias(old, new)` in our sources and fails when the target is not a registered id of that register, or the old id is still registered (the alias then never applies). An alias to a renamed or removed item used to fail quietly: old worlds' items read as air. A source check; it needs no game.
- A target is a holder's `X.getId()` (resolved through `X`'s declaration: its first string literal, or the `ModBlocks` holder a block item wraps) or a written `VoidReclaimer.id("...")`. Registered ids come from the generated lang names (`item.`/`block.void_reclaimer.*`) and, for items, the generated item models. An alias in a register other than `ITEMS`/`BLOCKS`, or a target in another form, fails until the test learns it. Today: the three frame aliases in `ModItems` pass.
- Fault check (`tools/fault.py "unit *AliasTargetsTest"`), 3 of 3 caught: a target written as a missing id, an item alias to a block with no item (`ModBlocks.HELM_TOP`), and an old id that is still registered (`drone_hull`).
- Closes: n1201d-alias-targets-check
- Not seen in a client: a unit test only.

## Decisions pending (for the owner)
- (Decided alone: tests.) The registered ids are read from the generated lang file and item models rather than a booted registry, so the check stays in `fastTest`; an item with neither a name nor an item model would be missed, which other tests already catch.
- (Decided alone: tests.) The test also fails on an alias whose old id is still registered, which the idea did not ask for: such an alias never applies.
