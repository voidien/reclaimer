## Phase: multi-seat bridges (2026-12-24, `crew-stations`)
Stays on its branch until the owner has looked at the pictures. Stacked on `ship-log-screen`.
- A new block, the Crew Station (a working name): a chair with a small console, any number on a vessel. Using it seats you, and you ride a dock, a portal, a jump and a turning hull as the pilot does. You read what the pilot reads and look round freely.
- One person flies at a time. Take or Hand Over Controls (Enter) takes the controls when nobody flies, and asks when someone does. Only the one flying can hand them over, give them back to the Helm's sitter or let go of them.
- When the one flying gets up, dies or logs out, the Helm's sitter flies; with none, the vessel does what it does when a pilot leaves. Who flies is not saved.
- The server drops the keys, the mouse and the vessel's switches of a sitter who does not fly. `HelmPilotEvent`, `getPilot()` and the goggles say who flies.
- A station on a vessel with no Helm is a seat. A vessel with a Helm and no station is as before: nothing new is sent and the key does nothing.
- For computers: the station's `getSitter()`, `isFlying()` and `hasHelm()`, and the Helm's `getCrew()`.
- For checks: `debug sit station [player]` and `debug controls [player]`, to be the second person with a `debug standin`. Network version 26.
TESTS_LINE
FAULTS_LINE
CLIENT_LINE
- Left: three `fastTest` failures on this branch are `ship-log-screen`'s own (the log screen's title, its opener and its payload samples) and are fixed in `hull-lettering`.

## Decisions pending (for the owner)
- (n1224c-q-crew-name) The name: "Crew Station" (`crew_station`), a draft.
- (n1224c-q-crew-key) The key: Enter, "Take or Hand Over Controls", one key for taking, asking, handing over, giving back and letting go.
- (n1224c-q-crew-price) The price: 26 metallic, 12 silicate, 20 ice and 40 carbonaceous dust and 1 circuit (30, 20, 20 and 40 as dust alone), 40 s, at the Starship milestone; the Helm is 32, 14, 20 and 50 and 2 circuits, 60 s.
- (n1224c-q-crew-look) The look: the picture of the station beside a Helm; andesite and brass, drawn in code.
- (n1224c-q-crew-times) An ask stands 10 s and is read again every 2 s; the first ask stands, a second asker is told so; a press within half a second of coming to fly does nothing.
- (n1224c-q-crew-switches) Only the one flying works the jump, the parking hold, the speed match, the Mag Clamps and the dampener keys.
- (n1224c-q-crew-cc) The computers' names: `getSitter`, `isFlying`, `hasHelm`, and the Helm's `getCrew`.
