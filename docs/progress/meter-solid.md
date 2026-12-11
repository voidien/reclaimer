## UI: the dust meter stays solid (2026-12-11, meter-solid)

- The owner's HUD opacity answer (n1202k-ui-hud-opacity: "bars, icons and text always solid"; the plates alone take the opacity) was not yet true of the dust meter: it still faded its icons, bars and amounts to 35% after 10 s without a change outside a cloud (`DustMeterFade`, from before the plates; the cluster-meter PR's own client look saw the amounts "dimmed by the fade"). On its plate at the top of the body's cluster that left a 35% grey number on a dark plate. Now the meter draws solid always; `DustMeterFade` and its test, and the amount tracking that woke it (`DustMeterAmount.step`, its test), are gone. The UI audit proposed "the fade becomes a plate fade only", but the meter shares the cluster's one plate, so there is no plate of its own to fade.
- Tests: none new (a removal: nothing is left to break; `DustMeterAmountTest`, `DustMeterLayerTest` and `HudSlotsTest` pass).
- Client look: 2026-12-11, test client, full HUD, Carbon set to 600: 18 s after the last change (the old fade began at 10 s) the four rows' icons, bars and amounts were still solid white and colour on the cluster's plate, "0.3", "180", "0" and "600" all reading clearly.

## Decisions pending (for the owner)
- n1211zb-da-meter-solid: the dust meter no longer dims after 10 s idle; it stays solid as the owner's opacity answer says of bars, icons and text. (Decided alone: screen layout; the audit's "plate fade only" has no plate of the meter's own to fade.)
