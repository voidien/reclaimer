area: CC: Tweaked

A Holo Projector reached through a wired modem is not a display: `display.list()` names only the projectors on the six sides of a computer (CC's `ServerComputer.getPeripheral`, read in `compat/cc/ComputerSides`), since a modem's remote names need the computer's own access, which CC does not hand a Lua API. (display-holo, 2026-12-15)
