area: Ships and stations (Sable, Aeronautics, the ship layer)
checked: 2026-12-24
reachable: yes

**A crash while a player rides a moving contraption or a minecart aboard a ship:** vanilla writes a vehicle with one player on it into the player's own file, not the chunk's, at each autosave and each write of the ships. After a crash the login makes it again in the ship's plot, millions of blocks out, or, for a player Sable tracks to the ship, takes it out of the file unread, and its blocks or cargo are lost. A logout and a server's stop are safe since `quit-on-contraption` (2026-12-24): the rider gets off first. A save made while riding before that reads as it did. A fix would put the vehicle back in the plot, without its rider, before `PlayerList.load` reads the file. Read in the code, not tried in a game. (`seat-back-at-login`, 2026-12-23) (`seat-on-contraption-login`, 2026-12-23)
