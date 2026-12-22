area: Ships and stations (Sable, Aeronautics, the ship layer)
checked: 2026-12-22

A rope connector whose rope's other end was broken while its own hull was not loaded keeps the rope's id, so a jump of its vessel is refused as tied (`JoinedHulls.endsElsewhere`, `JumpRefusal.TIED`) until the connector is broken and placed again. It can't be told from a rope whose other end is on a hull that is not loaded: the connector keeps the id alone. Found by reading the code, not reproduced (`jump-moves-chain`, 2026-12-22). (`jump-tied-by-lost-rope-end`, 2026-12-22)
