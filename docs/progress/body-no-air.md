## 2026-11-18: a body under water keeps its air
A known issue from i028 (2026-11-12, `docs/known-issues.md`): a body takes no harm from drowning, yet under water its air bar still counted down and bubbles burst at the end, for damage that can't happen.

- `body/BodyHarm.onBreathe` (new, on NeoForge's `LivingBreatheEvent`, both sides so the client's bubbles never count down between syncs): a player keeps its air while `drown` is in `#void_reclaimer:harmless_to_bodies`, so the air bar fills back up under water. A pack that takes drowning out of the tag gets the air bar back with the damage.
- GameTest `BodyHarmGameTests.aBodyUnderWaterKeepsItsAir`: a survival body with its eyes under water and 100 air has more after a second. Seen to fail with the handler emptied (`tools/fault.py`: "100 to 80"); all 10 `BodyHarm` tests pass.
- `docs/design/plans.md` (shells, i028) and `docs/design/extension-points.md` (the tag's row) say so; the known-issues line is gone.

Not seen in a client: vanilla's bubbles show only while air is under full, so a body under water now shows none.
