## Tools: the Create integration report (2026-12-08, integration-report)

- `tools/integration_report.py` (IDEA-006's first PR, the owner's ask of 2026-12-07): every `create:`, `tfmg:`, `createaddition:` and `createpropulsion:` id our code and data name, in `src/main` and `src/generated`, grouped by use (recipe type, recipe, tag, data map, loot table, model or texture, code) with counts; `--ns`, `--files`, `--top N` (12 a use by default, 0 for all) and `--machines`, which prints the new table "Machines, ours and theirs" in `docs/design/ships-and-stations.md` (from the research of 2026-12-07). Today: create 229 ids, tfmg 18, createaddition 3, createpropulsion 3. Read-only.
- Tests: `tools/test_integration_report.py` (a planted id of each namespace found under its use, other namespaces skipped, the report's counts and files, the machine table read from a doc and from the real one); `tools/verify.sh` runs it when the tool or that design doc changes. Fault: tags read as "other data" fails two tests (by hand).
- Docs: `docs/debug-commands.md` (a row), `docs/design/ships-and-stations.md` (the table, and the report bullet says it is built).
- Not seen in a client: a script, nothing in the game.

## Decisions pending (for the owner)

- (n1208a-integration-report-shape) The report counts ids written whole, so Java that builds an id from two strings is missed, and it groups by the kind of file (recipe, tag, loot table...), with Create Propulsion added to the three namespaces the plan named; tool details, decided alone.
