# Void Reclaimer

A singleplayer NeoForge mod for Minecraft 1.21.1. You wake as a nameless AI drone in deep space, with no gravity, no enemies and no combat: the danger is the void and your own flying. Gather cosmic dust, grow a modular body, mine asteroids, build floating stations and ships, and at the end go back down to heal a ruined Earth.

There is no Overworld start: new players and respawns go to deep space.

## Requirements
- Minecraft **1.21.1** with **NeoForge 21.1.265** or later.
- The mods below. Version ranges are the ones the mod asks for at start-up.

### Required
| Mod | Versions |
|---|---|
| GeckoLib | 4.9.3 or later |
| Create | 6.0.10 up to 6.1 |
| Create Aeronautics (bundles Simulated and Offroad) | 1.3.2 up to 1.4 |
| Sable | 2.0.6 up to 2.1 |
| Create Crafts & Additions | 1.7.2 or later |
| Create Propulsion: Simulated | 1.1.5 or later |
| Create: The Factory Must Grow | 1.2.0 or later |
| Create: Advanced Electricity / Technology Addon (CurseForge) | 1.21.1 1.0.0 or later |
| Create: Advanced Computer Technic (CurseForge) | 1.21.1 1.0.0 or later |

### Optional
| Mod | What it adds |
|---|---|
| JEI (19.0 or later) | The Replicator's and the machines' recipes, and their lookups |
| Jade (15.10 or later) | Our machines' lines when you look at them |
| CC: Tweaked (1.120.2 or later) | Peripherals and events on our blocks, for scripts that fly ships, dock and run stations |
| Jade Sable Compat (client only, not ours) | Lets Jade see blocks on Sable ships, which it can't by itself |

### Performance mods
Sodium, ModernFix, FerriteCore and ImmediatelyFast are supported, and every development run uses them. Iris is not supported.

## Recommended settings
- **Jade's box:** Jade draws at the top centre by default, where our HUD's markers can be. The mod moves Jade's box below its own top-centre lines, but a marker can still sit under it. If that bothers you, move Jade's box to another place in Jade's own settings.
- **Hot-air balloons (Create Aeronautics):** at its default strength a full burner lifts several times what a light balloon needs, so the balloon shoots straight up. For a gentle climb, trim the burner's signal, or lower `hotAirStrength` in Aeronautics' server config (`[physics]`): we recommend **1.2**, which lifts the showcase airship about 3 blocks a second with a full burner (the default 1.5 gives 7, and 1.0 only just holds it up). A pack can ship it as `defaultconfigs/aeronautics-server.toml`; ours is `docs/pack/defaultconfigs/aeronautics-server.toml`. The number fits that airship's balloon against its weight: a small balloon on a heavy hull may not rise at 1.2, and a big one on a light hull still climbs fast, so trim the signal as before.

## Building from source
Java 21. `./gradlew build` builds and runs the unit tests; `./gradlew runClient` starts a development client. The toolchain, the exact versions and the other Gradle tasks are in `docs/toolchain.md`; how the project is worked on is in `CLAUDE.md`.

## Licence
All Rights Reserved: the full terms are in [`LICENSE`](LICENSE), which also goes in the mod's jar and its api jar. The mod depends on, and never bundles, the mods above, each under its own licence.

## Permissions
A short form of the written permissions in `LICENSE`:
- **Modpacks:** yes, with the unchanged jar as released, a credit and a link to where the mod is published, and no charge for the pack.
- **Addons:** yes. An addon may depend on the mod, compile against and call its public API (`com.voidreclaimer.api`, the `void_reclaimer-api` jar) and be released as its own jar, as long as it includes none of the mod's own code, art or files. `docs/design/extension-points.md` lists what the API offers.
- **Not allowed:** reuploading the mod, releasing a changed copy or a fork, and reusing its code, art, models, sounds or text elsewhere.
