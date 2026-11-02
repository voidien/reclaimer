## The Probe Launcher fires
- A launcher now fires, for now from a computer (`canFire`, `fire`): the screen's aim and fire come in the next PR. A shot takes one casing, Forge Energy and at least 64 RPM, and its flight is saved on the level, so it needs nothing loaded and survives a restart.
- At its target a probe loads its own chunk and comes down on the first free place, a capsule opens over 3 seconds, and the chunk stays for a minute. A shell comes out for whoever fired it, and a Relay as a block.
- `debug probes` and `debug probes hurry` are new, and so are `ProbeFiredEvent` and `ProbeLandedEvent`.
- **Placeholders:** the capsule's texture and its four stage models.
- **Decided alone:** a landed block gets its Forge Energy full from the capsule's battery, because a Relay out there has no power, and that buys it 100 seconds; a shot from a computer gets its shell for whoever placed the launcher; 3 seconds to open; aimed into rock it climbs to the first free place.
- **Crashes (the T14's review):** a shot reaches the disk as soon as it is fired, so a crash can't lose it, though it can leave the payload in the launcher as well. A landed shell has a fixed id and a copy in its owner's outbox, so a crash neither doubles nor loses it.
- **Known gaps:** a landed Relay can be doubled by a crash, which is cheap. A capsule can come down inside a ship's hull, because landing doesn't look at ships. A shell needs its owner online as it lands to get its outbox copy.
- **Not tested:** the capsule's last resort of breaking a block, which takes a column solid to the build limit.
