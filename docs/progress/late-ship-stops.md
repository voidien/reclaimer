## 2026-12-24: a ship stays there for those who came through the portal on it (`late-ship-stops`)
- **Fixed, an old fault:** after a crossing, by portal, death or any other way to another level, a player could lose a ship near them: not drawn, and its deck let them fall through, until they left the game and came back. The pilot lost it too.
- Why: Sable tells a client to forget a ship by its plot's number alone, and told one who had left the level on its next tick. By then the client was in the new level, where that number could be another ship's. It happened when the ship that arrived was given the same plot number as one near the gate it had left, so it came and went with which ships were parked there.
- Now a player who changes level is taken off the old level's ships' lists at once (`ship/ShipsLeftBehind`, by Sable's own public list), so nothing is sent. Their client forgets those ships by itself.
- Found in the two-player run with two real clients: both logs named only two of the three plots near the gate as unknown, and the third was the arriving ship's.
- Tests: `ShipsLeftBehindGameTests` (a player who goes through, with one ship removed in the same tick and one left, beside one who stays and one who dies and comes back in the same level, who keeps the ships; and one who dies on Earth and comes back in deep space); seen to fail with `tools/fault.py` (3 faults).
CLIENT
