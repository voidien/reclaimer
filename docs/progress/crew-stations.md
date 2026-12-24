## Phase: multi-seat bridges (2026-12-24, `crew-stations`)
Stays on its branch until the owner has looked at the pictures. Stacked on `ship-log-screen`.
- A new block, the Crew Station (a working name): a chair with a small console, any number on a vessel. Using it seats you, and you ride a dock, a portal, a jump and a turning hull as the pilot does. You read what the pilot reads and look round freely.
- One person flies at a time. Take or Hand Over Controls (Enter) takes the controls when nobody flies, and asks when someone does. Only the one flying can hand them over, give them back to the Helm's sitter or let go of them.
- When the one flying gets up, dies or logs out, the Helm's sitter flies; with none, the vessel does what it does when a pilot leaves. Who flies is not saved.
- The server drops the keys, the mouse and the vessel's switches of a sitter who does not fly. `HelmPilotEvent`, `getPilot()` and the goggles say who flies.
- A station on a vessel with no Helm is a seat. A vessel with a Helm and no station is as before: nothing new is sent and the key does nothing.
- For computers: the station's `getSitter()`, `isFlying()` and `hasHelm()`, and the Helm's `getCrew()`.
- For checks: `debug sit station [player]` and `debug controls [player]`, to be the second person with a `debug standin`. Network version 26.
- Tests: `ControlsTest` (the rule of who flies, with a seeded run of presses) and `SneakToLeaveTest`; ten GameTests in `CrewStationGameTests` (seat, ask, hand over, a press that only asks, leaving, death and logout, a broken Helm, no Helm, no station, a dock and its release, the portal) and the station's peripheral in `CCPeripheralGameTests`.
- Faults: 36 of 36 caught (8 unit, 27 aero, 1 main). Two were missed at first: the dock test's Crew Station now stands nearer the base's Helm than its own, and a check of a removed seat that could never matter is gone.
- Client look: a small bridge with a Helm and two stations, from the front and the back, and the HUD from the station with nobody flying, with another flying, asking, being handed the controls and flying; the ask line at the Helm. The console's screen was bright cyan behind the hotbar and is dark glass now. Not looked at: the radar and Mk II contacts from a station, and a second real client.
- Left: three `fastTest` failures on this branch are `ship-log-screen`'s own (the log screen's title, its opener and its payload samples) and are fixed in `hull-lettering`.

## Decisions pending (for the owner)
- (n1224c-q-crew-name) The name: "Crew Station" (`crew_station`), a draft.
- (n1224c-q-crew-key) The key: Enter, "Take or Hand Over Controls", one key for taking, asking, handing over, giving back and letting go.
- (n1224c-q-crew-price) The price: 26 metallic, 12 silicate, 20 ice and 40 carbonaceous dust and 1 circuit (30, 20, 20 and 40 as dust alone), 40 s, at the Starship milestone; the Helm is 32, 14, 20 and 50 and 2 circuits, 60 s.
- (n1224c-q-crew-look) The look: the picture of the station beside a Helm; andesite and brass, drawn in code.
- (n1224c-q-crew-times) An ask stands 10 s and is read again every 2 s; the first ask stands, a second asker is told so; a press within half a second of coming to fly does nothing.
- (n1224c-q-crew-switches) Only the one flying works the jump, the parking hold, the speed match, the Mag Clamps and the dampener keys.
- (n1224c-q-crew-cc) The computers' names: `getSitter`, `isFlying`, `hasHelm`, and the Helm's `getCrew`.
