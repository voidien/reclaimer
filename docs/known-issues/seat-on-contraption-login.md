area: Ships and stations (Sable, Aeronautics, the ship layer)
checked: 2026-12-23
reachable: yes

**Quitting on a moving contraption aboard a ship:** a player who logs out in a seat that a running Create bearing or piston carries, on a vessel, is saved with the whole contraption as their vehicle, at its place in the vessel's plot. `ship/SeatBack` leaves that save alone: it only takes off a plain Create seat, and taking a contraption off would lose its blocks. So the login still puts the player out in the plots, as a plain seat did before `seat-back-at-login`. Read in the code, not tried in a game. A fix would let the contraption load and then move the player's chunks and client to it, as SeatBack does for the seat. (`seat-back-at-login`, 2026-12-23) (`seat-on-contraption-login`, 2026-12-23)
