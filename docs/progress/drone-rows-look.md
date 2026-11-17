## 2026-11-17: drone takeover PR 4a, a drone's row on the picker shows its icon and battery
The seat's and the hop's picker listed a drone as "Drone 2, 64 blocks: 80%" on a shell's button, with the shell order buttons live (a drone refuses orders).
- `link/ShellRow`: a new field `battery`, 0 to 1, for a drone the server has loaded (`HelperDrone.battery`), `ShellRow.NO_BATTERY` (-1) for a shell or a drone whose chunk isn't loaded, since a list never loads a chunk; `showsBattery()`. The hand-written stream codec writes it last. `Signal.rows` (the seat's and the hop's) fills it from the drone in its level, by id.
- `client/screen/ShellPickerScreen`: a column of 18 pixels left of the rows, where a drone's row has the Helper Drone item's icon; its label ends ", battery 45%" (lang `screen.void_reclaimer.uplink.battery`); its HOLD, FOLLOW and COME BACK buttons are off.
- `client/debug/DebugScreens` (`/vrphoto screen shell_picker`): row 8 is a drone with 45%, and row 9 a drone in Ruined Earth with no battery to show.
- The drone body's HUD needs nothing of its own (the plan's last item): the signal bars and static show for a drone body as for a shell, and its energy is the battery.
- GameTests (`DroneRowsGameTests`): the seat's rows carry each loaded drone's battery as set (0.3 and 0.75); a shell's row shows none and the drone's numbered among them does.
- `docs/design/plans.md`: PR 4a done.
