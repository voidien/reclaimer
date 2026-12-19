## Compat: compat-destructive, a warning when Sable: Destructive is loaded (2026-12-18, compat-destructive)

PR 12 of the crash plan (`docs/design/ships-and-stations.md`, "Crash damage: the feel, the warning and the Repair Bay"). Sable: Destructive (MIT, read for ideas only, the owner's rule of 2026-12-18) reacts to every Sable contact and sets broken blocks to air with no drop, so beside ours one crash breaks blocks twice and what it breaks leaves no ghost, wear or `ShipCrashEvent` (`~/Projects/reclaimer-audit/crash-1218/destructive-notes.md`, section 6).

- `compat/crash/OtherCrashMods`: with mod id `sabledestructive` loaded, the server logs a warning when it starts, and the first operator (permission level 2) to log in each server run is told once in chat (`message.void_reclaimer.other_crash_mod`: what happens and that its damage can be turned off in its config). Nothing is turned off. No packet, saved data or config.
- `docs/design/structure.md`: the package.

Tests: `OtherCrashModsTest` (found by its mod id only; only an operator, only once, only with one loaded). Faults: 3 of 3 caught (`tools/fault.py`, a wrong id, told every login, told to anyone).
Not seen in a client: the mod is not in the dev runs, so the chat line never shows there; its words are in the lang file.
Left: nothing.

## Decisions pending (for the owner)
- (n1218k-da-destructive-warn) With Sable: Destructive loaded, ours warns at start-up and once in chat to an operator; nothing is turned off (turning ours or its damage off would be a gameplay rule). Decided alone.
