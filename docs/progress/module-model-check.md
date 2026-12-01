## Tests: a check names every module with no body model, against an allowed list (2026-12-01)
- Answers the audit page's row n1201a-i-state: the owner's answer builds only "a fast check listing module items with no model, against an allowed list".
- **Why:** a fitted module is drawn from `geo/module/<item id>.geo.json` (`BodyPartsLayer.drawPart`, through GeckoLib's cache), and a module with no such file draws nothing on the body. Only 18 of the 54 module and tool items have a model, so 36 fitted modules are invisible, and a new one without art would join them unnoticed.
- **The check:** `client/render/body/ModuleModelsListedTest`, a unit test in fastTest. It reads the module items from `ModItems.java` (every `DeferredItem<ModuleItem>`: the `module(...)` and `tool(...)` helpers and the Running Lights), because the item registry needs the game to start. It compares them with the files under `geo/module`.
  - A module with no model that is not on the test's list `NO_MODEL_YET` fails, by name.
  - A name on the list that now has a model, or is no longer a module item, also fails, so the list shrinks as models arrive and never goes stale.
  - The list holds today's 36, grouped as sensors, tools, cores and engines, storage and cargo, hull and utility.
  - A small test checks the reader finds all three ways a module is registered, and skips a section.
- **The stand-in:** the plain stand-in shape planned for modules with no model (n1201a-p-prices-art) does not count as a model here. It keeps a fitted part from vanishing, but the part still needs its art, so it stays on the list until its own `.geo.json` arrives. The test's doc says so.
- `docs/design/body.md` names the check where it says items without a model are not drawn. It is a test, not a debug command, so it is not in `docs/debug-commands.md`.
- **Tests:** fastTest passed. Three faults with `tools/fault.py`, after a green baseline, all caught:
  - `mag_boots` taken off the list: `everyModuleWithNoModelIsOnTheList(): these module items have no model in src/main/resources/assets/void_reclaimer/geo/module, so they draw nothing on the body: add a model ...`.
  - `thruster_mk1` (which has a model) put on the list: `these are on ModuleModelsListedTest.NO_MODEL_YET but have a model now, or are no longer module items: take them off the list ...`.
  - The Gravimeter registered as `gravimeter_x` in `ModItems`: `these module items have no model in .../geo/module, so they draw nothing on the body ...`.
- Not seen in a client: a test only, no player text.

## Decisions pending (for the owner)
- Decided alone (tools/tests): the check is a unit test that reads `ModItems.java` rather than the registry, and its allowed list also fails on a stale name, so each new model must take its module off the list in the same PR.
