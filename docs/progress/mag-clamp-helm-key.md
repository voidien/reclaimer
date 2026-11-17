## 2026-11-17: the Mag Clamp, part 4: the Helm key
The Helm key step of the Mag Clamp (`docs/design/ships-and-stations.md`, "Mag Clamp"; build order step 6, "with the clamp's Helm key and events between"; with part 3, the events, both are built).
- **Ctrl+P at a Helm** (`ModKeyMappings.TOGGLE_MAG_CLAMPS`, `ToggleFlightSettingPayload.Setting.MAG_CLAMPS`): `ship/MagClamps.toggleAtHelm` finds the Helm the player sits at and switches every loaded Mag Clamp built into its vessel (`MagClampPull.aboard`) on, or, when any is on already, all off. The action bar says how many ("Mag Clamps: ON (2 aboard)"), how many redstone keeps on after an off, or that the vessel has none.
- The key and a computer share one switch on each clamp (`setOn`, saved as `computer_on`), the last to set it winning; redstone keeps a clamp on whatever the switch says.
- Lang: the key and four messages. Docs: ships-and-stations.md (part 4), ui.md, plans.md.

Decisions pending: `n1117c-clamp-key`: which key. Default taken: Ctrl+P (Space Engineers locks landing gear on P; our P is the parking hold, and Ctrl+Z the speed match beside it). Also asked there: the key and a computer share one switch (the other choice: a switch of the Helm's own, so a computer's on can't be undone from the chair).

Tests: GameTest `MagClampGameTests.theHelmKeySwitchesEveryClampAboard` (batch `mag_clamp`): two clamps aboard switched on, then off; another vessel's clamp left alone; with one clamp on already the key switches all off.
Seen to fail (`tools/fault.py`, 2 of 2 caught): the first press switching off (any-on read as all-on), and clamps of every vessel counted as aboard.
Filters run: `MagClamp,theHelmKey`, 9 of 9.
Not seen in a client: the key and its action-bar line were not pressed in a client; the press goes the way of Ctrl+Z's speed match, through the same payload.
