## Compat, Jade: a block's given name (2026-12-06, names-jade)
- From row(s): cp-names-row-label, cp-trial-rows (decide and log); the Control Panel plan's PR 23. Builds on `block-names-api` (`control/BlockNames`).
- **What changed:**
  - `compat/jade/VoidReclaimerJadePlugin`: `BlockNameData`, a server data provider for any block entity that sends `BlockNames.name` (a bell's name and our blocks' names are not on the client), and a head line, right under Jade's title, with the name in italics, shown only when the title does not already say it. Its own Jade toggle, `void_reclaimer:block_name`, on by default. Jade loads it only through the plugin, as before.
  - `compat/jade/BlockNameLine`: the pure rule (a name, not blank, unlike the title's text).
  - `datagen/ModLangProvider` + `en_us.json`: the toggle, "Void Reclaimer: a block's given name".
  - Docs: `docs/design/ships-and-stations.md` (the Jade part), `docs/design/extension-points.md` (`BlockNameData` with the plugin's singleton enums).
- **Tests:** `BlockNameLineTest` (unit): a named bell and a named Gravity Generator show the line, also with Jade's title off or missing; a named chest whose title is its name, an unnamed block and a blank name do not.
- **Seen to fail:** unit, 4 of 4 (light lane): the title not compared (the chest got a second line), a blank name shown, and no title read as a null (a null pointer); the last was missed until the test gained its no-title case.
- Not seen in a client: the heavy lock was queued behind other lanes' ships and the lane stops at 01:05; for the stretch's batch look (Jade over a renamed Gravity Generator, bell and chest at GUI scale 2 and 3).
- Left: the client look above. The lang line was added to `en_us.json` by hand in sorted place (the heavy lock was queued); `tools/verify.sh` reruns `runData` and fails on any difference.
- Old wording: none.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1205f-da-names-jade-1: the toggle reads "Void Reclaimer: a block's given name". Why: the plan's wording, in the shape of the plugin's other toggles.
- Decided alone, yours to undo: n1205f-da-names-jade-2: the name is a line of its own right under Jade's title, in italics, and only when the title's text is not already the name (a named chest's title is). Why: italics is how vanilla marks a renamed item, and the head keeps the name beside the title it qualifies.
