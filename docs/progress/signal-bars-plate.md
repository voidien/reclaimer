## UI: the signal bars stand on a plate, unlit ones dull (2026-12-11, signal-bars-plate)

- The UI audit's top right ("signal bars get the bright and dull icon look"): the link's four bars, shown while the mind is in a shell, now stand on the HUD's dim plate, and an unlit bar takes a toggle icon's off colour (`ToggleIcons.DIM`) instead of a faint white; lit ones stay cyan, red at one bar. `SignalBarsLayer.colour`; `width` and `bottom` take the plate's pad, so the top centre and the Swarm Uplink's lines keep clear of it; its keep-out box takes the pad too.
- Tests: `SignalBarsLayerTest` (new); `SwarmStatusLayerTest`, `HudSlotsTest` pass; faults 2 of 2 caught.
- Client look: 2026-12-11, test client, a Mech shell linked (`link spawn mech`, `link force`), full HUD: the four bars at the top right on the dim plate (sampled: plate 8,12,16; bars 67,213,234), the plate ending 2 px past the bars. All four were lit at full signal, so an unlit bar's dull grey was not seen; `SignalBarsLayerTest` holds its colour.

## Decisions pending (for the owner)
- n1211zd-da-signal-bars-plate: the shell's signal bars get the HUD's dim plate, and unlit bars the toggle icons' dull grey, as the UI audit proposed. (Decided alone: screen layout.)
