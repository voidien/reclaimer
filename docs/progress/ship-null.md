## 2026-11-18: `debug shipspin` and `debug shipspeed` name the vessel
Seen in the stretch's client look (`drone-waiting-for`): both replies said "Ship null set turning at ..." for a vessel Sable assembled, which has no name.

- `debug/ShipSpeed.vessel(name, id)` (new, pure): "Vessel" and the name, or with none (or a blank one) the id's first eight characters, as `debug gforce ship` already says ("Vessel e320fe47"). Both replies in `command/ModCommands` use it.
- Unit test `ShipSpeedTest`: unnamed, blank and named. Seen to fail with the old text (`tools/fault.py`: "expected Vessel e320fe47 but was Ship null").
- `docs/known-issues.md`: its line is gone.

Not seen in a client: a debug reply in chat, the same words as the unit test reads.
