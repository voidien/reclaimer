## 2026-12-25: alarm lights and a wall switch for them (`ship-alarms`)
The owner's briefing answer of 2026-12-25: "Alarm lights (redstone, or when the ship takes damage) with a wall switch panel".
- **Alarm Light:** a ship light that goes round, red until dyed. It shines on a redstone signal and while its vessel's alarm sounds; like every ship light it needs Forge Energy.
- **Alarm Panel:** a wall switch. A press sounds the alarm on every Alarm Light aboard with no wiring; a press on any panel aboard silences it. While the alarm sounds, whatever set it off, a panel gives a redstone signal, so it can shut doors.
- **Damage** sounds the alarm for 10 seconds after the last hit (config `shipBlocks.alarmSeconds`): a crash, a black hole, or wear by anything but weather.
- Computers: `isSounding`, `getReason`, `sound`, `silence` on the panel; the light has every ship light's functions.
- No far screen (neither has a screen). Prices are placeholders.
- **Tests:** `AlarmTimesTest`, `AlarmGameTests` (aboard, and off a vessel), `CCPeripheralGameTests.theAlarmPanelIsAPeripheral`.
- Client look: 2026-12-25, an Alarm Light lit red by redstone, one dark, a yellow one, and the panel, on a wall. Fixed there: an iron cap hid the glass of a light on a wall from in front; two hoops guard it now, and the beam sweeps over its end.

## Decisions pending (for the owner)
- (n1225q-alarm-power) **Does an Alarm Light need power?** Yes, Forge Energy as every ship light, and it holds enough for about three minutes of alarm with the power out (default), or none at all.
- (n1225q-alarm-seconds) **How long does damage sound the alarm?** 10 seconds after the last hit (default), 30, or until a hand silences it.
- (n1225q-alarm-sound) **Does it make a sound?** No, light only (default), or a siren near each panel.
- (n1225q-alarm-weather) **Does weather's wear on Earth sound it?** No (default), or yes.
