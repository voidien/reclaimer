## Ships: the docking approach says when a clamp is held off by a release by hand (2026-12-13, clamp-held-approach)
A follow-up to `clamp-hand-release-holds` (its xhigh review: "a pilot flying in by hand to a held clamp sees the approach as ready, but has to back off a cell for the hold to clear").
- `ship/DockingApproach` gains `heldOff` (the clamp's `heldOff()`, read where the approach is made), sent in its payload after `faceClear`; `ready()` is false while it holds. An 11-argument constructor keeps the old calls (no hold).
- Docking mode's verdict row (`client/hud/DockingLayer.verdict`): after a refusal and power, a held clamp says "LET GO: BACK OFF THE FACE" (`hud.void_reclaimer.docking.held_off`, amber), before the face and lining-up rows. A powered-off clamp still says it needs redstone first: power off ends the hold.
- A script's `getApproach().ready` is false at a held clamp too (it was true, though the clamp would not take the ship); `approachDock` still ends the hold itself (`dockingAsked()`), as before. No new key in the script's table.
- `debug dock`'s clamp line adds ", held off since a release by hand".
- Tests: `DockingLayerTest.theVerdictSaysTheRefusalFirstThenWhatTheClampStillNeeds` (held off, its colour, power first), `everyRowFitsTheBlock` (the new row), `AttitudeTest.anApproachIsReadyOnlyWhenTheClampWouldTakeTheShip` (held off), `EveryPayloadRoundTripsTest` (the flag round trips).
- Not seen in a client: the base scene's cockpit release button shows it; batched with the stretch's look.

## Decisions pending (for the owner)
- (n1213a-da-clamp-held-approach-words) A held clamp's docking verdict reads "LET GO: BACK OFF THE FACE", shown after power and before a blocked face; a script's `getApproach().ready` turns false there with no new key. Undo: other words, or a `heldOff` key in the script's table.
