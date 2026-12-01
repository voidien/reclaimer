## Docs: the Sable rule is written down as the code follows it (2026-12-01)
Answers n1201a-r-sable-boundary ("Reword the notes: Sable's internal classes and hooks are fine, pinned to 2.0.x").
- **Why:** `ships-and-stations.md` and `ship/motion/CLAUDE.md` said "Sable's public API only", and the second still said never to read Sable's code. But 175 of our files use Sable classes outside its API (mostly `ServerSubLevel`), `LevelPlotMixin` hooks an internal class, and since the owner's answer of 2026-11-28 reading other mods' code for interop is fine.
- **What changed:**
  - `ship/motion/CLAUDE.md`: the rule now says our code may use and hook Sable's internal classes, tied to the pinned 2.0.x range; reading for interop is fine (names, `javap`, a published sources jar); never copy it, never write, build or debug Sable's own code or its forks, and report nothing to Sable.
  - `ships-and-stations.md`: the "Our own code on top of Sable" line says the same, naming the range `[2.0.6,2.1)` from `gradle.properties`.
- **Left as they are:** three code comments still say "public API only": the ships config section's comment (`Config.java`; changing it means a `runData` for the generated config), and the javadocs of `ShipLayer` and `ShipSweeper`. They are corrected the next time each file is changed, so this docs PR does not run the whole GameTest set.
- **Tests:** `fastTest` (`ship/motion/CLAUDE.md` is a rule file).

## Decisions pending (for the owner)
- None.
