## CC item 2, PR E: a script hears the pilot come and go (`vr_pilot_seated`, `vr_pilot_left`)
- A computer listening to a Helm (`listen()`) now hears two more events, each with the player's name: `vr_pilot_seated` when a player takes that Helm's chair, `vr_pilot_left` when they are gone from it.
- They are `HelmPilotEvent.Seated` and `.Left` (PR D) passed on by `CCEventBridge.onHelmPilotSeated` and `.onHelmPilotLeft` (one listener each: the bus refuses one for the abstract class), to the computers listening to **that Helm only**, not to every Helm on the ship: the chair is the Helm's own. A Helm on no ship is told too.
- This closes the loop of the "player wins" rule (PR B): a seated pilot zeroes the script's input, and `vr_pilot_left` is the script's cue to set it again.
- Docs: `docs/CC_PERIPHERALS.md` (the Helm's event table), `docs/design/ships-and-stations.md` (the event table).
- Test: `AeronauticsGameTests.aListeningComputerHearsItsPilot` (aero suite, X 347,000): a real test player sits and gets up; the listening computer hears one of each with the name; a computer that flies the Helm without listening hears nothing.
- **Fault checks** (`tools/fault.py`, 2026-11-11): 4 of 4 faults caught (the wrong event name, the name left out of each, `vr_pilot_seated` not sent). `AeronauticsGameTests` passes whole.
- **Not in this PR:** `debug helm` naming who flies (the plan put it in C, then here). `debug helm` finds its Helm through a seated player, so a Helm under a script has nobody to find it by; it needs a way to name a Helm with no pilot, which is a small design choice of its own. Left as an idea below.
- **No reviewer agent** (rule 9): the bridge only queues; no saved data, no networking, no new extension point.

## Ideas for the owner
- **`debug helm` for a Helm with no pilot.** Today the command finds the Helm by the player seated at it. To trace a script's flying it would need another way in: the Helm the player looks at, or the nearest Helm. Then it could also say who flies (pilot, script, the hold after a loss, nobody). Not built: say if you want it, and which way in.
