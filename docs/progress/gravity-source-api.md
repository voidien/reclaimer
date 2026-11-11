## Gravity fields: addons can make them (2026-11-10)
The owner's answer on the page "Next Phase Calls 11-10d" (`source-api`: yes, into the public API).

- **`api/gravity/GravitySource`:** an interface on a block entity, with `made()` (a `Made` from the `point`, `plane` or `box` factories, or null for no field), a box's `Sides`, and the static `add`, `remove` and `changed`. It replaces `GravityFields.Source`, `Made` and `Sides`; the Gravity Generator and the Dense Core implement it, and they behave as before.
- **Held to a generator's limits:** `GravityFields.build` holds any source's strength to -1..1 and its radius and box sides to 0..256, and reads no sides for a point field.
- **Tests:** `GravityGameTests.anAddonsSourceMakesAFieldHeldToAGeneratorsLimits` (a test block entity, not placed, added, changed, emptied and removed through the API alone; strength 5 and radius 10,000 come out as 1 and 256). Without the strength clamp it fails.
- **The api jar:** `GravitySource`'s static methods call `space.GravityFields` in their bodies, so it joins the `ApiReachesTest` list (method bodies only; an addon compiles fine).
- **Row** in `docs/design/extension-points.md`.

### Ideas for the owner
- A `GravityFieldEvent` (an addon changes or cancels a field as it is built) was not added: nothing asks for it yet. Say if you want one.
