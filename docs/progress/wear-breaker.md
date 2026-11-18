## 2026-11-17: block wear: a body's crash breaks a worn-out block as the body
A follow-up to block wear PR 2 (`wear-crash`), from its review: a body's crash that wore a block past failing broke it with no breaker named, where before block wear the body broke it (`destroyBlock(pos, true, player)`), so the drop's loot context and the block-destroy game event lost the entity.
- `blockwear/BlockWear`: `wear(level, pos, stages, cause, by)` and `crash(level, pos, hardest, by)`, the old calls passing none; `body/BodyCrash.hitBlock` passes the body. The api call `BlockWearStage.wear` is unchanged (no breaker).
- Tests: `BlockWearGameTests.aCrashWearsABlockItWouldBreak` gained a body's hit past failing, which breaks the hull as the body (a pig stands in, never added), read from the block-destroy game event through a test listener (`TestEventListeners.BROKEN_BY`, `VanillaGameEvent`).
- Checks: GameTests `BlockWear` 6/6; the fault (no breaker passed) caught as "broken by none"; fastTest passed.
- Not seen in a client: nothing to see.
