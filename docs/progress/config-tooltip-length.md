## Tools: config tooltips that fit the screen (config-tooltip-length)

2026-12-10, wording and a unit test, under the standing yes (backlog row n1130q-config-tooltip-length).

- Closes: n1130q-config-tooltip-length

## What was built
- Five config comments over 400 characters shortened, their rules kept: `gLimit`, `bodyDustRange`, `catchUpOrbits`, `rockTearChance` and the client's `hiddenLayers` (1,235 characters, now the bare list of layer ids; what each layer is stays in `docs/design/ui.md`). No option, default or range changed. `en_us.json` generated again.
- `ConfigNamesTest.everyTooltipFitsTheConfigScreen`: a tooltip's own text (its comment, the default line aside) is at most 400 characters; `hiddenLayers`, a list of one-word ids, keeps a cap of 560 of its own.

## Decisions pending (for the owner)
- (Decided alone: wording; row `config-tooltip-length`.) The cap is 400 characters, with the id list of `hiddenLayers` at 560; its layers lost their short descriptions in the tooltip (the ids are kept). The quoted owner's answers left the `bodyDustRange` comment (they stay in `docs/progress/` and `docs/history/`).

Not seen in a client: NeoForge's config screen draws and wraps the tooltip from `en_us.json`, unchanged in how; the text is shorter only.
