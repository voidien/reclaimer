## Tools: a light job waits for a heavy one in its own checkout (2026-12-06, light-lane-same-checkout)
- The owner's Build-it `n1205f-idea-light-lane-same-checkout`: `tools/light.sh` now waits, before it takes the light lock, while the heavy lock's holder runs in the same checkout (its folder is the checkout's top or under it), and says so once; the two share the build directory and once broke each other's compile. A light job in another worktree still runs beside a heavy one at once. A light job run from inside a heavy one (`VR_HEAVY_HELD=1`: a verify's tool tests, ship.sh's spots-first) never waits, as it would wait on itself.
- The holder is read from the kernel's table of locks as `tools/heavy.sh --queue` reads it, never taken.
- `tools/test_light.sh`: a heavy holder in another folder, one in this checkout (the light job starts after it ends and says why), and one with `VR_HEAVY_HELD=1`; the test now reads a heavy lock of its own. Faults: 2 of 2 caught (the folder check, the `VR_HEAVY_HELD` skip).
- Docs: `docs/machine.md`, `docs/debug-commands.md` (light.sh's row).
- Decisions pending: None.
