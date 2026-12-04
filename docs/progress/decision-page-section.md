## Tools, a decisions-page row can name the Mission Control section it belongs to (2026-12-04, decision-page-section)
- `tools/decision-page/build.py`: a row takes an optional `section` (an id, alias or retired id of `tools/mission/sections.json`). The page shows it as a small grey tag after the row's title (`template.html`). Extract, rebuild, trim and answer keep it (it lives in the row's JSON), and `build.py answered` prints it as `[ships]` after the row id.
- Validation: `build PAGE.json OUT.html --new ID ...` refuses an unknown section on the rows named with `--new` (the message lists the known ids). A row already on the page, or any build without `--new`, only prints a warning, so a later map change never blocks a rebuild. A blank or non-text section is always refused. The names are read from `origin/main` with `git show`, so a checkout that is behind still knows new ids; the file on disk is the fallback, and if neither reads, the check is skipped with a warning.
- The `decision-page` skill gets the field and the `--new` flag in one bullet; the `build.py` row of `docs/debug-commands.md` says so.
- Tests: `tools/decision-page/test_build.py` (a `SectionTest` of eight cases: a known section builds and shows the tag, an alias and a retired id build, a new row with an unknown section is refused naming the known ids, an old row only warns, a blank section is refused, a missing map skips the check, `answered` keeps the tag, the command line takes `--new` and refuses a stray flag).
- Seen to fail (`tools/fault.py`, through `tools/heavy.sh`, since light.sh's list does not take this test): 4 faults, each caught at its own case: old rows refused too (the command-line case), the tag left out of `answered`, the tag left out of the template, retired ids left out of the known names.
- Not seen in a client: the tag is on a decisions page, which no client shows; it is a small grey label beside the title.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1204q-da-decision-page-section-1: the field is optional, since the pages already published have no sections.
- Decided alone, yours to undo: n1204q-da-decision-page-section-2: refuse only the rows named with `--new`; old rows warn, so a later map change never blocks a page rebuild.
- Decided alone, yours to undo: n1204q-da-decision-page-section-3: ids are read from `origin/main`, not the checkout, so a builder that is behind still accepts a new section.
- Decided alone, yours to undo: n1204q-da-decision-page-section-4: the answered line is left as it was (no section in it), and only `build.py answered` prints the tag, so the archive's word-for-word lines do not change.

## Ideas for the owner
- `tools/decision-page/build.py` could take a list of new ids from a diff of the extracted page against the page being built, so `--new` need not be typed.
