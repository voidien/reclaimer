# Suit Rack

Type `void_reclaimer:suit_rack`, on the rack's lower half. Read-only: a hand changes the set, on the body of whoever clicks, or a turtle, for the player who placed it ("The suit API", next).

- `getSet()`: the modules on the rack, a list of `{ name, displayName, socket }`, where `socket` is the part of the body it was worn on; an empty list for none

## The suit API (turtles only)
Every turtle has a global `suit`; no other computer has it. A turtle beside a Suit Rack changes the set on it for the one worn by the player who placed the turtle, as their own empty hand would. They must be right in front of the rack and still: one who only flies past keeps what they wear. It never changes what anyone else wears. Each takes the turtle's turn and gives `true`, or `false` and why: no Suit Rack there, the player who placed the turtle does not stand before it, nothing to hang up, or nothing on it fits.

- `suit.swap()`: on the rack right in front of the turtle, either half
- `suit.swapUp()`: on the rack above it
- `suit.swapDown()`: on the rack below it
