## An optional Jade plugin
- Jade 15.10.6+neoforge is an optional dependency: compiled against and in every dev run and GameTest, never bundled (its licence is CC BY-NC-SA), `optional` in `neoforge.mods.toml`. `compat/jade/VoidReclaimerJadePlugin`, found by Jade through `@WailaPlugin`.
- Our ten machines show their goggle lines in Jade under the block's name, less energy, tanks and items, which Jade draws from the block's capabilities (`MachineGoggles.forJade`, `MachineGogglesTest`). A wreck's Old Locker shows nothing of what it holds.
- Jade Sable Compat is left to players: Jade doesn't see blocks on a Sable ship by itself (`docs/design/ships-and-stations.md`).
- Checked in the client: the Probe Launcher read "Needs a payload" and its range over Jade's own FE bar; an Old Locker with three diamonds showed only its name, and a chest beside it showed "3x Diamond". No GameTest: Jade's client side doesn't run on a GameTest server.
- Fixes a missing full stop in `docs/debug-commands.md`'s `tools/fault.py` row.
