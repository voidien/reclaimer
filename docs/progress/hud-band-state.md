## Tools: a [band] state for quick.sh hud (2026-12-11, hud-band-state)

- `tools/client-test/hud_setup.txt` gains a `[band]` state: `debug thrusters on` (THRUSTERS OFF left on by an earlier check took the band's lowest row and the G-force row went), `debug still on`, a Tether Anchor set fresh at `~3 ~ ~` (air first: a second run clicked the clipped anchor again and let the tether go) and clipped with `debug use`, `/vrphoto blackhole 150 100` and `/vrphoto gforce 12 11`, so `quick.sh hud NAME band` brings up the warning band over the body's cluster with its tether, black hole and G-force rows at once, the look the warning-band PRs each set up by hand.
- LOW POWER is left out: after `energy set 0` the body recharges at once, so it cannot be held (the idea `n1211v-idea-energy-hold` asks for a hold). The vrtest world loads seated at the test ship's Helm, where the band shows a pilot's rows: the state's comment says to press `quick.sh key BackSpace` first.
- Docs: `docs/debug-commands.md` (the `hud NAME [STATE]` row names `band`).
- Tests: none (a test-client setup file; `DebugCommandsListedTest` still passes).
- Client look: `quick.sh hud band band` in the test client (a full Mech at the arena, flying): at GUI 480 x 270 the band over the body's cluster reads, lowest first, "TETHER 3/16 b", "■ NO RETURN: EDGE 150 b", "■ G-FORCE 12.0 g", all three rows (`hud-band`); run twice in a row it gives the same sheet.
- Known issues: none new.
- Ref: `hud-band-state`, after `band-low-power` (dde0c11dd).

## Decisions pending (for the owner)
- n1211b-da-hud-band-state: a `[band]` state for `quick.sh hud`, holding the tether, black hole and G-force rows at once for a look at the warning band; LOW POWER left out as it can't be held. Decided alone (test aid).
