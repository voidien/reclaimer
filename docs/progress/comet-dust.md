## Comet Dust (exploration phase, 2026-12-19, `comet-dust`)
- A fifth built-in dust kind, `void_reclaimer:comet`, "Comet Dust" (the name from the stretch's briefing), colour `0xE6B8FF`, order 4, `cloud_weight` 0: no generated cloud has it, so existing worlds keep every cloud they had; only a comet's tail will carry it (`comet-tail`, a later PR). A placeholder 9x9 icon drawn by script (`hud/dust_comet`, listed in `docs/art/ASSETS.md`).
- The dust meter (HUD and the inventory's reserves pane) shows a weight-0 kind's row only while some is held (`DustKinds.shown`), so the meter does not name Comet Dust before the player has met it; five rows still fit the reserves pane (171 + 55 = 226 of its 230).
- The Matter Extractor's built-in yields keep to the four cloud kinds (`BuiltinBlackHoles.extractorYield`), so a black hole is no source of Comet Dust; the generated black-hole files are unchanged.
- Tests: `CometDustTest` (weight 0 and never picked, clouds identical with and without it over three seeds, the meter's rows); `DustKindIconTest` covers its sprite; `DustFieldTest`'s starter-nebula check now covers the cloud kinds; `BlackHoleKindCodecTest` names the four kinds; `ExtensionGameTests.datapackDustKindIsRegistered` counts five built-ins and plasma.
- Faults (tools/fault.py, run by the ship): Comet Dust weighed into clouds, the meter showing it with none held, the Extractor yielding it.
- The body inventory's reserves pane narrows its bars so the longest name still ends inside the pane (`DustMeterLayer.namedBarWidth`): "Comet Dust" ran past its right edge at the 50 px bars.
- Client look: `/vrphoto screen body_inventory` with 37 Comet Dust held shows five rows, "37 Comet Dust" last with the comet icon and its name inside the pane after the bars narrowed; with none held the same four rows as before. The HUD's bottom-left meter was not seen: in the test world the body cluster drew nothing with or without the change (no HUD Link fitted; to look at again with `comet-tail`).
- Known issues: none.
- CC: the Cortex pocket computer's list of dust kinds now includes `void_reclaimer:comet` (it lists the registry).

## Decisions pending (for the owner)
- (n1219d-da-comet-meter-row) The dust meter shows Comet Dust's row only while some is held (any weight-0 kind, a datapack's too), so it does not hint at comets before one is met; before, every registered kind always had a row.
- (n1219d-q-comet-color) Comet Dust's colour is pale violet `0xE6B8FF` and its icon a placeholder comet; the art is yours (Retro Diffusion later).
