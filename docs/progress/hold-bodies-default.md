## Held bodies 2.12: holding bodies is on by default (2026-11-08)
- Config `gravity.holdBodies` now defaults to true: a Gravity Generator's field on a vessel holds bodies in the vessel's frame, so they walk on its floors, walls and ceilings and ride it exactly. Its comment (and the generated config tooltip) says what off does: a field only pulls, as in open space.
- The held GameTests turn it on and, at their end, put back the default (`HOLD_BODIES.getDefault()`) instead of `false`, so a later test sees what a new world sees. `nothingIsHeldWithTheSwitchOff` still turns it off and puts the default back once it has looked.
- The whole suite with it on: main 1006 of 1006, Aeronautics 107 of 107 (the local `run/` and `run-aero/` configs set to true to match a clean checkout).

## Decisions pending (for the owner)
- **An existing config keeps `holdBodies = false` (default taken: leave it).** The setting is in the COMMON config (`config/void_reclaimer-common.toml`), and NeoForge only writes a default into a file that lacks the line, so any install that already ran the mod keeps holding off until the line is changed or `/void_reclaimer debug holdbodies on` is used. A new install gets it on. Rewriting existing files on load would override a player's own choice of off, so it isn't done; say if you want a one-time migration.
