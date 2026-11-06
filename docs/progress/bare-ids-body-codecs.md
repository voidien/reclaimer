## Bare ids in body data read as ours
- **Why:** a rule break the repository review found (extensibility rule 9: ids default to our namespace when bare, `ModCodecs.ID`). A socket's `accepts`, a section's `socket_type` and the `shell_body` component used `ResourceLocation.CODEC`, so a datapack writing `"rotor_arm"` got `minecraft:rotor_arm`, which nothing fits.
- **Done:** all three read with `ModCodecs.ID`. A full id reads as before, and they are written in full as before, so saves and synced data are unchanged.
- **Test:** `BareIdsTest` (unit): a socket's bare `accepts` and a section's bare `socket_type` read as `void_reclaimer:`, and a section writes its id in full.
- **Fault checked:** both codecs back to `ResourceLocation.CODEC`: caught by both tests ("but was: <minecraft:rotor_arm>").
