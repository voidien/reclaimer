## The Mag Clamp in a running client (2026-11-16)

A look at the Mag Clamp in the headless client on main (`505fda33e`), after both of its parts merged without one. Creative, deep space, a Mag Clamp facing west and one facing up on a stone wall, a Docking Clamp beside them for comparison. No code changed.

- **Art:** the placeholder textures load on every face (no missing-texture squares). The face's two copper bars and the side's copper corners tell it apart from the Docking Clamp's gold corners at a glance, though both read very dark against deep space.
- **Right-click, not on a vessel:** off, it says "The clamp is off." (cyan); powered by a redstone block, "The clamp must be built into a vessel or station." (red). Both read well.
- **Jade:** "Mag Clamp" and its energy bar (`0FE / 4kFE`) only. The Docking Clamp beside it adds a goggles line ("Not on a station: build it into one"); the Mag Clamp has no goggles lines at all (`MagClampBlockEntity` does not implement `IHaveGoggleInformation`).

## Ideas for the owner
- **Goggles lines for the Mag Clamp,** like the Docking Clamp's: its status (off, nothing there, pulling, locked, stalled, no energy, not on a vessel) and, while pulling, the gap. Today the status shows only on a right-click or to a computer.
- **Say both when both apply:** a clamp placed off a vessel and not powered says only "The clamp is off."; the player learns that it must be built into a vessel only after powering it. The off message could add "and is not on a vessel" when that is also true.
