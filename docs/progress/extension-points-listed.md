## Tooling: ExtensionPointsListedTest
- The full mod review (2026-11-06) found a registry, eight data components and twelve enums missing from `docs/design/extension-points.md`; `docs-sync-infra` listed them. This unit test keeps it so, reading the source as `DebugCommandsListedTest` does:
  - every registry key in `api/VoidReclaimerRegistries` (21), every data component in `registry/ModDataComponents` (14) and every event in `api/event` (38) appears in the doc as a whole word;
  - every `enum` in `src/main/java` (51) is under "Fixed sets", by its name, its file's class (`Archives.State`) or as `.Action` after a sibling from the same file. A new one must become a registry or be listed with why it is fixed (rule 2).
- `build.gradle` declares `docs/design/extension-points.md` a test input, so a change to it alone runs the test again.
- Fault checks (`tools/fault.py`, unit): an enum, a registry, a data component and an event each renamed in the doc: all 4 caught, each naming the missing one.
