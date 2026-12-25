# Strapped Fuel Tank

Read-only. Pieces in a row are one tank, and any of them answers for all of it. CC's own fluid functions (`tanks`, `pushFluid`, `pullFluid`) work on it too.

- `getTank()`: `{ name, amount, capacity }` in millibuckets; an empty tank's name is `minecraft:empty`
- `getFilled()`: how full it is, 0 to 1
- `getPieces()`: how many blocks the tank is made of
