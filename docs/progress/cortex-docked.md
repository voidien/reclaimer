## Modular body PR 3d: the Cortex reads a docked body (2026-11-20)

Build order step 8, the modular body (the Modular Body page, rows `n1119k-body-*`: "Events: `BodyDockEvent` ..., and a Cortex reading"). PR 3's fourth step, server and CC only; the Assembly view's marker at the core mount comes next.

- The Cortex's `getBody()` (`compat/cc/CortexPocketUpgrade`) gains `docked`: the size class of the body docked in it as its core (`"void_reclaimer:drone"`), present only while one is, so `if cortex.getBody().docked then` asks whether the body is docked. The rest of the table is the two's stats, run on the docked core (PR 2a). `CortexReadings.body(stats, docked)`.
- Tests: `CortexReadingsTest.aFrameWithABodyDockedNamesItsSizeAndOneWithoutLeavesItOut`.
- Docs: `docs/CC_PERIPHERALS.md` (`getBody`).
- Seen to fail (`tools/fault.py`): without the `docked` line the test reads null. The two lines in `CortexPocketUpgrade.getBody` that pass the docked body's size class on have no test of their own: no real-computer test docks a body yet.
- Docs: `docs/design/body.md` (the plan: PR 3d built).
