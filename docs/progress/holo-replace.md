## Holo displays: an addon may replace a built-in picture (2026-11-11)
The owner's answer on the running decisions page (`v-holo-api`): "Let an addon replace a built-in picture (last one wins, with a log line)".

- `HoloRenderers.register`: a second renderer for a mode id replaces the one before it instead of failing the load, and logs which class replaced which. It holds for an addon's own modes too.
- Unit test `aSecondRendererForAModeReplacesTheFirst`; fault-checked. `docs/design/extension-points.md` and the event's Javadoc say so.
- The client-only API types stay in `com.voidreclaimer.api` (that box was not ticked).
