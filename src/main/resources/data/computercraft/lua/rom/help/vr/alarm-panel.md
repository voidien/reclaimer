# Alarm Panel

Sounds the alarm of the vessel it is aboard: every Alarm Light with power goes round, and every Alarm Panel gives a redstone signal, until a hand or a script silences it. Damage to the vessel sounds it too, for `shipBlocks.alarmSeconds`. Off a vessel the panel is only its own redstone signal.

- `isSounding()`: whether the alarm sounds
- `getReason()`: why: `"called"` (a panel or a script) or `"damage"`; nil while it is quiet
- `sound()`: sounds the alarm until it is silenced
- `silence()`: silences it, whatever set it off; the next damage sounds it again
