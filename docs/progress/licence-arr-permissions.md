## Docs: a LICENSE with the owner's written permissions, in both jars, and a release checklist with the dependencies' licences (2026-12-01)
Answers n1201a-r-licence (the owner's pick: "All Rights Reserved, plus a written yes for addons and modpacks") and n1201a-r-release-list ("Write the checklist and fill in the licence column").
- **LICENSE (new, the repo's root):** All Rights Reserved, copyright 2026 voidien, with the owner's written permissions as given on 2026-11-30:
  - modpacks may include the unchanged jar as released, with a credit and a link, and no charge;
  - addons may depend on the mod, compile against and call `com.voidreclaimer.api` (the `void_reclaimer-api` jar) and be released as their own jars, with none of the mod's own code, art or files;
  - no reuploads, no changed copies or forks, and no reuse of the code, art, models, sounds or text.
- **Both jars carry it:** `build.gradle` adds `LICENSE` to the mod's jar and to the api jar.
- **README.md:** the Licence section points at `LICENSE`, and a new Permissions section says the same in three short lines.
- **docs/toolchain.md, "Before a public release":** a checklist of what the owner must answer before any public upload: Modrinth's AI rule 6.2.2, the mod's own terms, the required mods' licences (two required addons are All Rights Reserved and on CurseForge only), the tests in the jar (split before the first release, n1201a-r-tests-in-jar), where the art came from (left until a release, n1201a-r-art-source), a real version number, and upper version bounds. Under it, a table of every dependency's licence, read on 2026-12-01 from each jar's own `neoforge.mods.toml` (Create's and Aeronautics' from their `LICENSE.md`: code MIT, assets All Rights Reserved). It is a table of its own, so the toolchain table above it is left as it is.
- **Tests:** the build (the jar task changed); no new test. The wording of the terms is the owner's, as answered; nothing here is a choice taken alone.

## Decisions pending (for the owner)
- None.
