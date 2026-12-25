# Hull Lamp, Light Strip, Nav Light and Alarm Light

A ship light shines while it is switched on, has power and has no redstone signal. Touching lights share their power. A dye colours its face (right-click with one); the light it gives is the same.

- `isLit()`: whether it shines now
- `isOn()`: whether it is switched on; it still needs power and no redstone signal to shine
- `setOn(on)`: switches it on or off: off goes dark at once, on shines within half a second if it has power
- `isHeldByRedstone()`: whether a redstone signal holds it off, which a script can't override; false for an Alarm Light, which a signal lights
- `getColor()`: the dye its face is tinted with, as a name: `white` until it is dyed
- `setColor(name)`: dyes it, with no dye used up: one of the sixteen dye names (`red`, `light_blue`, ...); any other name is an error that lists them; case and spaces round the name do not matter
- `isFlashing()`: whether a Nav Light flashes while it shines; false for the others: an Alarm Light goes round whenever it is lit
- `setFlashing(flashing)`: makes a Nav Light flash or shine steadily, as a wrench does; an error on the others
- `getEnergy()`, `getEnergyCapacity()`: Forge Energy in the buffer, and its size
- `getEnergyUse()`: Forge Energy it uses each tick while it shines
