area: Tests and tools (GameTest harness, CI, scripts)
status: open
checked: 2026-12-14

Reclaimer's Handbook (`tools/mod_wiki.py`, the preview page only; nothing is shared yet) still shows late-game names: the relic entries (with "Found in wrecks."), the late milestones' names and hints in the Progression section (Earthfall and the rest), and the Ashen Slag and Spire Column entries ("Found beyond the Atmospheric Portal.", "Appears when a late-game structure assembles"). The owner's rule for the wiki is no story. `mod-wiki-spoilers` (PR 4 of `docs/wiki/README.md`) fills `docs/wiki/hidden.txt` and adds the leak check, which deletes this file.
