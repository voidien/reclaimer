# Crew Station

Type `void_reclaimer:crew_station`. Read-only: a computer gives the controls with the Helm's `giveControls(name)`.

- `getSitter()`: the name of whoever sits here, or nil
- `isFlying()`: whether they have the vessel's controls
- `hasHelm()`: whether the station works with a Helm: the nearest of its own vessel. With none it is a seat and nothing more
