## Tests: LinkState.Place can be loaded first (2026-12-11, linkstate-init-cycle)

- From the debug-tools backlog (n1129c-linkstate-init-cycle, the owner's Later of 2026-12-01), a root-cause fix: `LinkState.Place`'s codec read `LinkState`'s own dimension codec, so a test that touched `Place` before `LinkState` started `LinkState`'s statics while `Place.CODEC` was still null (`Link.CODEC` is built from it) and got an `ExceptionInInitializerError`. `Place.CODEC` now uses `Level.RESOURCE_KEY_CODEC`, the same codec, so nothing saved changes; the private `DIMENSION` is gone.
- Tests: `LinkStateInitTest` (new) loads `Place` first in a class loader of its own, so no other test has loaded `LinkState` before it.
- Seen to fail: the new test, run before the fix, failed with the `ExceptionInInitializerError` (a `NullPointerException` on `LinkState$Place.CODEC` from `Link.CODEC`'s build).
- Not seen in a client: no player text; the saved form is unchanged.
- Known issues: none.
- Ref: `linkstate-init-cycle`.

## Decisions pending (for the owner)
- None.
