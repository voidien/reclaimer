# Registry Plate

A plate on a hull's side with its vessel's name and number in lit letters; plates side by side share one name, and any of them answers for its vessel. Its functions are the Helm's of the same names, so a vessel with no Helm has them too.

- `getRegistryNumber()`: the vessel's registry number, such as `"VR-0412"`, or nil on a station and on no vessel
- `getVesselName()`: the name the plate shows, or nil: its vessel's, docked too; on a station, the station's; off both, the last one it had
- `setVesselName(name)`: names the vessel, docked or not; `""` takes its name away. An error on no vessel, or for a name longer than a block's may be
- `getLogbook()`: the vessel's log, or nil: `{ distance, jumps, crashes, builtDay }`, as the Helm's
- `isTransponderOn()`, `setTransponder(on)`: whether the vessel's name shows in others' contacts (nil on no vessel), and turning that on or off (an error on no vessel)
