## Goggles on the ship machines
- With goggles on, or in Jade, the Ion and RCS Thrusters, the Gyroscope, the Chemical Thruster and the Bio Engine say whether they are firing (and at what throttle) or turning the ship, or why not: no power, no fuel, a shaft too slow, switched off in the settings, or, for a Bio Engine, not on Earth. Then their power or fuel.
- A Helm's throttle and a Gyroscope's turn are the server's alone, so each sends its lines' state when they change: once a second for the block entities that aren't kinetic, twice a second at most for the Chemical Thruster.
- `GogglesGameTests.theGogglesReadTheShipMachines`, off a ship. The Gyroscope's turn is only sent on a ship, which this test doesn't build.
- Checked in the client: an RCS Thruster read "No power", then "Firing at 100% throttle" on a redstone block and a creative energy block; a Bio Engine in deep space read "It only fires on Earth".
