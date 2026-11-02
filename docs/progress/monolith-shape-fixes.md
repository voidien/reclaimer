## Data Monolith: what the T14's review found
- A typo in a pack's shape would have raised a Monolith for free: an unknown block reads as air, so every empty cell counted as filled. It now reads as Monolith Stone.
- `Monoliths.left` no longer loads a chunk to look at a cell, which matters only for a shape wider than the built-in one.
- **Decided:** a raised Monolith stays raised even if its stones are mined away, as the T14 advised.
