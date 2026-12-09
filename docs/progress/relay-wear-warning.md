## Railguns: a Cargo Relay warns an hour before it fails, in chat and to computers at both ends (2026-12-09, relay-wear-warning)

The second half of `relay-wear-warning` (the Create plan; the owner's answers of 2026-12-07: a warning an hour before, on the HUD and as a CC event), after `relay-wear`.

- **When:** as a relay's life left falls to `railgun.relayWarnTicks` or below while it wears (new config, 72,000 ticks, an hour; 0 warns never), once (`CargoRelay.warnsAt`). A relay that never wears, has failed, or was launched with no more life than the warning never warns.
- **Players:** every player online reads "The Cargo Relay from the railgun at X Y Z to the Catcher at X Y Z fails in about N minutes." in chat (yellow; the minutes rounded up).
- **Addons:** a new `CargoRelayFailingEvent` (`api.event`, told only): the relay's id, its railgun and Catcher (`GlobalPos`) and the ticks left; in `docs/design/extension-points.md`.
- **Computers:** `vr_relay_failing` (relay id as a string, ticks left) to computers listening at the railgun and at the Catcher, each in its own world (`CCEventBridge`); in `docs/CC_PERIPHERALS.md` and the events table in `docs/design/ships-and-stations.md`.
- Tests: `CCRelayWarningGameTests.aRelayAboutToFailWarnsTheComputersAtBothEndsOnce` (both ends hear it with the right values, a computer at the Catcher's coordinates in the wrong world doesn't, and a minute's more wear tells nothing again); `CargoRelayTest.itWarnsOnceAsItsLifeFallsToTheWarning`.
- Seen to fail: 5 of 5 faults caught (`tools/fault.py`): no warning, the Catcher's end left out, the Catcher's end looked up in the railgun's world, and a warning every minute after (the GameTest and the unit test).
- Client look: the warning line shown in the test client by `/tellraw` with its key (`~/Projects/reclaimer-audit/solo-1209/relay-wear-warning-look.sh`, `build/client-shots/relay-wear-warning-chat-crop.png`): it reads whole in yellow on two chat lines at GUI scale 2.
- Not built: a HUD line of its own; the warning is the chat line (open question below).
- Docs: `docs/design/ships-and-stations.md` (Wear), `docs/CC_PERIPHERALS.md`, `docs/design/extension-points.md`.

## Decisions pending (for the owner)

- n1209m-relay-warning-hud (open): the warning is a chat line, once. Options: keep (recommended); a HUD line too, until the relay fails or is replaced; a HUD line instead.
- n1209m-relay-warn-config (open): the config is `railgun.relayWarnTicks` (72,000). Options: keep (recommended); hours in a `cargoRelay` section with the life moved too; another name.
- n1209m-relay-failing-cc (open): `vr_relay_failing` carries the relay id and the ticks left. Options: keep (recommended); also both ends' coordinates; ticks left only.
