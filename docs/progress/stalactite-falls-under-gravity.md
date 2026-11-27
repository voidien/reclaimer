## stalactite-falls-under-gravity: a held stalactite falls when a Gravity Generator lights under it (2026-11-27)

From the known-issues sweep of 2026-11-27. A stalactite whose roof went in zero gravity stayed hanging (`PointedDripstoneMixin`, 2026-11-19), and stayed even once a Gravity Generator lit under it: `HeldFalling` kept only falling blocks. Now the mixin notes the stalactite it holds, and the sweep after a generator changes gives a roofless stalactite its tick back where the spot is no longer zero-G, as it does sand. One that hangs from something again is forgotten, not ticked (its tick would drop it whatever holds it). In memory only, as before; nothing saved or sent.

- `mixin/PointedDripstoneMixin`: `HeldFalling.hold`. `space/HeldFalling.sweep`: `falls` (a `FallingBlock`, or a tip-down pointed dripstone that cannot survive).
- Test: `GravityGameTests.aHeldStalactiteFallsWhenAGeneratorLightsUnderIt` (spot 293_800, batch `gravity_holding_off`): three stalactites; the roofless one is held and noted, and falls once the field lights; one hanging from its roof stays; a held one whose roof was put back stays.
- Docs: `docs/design/world-and-dust.md`; the known-issues line is deleted (fixed).

Faults caught: 3 of 3 (the mixin does not note it: "the held stalactite was not noted"; the sweep takes only supported ones: "did not fall once the field lit"; the sweep ticks any tip-down one: "the held stalactite whose roof was put back fell"; the last was missed by the test's first version, which had no put-back case).

Not seen in a client: a server rule on blocks; the GameTest uses real blocks and a real generator.

Known issues: none.
