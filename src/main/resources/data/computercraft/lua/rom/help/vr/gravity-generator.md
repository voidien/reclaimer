# Gravity Generator

Its field is on while it is switched on, has power and no redstone signal switches it off. A script sets what a wrench and a sneak-click set, and the strength, which only a script sets, and works its own switch.

- `isOnline()`: whether its field is on
- `isPowered()`: whether a redstone signal switches it off, which a script can't override
- `isOn()`: whether its own switch is on; a switched-on generator still needs power and no redstone signal to run
- `setOn(on)`: switches it on or off (saved; a generator from before the switch is on) and returns the switch's state, as the other setters return what they set. Off goes dark at once, uses no FE (its buffer still fills) and takes its field down; on runs from its next tick with power and no signal. A redstone signal still overrides it
- `getMode()`, `setMode(mode)`: `"point"` (toward itself) or `"plane"` (onto the face it stands on); an unknown mode is an error
- `getRadius()`, `setRadius(blocks)`: the field's radius, kept to 1 up to `getMaxRadius()`; the setter returns what it set
- `getMaxRadius()`: the largest radius this world allows (config `shipBlocks.gravityMaxRadius`)
- `getShape()`, `setShape(shape)`: `"sphere"` or `"box"`; an unknown shape is an error. A box is a plane field's: in point mode the field is a sphere whatever is set
- `getBox()`, `setBox(width, height, depth)`: the box's sides in blocks, as a table with `width`, `height` and `depth`: width and depth across the face it stands on and centred on it, height out of that face. Each is kept to 1 up to `getMaxRadius()`; the setter returns what it set. A box costs power by its width times its depth
- `getStrength()`, `setStrength(share)`: the pull, from -1 to 1 of normal gravity; the setter returns what it set. A negative field pushes: away from the face it stands on in plane mode, so things settle on the far surface, and away from its middle in point mode. A weaker field, either way, uses less power
- `getEnergy()`, `getEnergyCapacity()`: Forge Energy in the buffer, and its size
- `getEnergyUse()`: Forge Energy it uses each tick it runs, for its field as set now
