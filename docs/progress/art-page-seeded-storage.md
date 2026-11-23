## The art page's picked-rows command is drawn and checked in node (2026-11-23, `art-page-seeded-storage`)
Built from the known issue "The art page: commands for ticked rows are built by the template's JavaScript ... the page was not opened in a browser" (`docs/known-issues.md`, test tools), the stretch's known-issues sweep (idea `t1123b-art-page-seeded-storage`, from `known-issues-recheck7`: the node run's stub `localStorage` was empty, so the script never drew the ticked-row command). A test and tool change only: no game code, no page change.

- **The tool.** `tools/art/art_page_dom.js` takes an optional second argument, a JSON file that seeds the stub `localStorage` as `{key: value}`, as a reader's earlier ticks do (`artSel`: the keys of the ticked rows). With none, it is as before.
- **The tests.** In `PageScript` (`tools/art/test_art_page.py`): `test_rows_ticked_before_get_one_command_a_kind_that_picks_exactly_those_rows` ticks an icon, a model and an animation from sections the page runs, and checks the page draws one command for each kind the rows have and for no other, that its `--asset` words are exactly the ticked rows of that kind, that `page.selection` (the tool's own filter) picks exactly them, and that a model or animation carries `--model-style` and an icon does not; `test_nothing_ticked_draws_no_picked_rows_command` pins the other half.
- **What it leaves.** The intro's typed `--status placeholder --dry-run` (line 143 of the template) stays untested, and the page is still not opened in a browser.

**Result.** `python3 tools/art/test_art_page.py`: 21 tests, OK (2026-11-23).

Seen to fail (by hand, the template restored from a copy and `git status` clean of it): the picked-rows command without its `--model-style` for a model: the new test fails ("True != False: ... --method 3d --asset drone_body"); the template building the command from all ticked rows and not only those of the kind: the new test fails on the `--asset` words (the tool's own filter drops the extras, so `page.selection` alone does not see it); the older template-text test did not catch either.

Client look: not applicable, a test of the art page's script in node; no screen, model or text of the game is changed.

- Closes: t1123b-art-page-seeded-storage
