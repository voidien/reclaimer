## 2026-11-17: the owner's answers to the T14's six Running-page rows
The owner answered all 11 rows of the Running Decisions page (v192), every one "Keep (recommended)" (the Omen's message of 2026-11-17). Six were the T14's autopilot rows; nothing changes in code, and the "Decisions pending" bullets for them in this file are settled as built:
- **t1117a-last-end-where:** `getLastAutopilotEnd()` stays a separate call from `getAutopilot()`.
- **t1117a-self-flag-lost:** a lost script (`script_lost`) is not the script's own doing: `byScript` is false for it.
- **t1117a-self-flag-name:** the flag stays `byScript` (Lua table, the fourth value of `vr_autopilot_done`, `HelmAutopilotEndedEvent.isByScript()`).
- **t1117a-dock-phases:** `approaching`, `waiting` and `closing`.
- **t1117a-match-lost-gone:** the pilot is told only when a match ends for distance, not when the vessel is gone.
- **t1117b-face-reached-band:** `reached` stays within 2 degrees (`Autopilot.FACING_REACHED_DEGREES`).

### Decisions pending (for the owner)
- None.

### Ideas for the owner
- None.
