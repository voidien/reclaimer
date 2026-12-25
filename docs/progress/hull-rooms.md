## 2026-12-24: a bunk, a crew locker, a galley counter and a medicine cabinet for the rooms of a ship or station (`hull-rooms`)
The eighth step of the owner's "more building blocks for ships and stations": the last family of the row n1224k-next ("Station rooms"); looks only, and off `main` until the owner's Keep.
- **Bunk** (`hull/BunkBlock`): half a bed. The first one set down is a head with a pillow and a reading lamp; one to its right is its foot, and the next is a head again, so a row is a row of beds. Nobody sleeps in it.
- **Crew Locker** and **Galley Counter** (`hull/FloorPieceBlock`): their backs to a wall and their fronts to whoever sets them down. **Medicine Cabinet** (`hull/FacePieceBlock`): for any face, a green cross on one door and bottles behind glass in the other. None of them holds or cooks anything, as their texts say.
- From the Replicator at First Structure and by crafting; prices and weights are first guesses (rows for the owner).
- Tests: `HullDetailGameTests.bunksPairIntoBeds`, `aRoomsPieceFacesWhoSetItDown`, and the cabinet in `fittingsGoOnAnyFace`. FAULTS PENDING
Client look: PENDING
