## CC: help lines fit the screen (2026-12-15, assist-help-width)
The batch client look of 2026-12-15 found three things in the ROM's text that a computer drew badly. All three are fixed here, in one look-fixes PR.
- `assist help`'s model line was 52 characters, one past an advanced computer's 51, so "sonnet" wrapped onto a line of its own. It now reads `assist model    show or set it: haiku, sonnet`. `ShippedProgramsTest.assistsUsageLinesFitAComputersScreen` holds every `assist` usage line to 51 (a pocket computer's 26 wrap anyway).
- `vr help`'s `status` and `here` lines wrapped. They now read "the Cortex's body readings" and "where this computer stands". `ShippedProgramsTest.vrsListFitsAComputersScreen` holds each "what it does" to 32 columns, so a line is at most 51. `LuaProgramsTest`'s `VR_LIST` follows.
- A heading with `code` in it drew the code twice in CC's help ("The `hud` APIhud API"). `tools/cc_wiki.py --rom` now writes headings without backticks, for the page title, the index's section lines and the sections' own headings. `test_cc_wiki.test_no_heading_in_the_rom_has_code` checks this. `hud-api.md`, `helm.md` and `index.md` are regenerated.
- 3 faults, one for each test, all caught.
- Client look: `assist help`, the help pages (`vr/index`, `vr/cc-api`, `vr/helm`, `vr/hud-api`) and `vr help`, seen on an advanced computer and on an advanced pocket computer (the batch look of 2026-12-15, from this branch).

## Decisions pending (for the owner)
- Decided alone (`n1215j-da-help-width`): the shortest wordings that keep each line's shape: "show or set it: haiku, sonnet", "the Cortex's body readings" and "where this computer stands".
