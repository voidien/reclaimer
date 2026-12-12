## Art: the Metallic and Silicate crystal clusters' tints swapped to match the HUD (2026-12-12, crystal-tints)
The owner's answer to `n1212b-q-crystal-tints` (2026-12-12): "Swap the two clusters' tints to match the HUD". The Metallic cluster was orange and the Silicate one white-grey, while the HUD marks Metallic in white-grey (`dust_kind/metallic` colour 0xB8C2CC) and Silicate in tan (0xD9B38C).

- `textures/block/crystal_metallic.png` and `crystal_silicate.png` swapped (the same placeholder art each, now on the other block); their map colours swapped too (`ModBlocks`: Metallic light grey, Silicate orange); `docs/art/ASSETS.md`'s two rows.
- Unit test `CrystalTintTest`: each cluster's mean texture colour is nearer its own kind's colour than the other's. Fault (the old textures put back by hand, since `tools/fault.py` edits text only): 1 of 1 failed; green again on the swap.
- Not seen in a client: the two clusters' new tints, owed to the stretch's batch look (`asteroid locate` a crystal, or place both).

Known issues: none.
