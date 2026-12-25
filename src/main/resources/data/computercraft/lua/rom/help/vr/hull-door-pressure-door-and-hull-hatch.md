# Hull Door, Pressure Door and Hull Hatch

A plain block (a Pressure Door is a Hull Door by another look, and its type is `void_reclaimer:hull_door` too), found through the peripheral capability; a door answers from either half. A script moves it as a hand would, but never against a redstone signal that holds it.

- `isOpen()`: whether it is open
- `open()`, `close()`: opens or shuts it; false if it was so already or redstone holds it
- `toggle()`: opens it if shut, shuts it if open; false if redstone holds it
- `isPowered()`: whether a redstone signal holds it open, which a script can't override
