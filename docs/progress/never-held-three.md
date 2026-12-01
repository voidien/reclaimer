## Held bodies: shulkers, interaction entities and wind charges are never held, and a socket's `required` is written down as unused (2026-12-01)
- **Answers** the owner's rows n1201c-ki-never-held-three ("Add them to #never_held") and n1201c-ki-socket-required ("Write down that it does nothing yet"), from the known-issues triage of 2026-12-01.
- **`#void_reclaimer:never_held`** (`datagen/ModEntityTypeTagsProvider`) now holds `minecraft:shulker`, `minecraft:interaction`, `minecraft:wind_charge` and `minecraft:breeze_wind_charge` by default. They build their own box (`Shulker`, `Interaction` and `AbstractWindCharge` override `makeBoundingBox` without calling it), so the hold's turned box never reached them and they stood upright on a tilted deck. A pack can still take them out or add more. Of the four, only the shulker is a living thing a field takes today; the other three are kept out in case a pack makes a field pull them (`#void_reclaimer:pulled_by_gravity_fields`).
- **`docs/design/extension-points.md`:** the tag's row says what it holds by default, and the chassis row says a socket's `required` is read by nothing yet (reserved: setting it changes nothing).
- **Known issues:** L37 is narrowed (the overriding entities are gone from it; `getEyeY` and the render pose stay). L67 is closed: its file is deleted, since the owner's answer was to write the limit down, which this does.
- **Test:** `HeldRuleGameTests.aShipsFieldHoldsWhatItReachesAndLetsGoWhenOff` also puts a shulker on the tilted deck beside the tagged cow, and checks it is never held.
- **Fault (`tools/fault.py` on the generated tag):** `"minecraft:shulker"` swapped for `"minecraft:wither"` in `never_held.json`: caught: "a shulker, tagged never held by default, was held". Before it, the test passed with the four entries (75 ticks), and fastTest passed.
- Not seen in a client: no player text.

## Decisions pending (for the owner)
- None.
