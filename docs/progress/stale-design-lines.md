## Docs: design-doc lines that called built work unbuilt are corrected (2026-12-01)
Answers n1201a-d-stale-design ("Fix them all in one docs PR next") and the HomeBody part of n1201a-d-area-caps.
- **plans.md:**
  - Build-order step 8 no longer says "Open now ... each waiting on its page before code": its four pages were answered on 11-19 and all four are built.
  - The CC: Tweaked track no longer ends "Docs only so far": it names what `compat/cc/` holds and points at `docs/CC_PERIPHERALS.md` and `docs/approved-ideas.md`.
  - The black-hole section's heading no longer says "planned, nothing built": it is built through Phase 6 (the Matter Extractor).
  - The 10-29 phase order's "Space Thruster" says it was built as the Chemical, Ion and RCS thrusters.
- **ships-and-stations.md:**
  - The Sable line no longer says our code doesn't compile against Sable (it does, `compileOnly`, and 197 files import it) or to add it as `implementation`.
  - The two early "Space Thruster" lines say it was built as the three thrusters.
  - "planned" leaves the ship-and-station blocks heading and the jump drive heading (built 2026-11-20).
- **progression.md:** the tug's no-mining-while-towed and clamp anchoring are built; the Create item count reads 438, as `docs/reachability.md` does; build-order step 5 (the Fabricator as storage) is built.
- **CLAUDE.md:** the size-class list in Core design 5 names the Colossus.
- **debug-commands.md:** the second, shorter `debug true|false` row is gone; the longer one stays.
- **link/CLAUDE.md:** "`HomeBody` keeps the raw tag" names the real holder, `LinkState.Link.home`; no `HomeBody` type ever existed.
- **Not in this PR:** the `build.gradle:277` comment that says the same stale thing about Sable is a comment in a build file, so it rides with the next PR that changes `build.gradle` (the build-stamp PR), rather than making this docs PR run the whole GameTest set.
- **Tests:** `fastTest` (CLAUDE.md, link/CLAUDE.md and debug-commands.md are rule files).

## Decisions pending (for the owner)
- None.
