## Phase: multi-seat bridges (2026-12-24, `crew-stations`)
- A new block, the Crew Station: a chair with a small console, any number on a vessel. Using it seats you, and you ride a dock, a portal, a jump and a turning hull as the pilot does. You read what the pilot reads and look round freely.
- One person flies at a time. Take or Hand Over Controls (Enter) takes the controls when nobody flies, and asks when someone does. Only the one flying can hand them over, give them back to the Helm's sitter or let go of them.
- When the one flying gets up, dies or logs out, the Helm's sitter flies; with none, the vessel does what it does when a pilot leaves. Who flies is not saved.
- The server drops the keys, the mouse and the vessel's switches of a sitter who does not fly. `HelmPilotEvent`, `getPilot()` and the goggles say who flies.
- A station on a vessel with no Helm is a seat. A vessel with a Helm and no station is as before: nothing new is sent and the key does nothing.
- For computers: the station's `getSitter()`, `isFlying()` and `hasHelm()`, the Helm's `getCrew()`, and the Helm's `giveControls(name)`, which gives the controls to anyone seated in the vessel's chairs, whoever flies, by the path of a hand-over. True, or false and `"not_seated"`, `"already_flies"` or `"no_vessel"`.
- For checks: `debug sit station [player]` and `debug controls [player]`, to be the second person with a `debug standin`. Network version 26.
- Tests: `ControlsTest` (the rule of who flies, with a seeded run of presses) and `SneakToLeaveTest`; eleven GameTests in `CrewStationGameTests` (seat, ask, hand over, a computer's `giveControls`, a press that only asks, leaving, death and logout, a broken Helm, no Helm, no station, a dock and its release, the portal) and the station's peripheral in `CCPeripheralGameTests`. The full checks passed before `giveControls`: 3,024 main and 457 aero GameTests.
- Faults: 40 of 40 caught (9 unit, 29 aero, 2 main), four of them for `giveControls`. Two were missed at first: the dock test's Crew Station now stands nearer the base's Helm than its own, and a check of a removed seat that could never matter is gone.
- Client look: a small bridge with a Helm and two stations, from the front and the back, and the HUD from the station with nobody flying, with another flying, asking, being handed the controls and flying; the ask line at the Helm. The console's screen was bright cyan behind the hotbar and is dark glass now. Not looked at: the radar and Mk II contacts from a station, and a second real client.
- Left: a look with two real clients; until then a stand-in was the second person.

## The owner's answers (2026-12-24)
- Land it as it is; the look and the times of an ask stay as built.
- The name "Crew Station" and its price are kept.
- The key: Enter for all of it.
- Only the one flying works the switches, with the note "Future Conpilot who may have access to other sub systems": a co-pilot with some of the subsystems is a later wish, in `docs/design/plans.md`, "Round two".
- (n1224c-q-crew-cc) "A computer may also hand over the controls": built, `giveControls(name)`.

## Decisions pending (for the owner)
- (n1224e-da-crew-give) The name `giveControls(name)` on the Helm, and that it works while someone else flies.
