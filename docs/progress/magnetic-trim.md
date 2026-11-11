## Mag Boots: no trapdoors, Hull Door or Scaffold in the magnetic list (2026-11-11)
The owner's answer on the running decisions page (`b-magnetic`, 2026-11-11): "Take out trapdoors, the Hull Door and our Scaffold".

- `#void_reclaimer:magnetic` (`ModBlockTagsProvider`) no longer holds the iron trapdoor, Create's trapdoors (`framed_glass_trapdoor`, `train_trapdoor`), our Hull Door or our Scaffold. Our hatches stay: the answer named trapdoors, and the page listed hatches apart.
- GameTest `bootsHoldToMagneticBlocksAndLetGoByTheRules` reads the four; fault-checked by putting the iron trapdoor back in the generated tag.
- `docs/design/extension-points.md` says so.
