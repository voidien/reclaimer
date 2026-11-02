## One way to find a ship's Helm: done
- Crossing a portal and docking each had their own search for the Helm nearest a place. The portal now uses `Ships.helmNearest` too, which reads the plot's block entities and does not walk every block of the ship.
- A Helm more than 8 chunks from the plot's centre is now out of the search, as it already was for docking and thrusters: its pilot still crosses, standing where the seat was, not seated.
- **Tests:** the Aeronautics suite's portal tests.
