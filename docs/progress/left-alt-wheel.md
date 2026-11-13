## 2026-11-13: the Module Wheel moves off Left Alt (audit)
The audit found that Left Alt was two keys away from a Helm: the body's Free Look (`fly_free_look`, built 2026-11-09) and the Module Wheel. `KeyDefaultsTest.KNOWN` listed the share as meant ("the wheel's screen stops the free look"), but that is the bug: on any body with tool mounts, holding Left Alt opened the wheel, and its open screen stopped the free look (`OrbitState.swings` lets go while a screen is open), so free look never worked on those bodies.
- `ModKeyMappings.MODULE_WHEEL` defaults to the key under Esc (`GLFW_KEY_GRAVE_ACCENT`). Free Look keeps Left Alt, as in Space Engineers and as the owner's answer of 2026-11-09 has it. Every letter A to Z is already ours or vanilla's, and vanilla binds nothing to the grave key; the other mods' defaults were not checked one by one (NeoForge's Controls screen marks a clash red).
- The `fly_free_look + module_wheel` row is gone from `KeyDefaultsTest.KNOWN`, so the test now fails if the two share a key again.
- Comments in `ModKeyMappings`, `SeatKeyContext` and `ClientBodyController`, and the texts in `docs/design/ui.md` ("Keys"), `docs/design/body.md` ("Modules") and `docs/PLAYTEST.md`, now name the new key. The Codex's key tables read the binding, so they follow on their own.
- A world played before keeps whatever its `options.txt` saved: a player who had the wheel on Left Alt still has it there until they rebind it (Controls, or the Codex's Controls chip).

In-game check: on a body with a tool mount, hold Left Alt in flight. The view swings and the wheel stays shut. Hold the key under Esc and the wheel opens; let go and it picks the hovered tool.

## Decisions pending (for the owner)
- **The Module Wheel's key (2026-11-13, default taken alone):** the wheel moved from Left Alt to the key under Esc (grave accent), so Left Alt is only Free Look and free look works on bodies with tool mounts. Other choices: a mouse button (middle is the orbit camera's old key), Left Alt for the wheel and Free Look moved instead, or a modifier pair such as Ctrl+Q. The default is reversible: one constant in `ModKeyMappings`.
