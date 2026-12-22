area: Remote control and helper drones (`link/`, `helper/`)
reachable: yes

**Each climb adds a gone row to the shell list:** a climb into a parked body (`link/Climbs`) marks the row of the body entered as gone and gives the body left a new id and a new row, as a dock does (`Docks`). The gone row has to stay until every chunk save that may still hold the old body is past, or a copy a crash left could be climbed into with its items a second time (`Links.stale`, `Links.replaced`), and nothing tells us when that is. So a player who swaps often has a player file that grows by a short row a climb. Nothing is lost. A fix would take a gone row off once its chunk has been saved without the body. The picker's numbers went up with each climb too, until `climb-keeps-number`. (`climb-in`, 2026-12-22)
