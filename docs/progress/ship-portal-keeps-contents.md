## Ships through the portal keep what they hold: done
- Found in the first real-client crossing: a ship came out with no fuel, no charge and empty chests. The copy of each block entity never loaded, because the saved data had no id for `BlockEntity.loadStatic` to read, and every one was skipped with a line in the log. The arriving block now loads the data itself, as `/clone` does.
- A ship with something docked stays behind and the crew is told to release it. A clamp keeps its visitor's blocks by where they lie in the ship's plot, which means nothing on the far side, and could have pulled a piece off an unrelated ship.
- A ship does keep its speed. It looks stopped on Earth because the gate stands on the ground: gravity sets it down within a second or so, and it stops there.
- **Tests:** the crossing test carries a chest of diamonds and reads the speed as the ship comes out; `aShipWithSomethingDockedStaysBehind`. Fault-checked.
- **Seen in a client:** a seated Drone through the gate and back on the `ship` scene: fuel and charge kept both ways, the motor and engine still joined, the pilot seated throughout.
