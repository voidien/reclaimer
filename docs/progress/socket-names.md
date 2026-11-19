## 2026-11-19: the Shuttle's and Titan's socket types have names
Seen in the body-name-cut look: over the Titan Sensor Array, its tooltip's second line read "socket.void_reclaimer.titan_sensor_array section · Tier 4 · Mass 1.50". The lang file named the 25 socket types of the Drone, Mech and Frigate, and none of the 16 the Shuttle and Titan added, so every Shuttle and Titan section's tooltip showed its raw key.

- `datagen/ModLangProvider`: names for the eight Shuttle socket types ("Shuttle nose", "Shuttle windshield" and so on) and the eight Titan ones ("Titan saucer" to "Titan sensor array"), in the same sentence case as "Frigate keel". The tooltip now reads "Titan sensor array section · Tier 4 · Mass 1.50".
- `body/part/SectionItem`: a socket type with no lang line (a datapack's own) reads as its path in words ("titan sensor array") rather than the raw key, as the black hole kinds and holo modes already do.
- `SocketNamesTest` (new): every socket type a built-in chassis takes (the generated chassis files) has a `socket.void_reclaimer.*` name. `TranslationKeysTest` can't see these keys, as they are built from the id.
- `docs/design/extension-points.md` (fixed sets, `ModuleKind`): where a socket type's name comes from.

Not seen in a client: the lang lines are checked by the test, and the tooltip line is the one seen raw in the body-name-cut look.
