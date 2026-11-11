## Artificial Mass costs two Dense Cores (2026-11-11)

The owner's answer on the "Stretch Calls 11-11" page: the Artificial Mass block's Replicator recipe takes two Dense Cores, not one.
Its dust (120 / 40 / 20 / 40), time and milestone are unchanged. The Replicator's description says "two Dense Cores".

- `ModRecipeProvider` (`replicator/artificial_mass`), the generated recipe and `docs/recipes.md`.
- `ArtificialMassRecipeTest` reads the generated recipe; fault-checked by putting the count back to 1 in the generated JSON.
- `docs/design/world-and-dust.md` states the price.
