area: Ships and stations (Sable, Aeronautics, the ship layer)
status: open
checked: 2026-12-21

A jump moves one hull. A hull joined to it by one of Simulated's own blocks (what a swivel bearing turns, a rope, a spring, a docking connector) is not moved with it, and `Jumps.joined`, which refuses a jump, knows only our clamps, tugs and Repair Bays. Found by reading the code, not reproduced: the joint is then stretched over the whole distance. Refusing would stop a ship with a swivel turret from ever jumping, and moving the whole chain is a rule of its own, so which one is the owner's call (`portal-joined-parts`, 2026-12-21).
