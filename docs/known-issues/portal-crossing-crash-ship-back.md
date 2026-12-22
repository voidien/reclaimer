area: Ships and stations (Sable, Aeronautics, the ship layer)
status: open
checked: 2026-12-22

A crash after a ship's crossing of the Atmospheric Portal, before the levels are next saved (up to about 5 minutes with vanilla's autosave), leaves the ship back in the level it left (Sable saves it with the level), while its parked bodies and Helper Drones are on the far side, since their owner's file is written at once: each is there once, with all it holds, but the ship is not. A crew member whose own file was saved is in the same place. Nothing is lost or doubled; the bodies must be fetched. Saving both levels at every crossing would cure it at the price of a pause. Found by reading the code (2026-12-22).
