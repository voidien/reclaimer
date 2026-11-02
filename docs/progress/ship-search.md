## The search for a ship's block entities has no limit
- `Ships.blocksOf` stopped 8 chunks from the plot's centre, so on a very long ship a Helm out there lost its seat at a portal and a thruster went dark. It now walks the ship's own loaded chunks, as `StationAssembly.blocksOf` does, as the owner chose. Thrusters, docking and Helm seats all go through it.
