area: Ships and stations (Sable, Aeronautics, the ship layer)
status: open
checked: 2026-12-21

A ship through the Atmospheric Portal takes its players along (`ShipPortalTravel.crewOf` asks only the level's players), not a shell parked on its deck, nor a Helper Drone or a wreck aboard: they stay where the ship was, in the level it left, and no line says so. A drone linked to the ship's own chests has then lost its ship, and a parked shell is out of its own ship's Uplink. Found by reading the code, not seen in a game. Glue, item frames, armor stands and carts do cross (`portal-hung-entities`). Taking shells and drones across touches their saved rows and links (`link/`, `helper/DroneIndex`), so what should happen is the owner's to say: row n1221k-q-portal-shells-drones. (2026-12-21)
