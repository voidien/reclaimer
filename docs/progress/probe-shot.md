## The Probe Launcher fires
- A launcher now fires, for now from a computer (`canFire`, `fire`): the screen's aim and fire come in the next PR. A shot takes one casing, Forge Energy and at least 64 RPM, and its flight is saved on the level, so it needs nothing loaded and survives a restart.
- At its target a probe loads its own chunk and comes down on the first free place, a capsule opens over 3 seconds, and the chunk stays for a minute. A shell comes out for whoever fired it, and a Relay as a block.
- `debug probes` and `debug probes hurry` are new, and so are `ProbeFiredEvent` and `ProbeLandedEvent`.
- **Placeholders:** the capsule's texture and its four stage models.
- **Decided alone:** a landed block gets its Forge Energy full from the capsule's battery, because a Relay out there has no power, and that buys it 100 seconds; a shot from a computer gets its shell for whoever placed the launcher; 3 seconds to open; aimed into rock it climbs to the first free place.
- **Known gap:** like any move between a block and the level's data, a crash in the middle of an autosave could lose or double a payload.
