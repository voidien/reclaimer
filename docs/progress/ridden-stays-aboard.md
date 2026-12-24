## 2026-12-24: a crash while someone rides a minecart aboard (`ridden-stays-aboard`)
- A minecart a player rides aboard a ship is now written with the ship at every save, and never into the player's own file. After a crash it is still aboard with what it carries, once, and the player comes back beside it, wherever the ship is by then. Before, it went into the player's file, and the login lost it or made it far out in space. The same holds for a mob in a seat with a player on it.
- A contraption a bearing or piston moves was already written with the ship, as Create sees to that itself; its rider's place aboard is now in their file at every save too.
- A ship that unloads under riders leaves them in the world, on nothing, where they were. Before, one on a contraption, or two on one cart, went with it.
- A save from before this reads as it did. Nothing new is stored: the player's file keeps `void_reclaimer:rode_aboard`, as a logout has written it since `quit-on-contraption`.
- Closes the known issue `seat-on-contraption-login`.
- Tests: the crash pair `whatIsRiddenAboardOutlivesACrash` (one rider on a bearing's seat, one in a minecart), `aVesselThatUnloadsLeavesItsRidersInTheWorld`, `aSeatAboardWithARiddenPigInItStaysWithTheVessel`, and the two logout tests of `HeldLoginGameTests`.
- Seen to fail: 5 of 5 faults (`tools/fault.py`).
- Reviewer: one must-fix (a ship that unloads low down set its rider at the height of its plot) and three smaller ones, all taken.
- Not seen in a client: the crash and the login after it with a real client.
