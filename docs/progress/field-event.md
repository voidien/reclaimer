## `GravityFieldEvent`: an addon can change or cancel a gravity field (2026-11-11)

The owner's yes on the "Stretch Calls 11-11" page: an event fired as a gravity field is built.

- `api.event.GravityFieldEvent` (cancellable): level, source block entity, ship id or null, and the field as `GravitySource.Made`, which `setMade` replaces. Posted from `GravityFields.build` for every source that makes a field, after the checks that its ship is there; the result is held to a generator's limits as before.
- A handler that throws is logged once per place thrown and the source keeps its own field.
- `GravityGameTests.aListenerChangesOrCancelsAFieldAsItIsMade` with a listener in `TestEventListeners` (it answers only for the source at `FIELD_AT`).
- `docs/design/extension-points.md` has the row.

## Decisions pending (for the owner)

- **The event fires every tick for every source, on both sides, and nothing is remembered between ticks.** Fields are already built anew each tick, so this was the smallest change, and with no listener it costs one empty post a source. If addons turn out to do slow work in it, the answer could be asked once a second and kept, as `ShipSpeedLimitEvent` is. Natural asteroid gravity fires no event; say if it should.
