area: Earth (`earth/`, `terraform/`)
status: open
checked: 2026-12-21

A Mech that leaves the game in mid-air over Ruined Earth with its thrusters engaged comes back with them off and falls: the engaged state lives only in the client's flight input (`FLIGHT_INPUT`, not saved, not synced), so a rejoin starts it walking. Seen in the first-fall client look of 2026-12-21: a Mech left hovering at 300 rejoined at 260, still falling, and died on the ground before anything was pressed. Holding Space engages them again, as on any arrival after the first; nothing tells a rejoining body so. A fix would engage them on login for a walker in gravity off the ground, as the first arrival now does (`EngageThrustersPayload`), which is a gameplay rule for the owner to decide.
