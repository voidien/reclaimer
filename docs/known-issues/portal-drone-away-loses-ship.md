area: Remote control and helper drones (`link/`, `helper/`)
status: open
checked: 2026-12-22

A Helper Drone away at work (not aboard) as its ship goes through the Atmospheric Portal loses the ship for good. A ship is a new one, with a new id, on the far side and again after it returns, and only the drones aboard have their links moved to it (`HelperLinks.crossed`), so the drone's link to the ship's chest says the ship is gone (`SHIP_GONE`) even once the ship is back. Its links must be made again by hand. Nothing it holds is lost, and nothing tells the player before the crossing. Found by reading the code (2026-12-22).
