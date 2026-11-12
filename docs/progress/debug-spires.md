## Debug: `debug spires` lists the towers the server sees (2026-11-12)
The owner's yes to idea i166 (`docs/approved-ideas.md`, "Debug tools"); struck there.
- `/void_reclaimer debug spires` (`debug/SpiresReadout`): the assembled Terraforming Spire towers of the level, nearest first, each with its position, sector, whether it is at work, and how far it is. It reads the list the Planetary Grid is drawn from (`SpireList`), so it holds only towers in loaded chunks; it returns the count.
- Listed in `docs/debug-commands.md`.
- Tests: `SpiresReadoutTest` (three unit tests). The readout is a plain function of the list.
- Also struck from `docs/approved-ideas.md`: i127 (a test that every enum is under "Fixed sets"), which was already built as `ExtensionPointsListedTest`.
