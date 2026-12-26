area: Ships and stations (Sable, Aeronautics, the ship layer)
checked: 2026-12-26

The Air Vents of one closed room share one look at it, but in a room that is not closed each vent looks for itself, up to 4,096 blocks each. With 30 vents in one room that costs about 12 ms as the room opens and about 6 ms at each later round (every 200, then 400 ticks); the review's figures, not measured here. A fix would share an open room's look among the vents it met. (`room-air`, 2026-12-26)
