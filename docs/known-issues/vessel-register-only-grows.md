area: Ships and stations (Sable, Aeronautics, the ship layer)

The ship register (`ship/identity/VesselRegister`) never drops a row: a destroyed vessel keeps its number, log and place in the names sent to players, and each unnamed ship with neither Helm nor plate that a Docking Clamp lets go adds an id to `unnamed_before`. An automated dock running for weeks makes the saved file grow, by about 20 bytes a dock. Fix: drop ids no level knows any more (`ShipResume.known`) at a server's start. (review of `hull-lettering`, 2026-12-24)
