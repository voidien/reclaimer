## horse-landing-cover: a horse's, llama's or camel's landing is left to its fall, as any mob's (2026-11-27)

From the known-issues sweep of 2026-11-27. A mob that lands is charged by vanilla for the fall, so the G-force of the stop is not charged on top: `GForceEntityHarm` hears `LivingFallEvent` and skips the instant harm for that tick and the next. Horses, donkeys, mules and camels (`AbstractHorse.causeFallDamage`) and llamas (their own) never reach the method that fires the event, so they paid twice. `mixin/HorseFallMixin` now calls the same cover at the head of both (checked against the 1.21.1 jar with `javap`: both are `causeFallDamage(float, float, DamageSource)`, and `Camel` has none of its own).

- `flight/GForceEntityHarm.landed` (the event's body, shared); `mixin/HorseFallMixin`.
- Test: `GForceGameTests.aHorsesLandingIsLeftToItsFallToo` (spot 499_600): a real horse, llama and camel, each landed through its own `causeFallDamage`.
- Docs: `docs/design/plans.md`; the known-issues line keeps the two parts left (a steered mount, a mob landing on a Sable deck).

Faults caught: 2 of 2 (the mixin off the list: "the tick a horse landed in hurt it by 13.25", the llama and the camel too; the mixin on `AbstractHorse` alone: "the tick a llama landed in hurt it by 13.25", so the llama's own target is needed).

Not seen in a client: a server rule on mobs; the GameTest uses the real mobs and their real fall.

Known issues: none new.
