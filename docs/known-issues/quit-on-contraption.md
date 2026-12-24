area: Ships and stations (Sable, Aeronautics, the ship layer)
checked: 2026-12-24
reachable: yes

**A crash just after quitting on a contraption or in a cart aboard:** a chunk's save leaves out a vehicle with one player on it, since that goes in the player's file. A player who logs out on one aboard gets off it and is saved without it (`ship/SeatBack.onLogout`), so until the ship is next written (up to 30 seconds, `ShipWrites.ROLL`), the ship's last save has no such contraption or cart, and a crash in that time loses it with its blocks or cargo. A normal stop writes the ship. A fix: have the logout ask for the ship's write at once (`link/ShipWrites`). Read in the code, not reproduced. (`quit-on-contraption`, 2026-12-24)
