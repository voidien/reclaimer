## Screens: one-of-a-kind, lines that count one thing say one (2026-12-21, one-of-a-kind)

- Lines that could read "1 dishes" have a line for one: the Swarm Dish (a lone dish says no "shared among"), a Fabricator tree of one run, the Body tab's missing section, the Matter Extractor's waiting item, a section's row, a Monolith's villager, the kinds a Fabricator's storage leaves out, a Cargo Relay's last minute, a second in the narrator's recipe line and a vessel of one block under the goggles.
- `src/test/resources/plural-lint-allowed.txt` has no "to fix" line left; three lines on it never count one, and say why.
- Tests: `PluralLintTest.everyOneItemLineIsPickedSomewhere` (each one-item line is named in the code), `RecipeRowsTest`, and `twoDishesShareTheSwarmsPowerAndADarkOneTakesNone` reads both dish lines. Faults: `playthrough-1220/faults/one-of-a-kind.txt` (2).
- Known issues: none.
- Client look: a lone Swarm Dish used by hand reads "taking 0 FE a tick, holding 0 of 20000 FE", with no "shared among" (2026-12-21). The other lines were not looked at.
