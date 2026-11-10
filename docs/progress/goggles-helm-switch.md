## HUD: a switch for the goggles readout at the Helm (2026-11-10)
The owner's answer on "Stretch Calls 11-10b" (goggles: hidden while seated, plus a config switch). Create's goggles readout stays hidden while the player sits at a Helm; the new client option `hud.gogglesAtHelm` ("Goggles readout at the Helm", off by default) shows it there again.

- Files (workflow rule 2's list, written here because the stretch was unattended): `ClientConfig.GOGGLES_AT_HELM`, `HiddenLayers.hiddenAtTheHelm` (now takes the option), `ConfigNames`, the generated lang, `docs/design/ui.md` ("Hiding a layer").
- Test: `HiddenLayersTest` also checks that the option brings the readout back. One fault caught: a rule that ignores the option.
- Not seen in the client: the option's row on the config screen.
