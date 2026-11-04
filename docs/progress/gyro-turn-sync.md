## The Gyroscope's turn is tested on its way to the client
- `ThrusterGameTests.aGyroscopeTurnsOnlyWhenAskedAndForEnergy` now checks a turning Gyroscope's goggles and that its update tag carries the turn, which only the server knows. The goggles PR tested it only off a ship, where it never turns. Fault-checked.
