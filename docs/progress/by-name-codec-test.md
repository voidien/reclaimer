## Tests: no codec of ours reads our own registry with `byNameCodec()` (idea i126, 2026-11-12)

The owner's yes to idea i126. `byNameCodec()` reads a bare id as `minecraft:`, which is how the milestone criterion type broke;
`ModCodecs.byName` reads it as ours. `ByNameCodecTest` (in `fastTest`) reads every file under `src/main/java` and fails on a
`byNameCodec()` whose registry is not one of vanilla's (`BuiltInRegistries.`). Today's three uses are all vanilla's item and block
registries, where `minecraft:` is right.

A cast or a call's result before `.byNameCodec()` counts too, as it cannot be shown to be vanilla's.

Test only. Fault check, caught: `TerraformProfile`'s block codec reading the block registry through a cast; the test named the file.
