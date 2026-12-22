area: Ships and stations (Sable, Aeronautics, the ship layer)
checked: 2026-12-22

The orbit catch-up (`ship/motion/ShipCatchUp`) moves one hull. It leaves a hull that touches another where it woke, but one joined by a rope or a spring more than a block off touches nothing, so it is moved alone and the joint is stretched over the way it was moved. Found by reading the code, not reproduced (`jump-moves-chain`, 2026-12-22). `ship/jump/JoinedHulls` finds and moves such a chain whole. (`catchup-leaves-roped-hulls`, 2026-12-22)
