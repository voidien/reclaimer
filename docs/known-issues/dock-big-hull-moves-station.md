area: Ships and stations (Sable, Aeronautics, the ship layer)
checked: 2026-12-26
reachable: unchecked

**A small station that docks and lets go a big hull stands some blocks off afterwards.** Seen in a GameTest on 2026-12-26, with and without that day's re-dock fix, not in play: a station of 3 blocks with one clamp docked a hull of 380 blocks and let it go. It then stood 6.4 blocks off along x (about 3.5 from the dock, 2.9 from the release), the hull too, by 3.5; along z both were right. So the clamp found no visitor when it looked again (NO_VISITOR). The cause is not found. A guess: the test stands at x 1,960,400, where a float has steps of an eighth of a block, and a dock moves the station's middle a little with each block laid down; z is 3,000 there, where the steps are fine. The same dock near x 0 would tell: if it stays put there, only far-out ships are touched. (`dock-big-hull-moves-station`, 2026-12-26)
