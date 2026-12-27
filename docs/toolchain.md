# Toolchain and performance mods

Moved from `CLAUDE.md` on 2026-11-06 (the owner's rule on where text goes). `CLAUDE.md` keeps the performance mods' rule and a pointer here; where versions live and the Gradle commands moved here later the same day.

All versions live in `gradle.properties`. `neoforge.mods.toml` is generated from `src/main/templates/` via the `generateModMetadata` task.

**The build stamp (2026-12-01, the owner's answer n1201a-r-build-stamp).** The shown version stays `mod_version` (0.1.0, the jar's name and the mod list), so the jar's manifest also names the commit it was built from: `Implementation-Commit: 0e214ce62`, with `-dirty` when tracked files had changes, or `unknown` when git can't be asked (no git, or a source zip). `build.gradle` reads it with a `ValueSource` (`GitCommitStamp`, running `git describe --always --dirty --exclude=*`) wired lazily into the `jar` task, so the configuration cache keeps no copy and a new commit rebuilds only the jar. At startup the mod logs one INFO line, `Void Reclaimer 0.1.0 (commit 0e214ce62)` (`BuildStamp`, read from the mod file's manifest); a dev run (`runClient`, `runGameTestServer`, which run from the classes folders and have no jar manifest) says `(commit dev)`. A crash report carries the same in its system details, as `Void Reclaimer build: 0.1.0 (commit 0e214ce62)` (`BuildStamp.crashLine`, registered with FML's `CrashReportCallables`; since `crash-report-commit`, 2026-12-03, the owner's idea n1201c-debug-commit), so a bug report names its build without the log. To see a jar's stamp: `unzip -p build/libs/void_reclaimer-0.1.0.jar META-INF/MANIFEST.MF`.

Commands: `./gradlew build` (includes unit tests), `./gradlew runGameTestServer`, `./gradlew runClient`, `./gradlew runData` (writes to `src/generated/resources`). `./gradlew publishToMavenLocal` publishes the api jar and the mod for addons (`docs/design/extension-points.md`, "The api jar").

## Toolchain (verified 2026-10-28)
| Component | Version | Source |
|---|---|---|
| Minecraft | 1.21.1 | |
| NeoForge | 21.1.265 | maven.neoforged.net |
| ModDevGradle | 2.0.148 | maven.neoforged.net |
| Parchment | 1.21.1 / 2024.11.17 | maven.parchmentmc.org |
| GeckoLib | 4.9.3 (`geckolib-neoforge-1.21.1`) | dl.cloudsmith.io/public/geckolib3 |
| JEI | 19.70.0.464 (`jei-1.21.1-*`) | maven.blamejared.com |
| Jade (optional) | 15.10.6+neoforge (`maven.modrinth:jade:15.10.6+neoforge`, range `[15.10,)`; compiled against and in dev runs, never bundled: CC BY-NC-SA) | api.modrinth.com/maven |
| Jade Sable Compat (dev run only) | 1.3.0 (`maven.modrinth:jade-sable-compat:1.3.0`; MIT; Jade sees blocks on a Sable vessel; never a dependency, n1119v-jade-sable-dev) | api.modrinth.com/maven |
| CC: Tweaked (optional) | 1.120.2 (`cc.tweaked:cc-tweaked-1.21.1-*`, range `[1.120.2,)`; compiled against its core, common and forge APIs only, the full mod in dev runs and GameTests so peripherals can be tested; all CC code is in `compat/cc`, touched only when `computercraft` is loaded) | maven.squiddev.cc |
| Create (required) | 6.0.10 (`maven.modrinth:create:6.0.10+mc1.21.1`, range `[6.0.10,6.1)`) | api.modrinth.com/maven; bundles Flywheel 1.0.x, Ponder, Registrate |
| Create Aeronautics (required) | 1.3.2 (`maven.modrinth:create-aeronautics:1.3.2+mc1.21.1`, range `[1.3.2,1.4)`, mod id `aeronautics`) | api.modrinth.com/maven; jar-in-jar bundle of aeronautics, simulated, offroad; needs Create and Veil |
| Sable (required) | 2.0.6 (`maven.modrinth:sable:2.0.6+mc1.21.1`, range `[2.0.6,2.1)`; a machine may run its own jar, below) | api.modrinth.com/maven |
| Create Crafts & Additions (required) | 1.7.2 (`maven.modrinth:createaddition:neoforge-1.21.1-1.7.2`, mod id `createaddition`) | api.modrinth.com/maven |
| Create Propulsion: Simulated (required) | 1.1.5 (`maven.modrinth:create-propulsion-simulated:1.1.5`, range `[1.1.5,1.2)`, mod id `createpropulsion`; MIT, compiled against since 2026-11-16 for the i100 hold test, whose GameTest drives its thrusters as its CC peripheral does) | api.modrinth.com/maven |
| Create: The Factory Must Grow (required) | 1.2.0 (`maven.modrinth:create-tfmg:uDi14nbt`, pinned by version id, mod id `tfmg`) | api.modrinth.com/maven |
| Create: Advanced Electricity / Technology Addon (required) | 1.21.1 1.1.1 (`curse.maven:create-advanced-electricity-addon-1743391:10082156`, mod id `light_bulb_addon_create_crafts_and__addions`) | cursemaven.com (CurseForge only) |
| Create: Advanced Computer Technic (required) | 1.21.1 1.0.5 (`curse.maven:create-advanced-computer-technic-1759784:10082182`, mod id `advanced_computer_technic`; All Rights Reserved) | cursemaven.com (CurseForge only) |
| Gradle wrapper | 9.2.1 | matches official NeoForge 1.21.1 MDK |
| Sodium (client dev run only, unpacked) | mc1.21.1-0.8.13-neoforge | api.modrinth.com/maven |
| ModernFix (dev run only) | 5.27.27+mc1.21.1 | api.modrinth.com/maven |
| FerriteCore (dev run only) | 7.0.3-neoforge | api.modrinth.com/maven |
| ImmediatelyFast (dev run only) | 1.6.15+1.21.1-neoforge | api.modrinth.com/maven |

## Performance-mod compatibility
The mod must work alongside **Sodium, ModernFix, FerriteCore, and ImmediatelyFast**. They are `localRuntime` dependencies, so `./gradlew runClient` always launches with them. They are never declared in `neoforge.mods.toml` and never published. **Sodium is unpacked for the client run** (the owner's answer `n1210n-q-dev-sodium`, 2026-12-10): its Modrinth jar is a `LIBRARY` launch service (`sodium_service`) that nests the real mod and four Forgified Fabric API jars in `META-INF/jarjar/`, and on a dev classpath FML's `JarSelector` ("Attempted to select a dependency jar for JarJar which was passed in as source: sodium") kept the outer jar and dropped the nested mod, so no dev run before then ran Sodium. `build.gradle` ("Sodium in dev runs") resolves the wrapper in its own `sodiumWrapper` configuration; `unpackSodium` unpacks the nested jars into `build/sodium-dev/nested`, and `sodiumModJar` joins the mod with the wrapper's own classes (its mixins call the launch checks and workarounds there) but not its mod locator. Only `runClient` gets them, on its own classpath (`sodiumDev`), so the server, GameTest and data runs carry no Sodium. `/vrclient framecost` names Sodium among the loaded mods; were it missing again, it says "not loaded: sodium". `-PnoSodium` (`VR_NO_SODIUM=1 quick.sh start`) leaves it out for an A/B; time such an A/B on the GPU (`VR_GPU=1`), since under llvmpipe Sodium's extra raster work slows the render thread's own code (2026-12-10: the black holes' stage read up to 29% slower with Sodium there, 3 to 6% on the GPU, within the run-to-run drift). A new Sodium version: check that its jar still nests the same way (`unzip -l`, `META-INF/jarjar/metadata.json`). Iris is intentionally not supported or tested. Rules:
- **Sodium:** never mixin into or replace chunk/level rendering. Custom skies go through `DimensionSpecialEffects` / NeoForge render events. World content (asteroids, stations) is ordinary blocks and block entities. Biome changes resend chunks with the normal packets so Sodium rebuilds them. A slanting quad's packed normal is rounded towards nought (`WindowSides.packed`): one whose squared length is about 1.008 or more is drawn black in full light. A quad with corners outside its own block takes flat light (`DomeModel`), or it comes out too dark. **A slanting quad our code makes keeps a normal no longer than 1** (`WindowSides.packed`): Sodium weighs its light by the squares of the three parts and keeps the outcome in one byte, so one a hair too long is drawn black. `tools/face_light.sh` shows it with no client; a new kind of drawn shape goes into `FaceLightTest.shapes`.
- **Sable's sky light number (hatch-sky-light, 2026-12-25):** Sable adds `SableSkyLightScale` to the shaders of the chunk render types (`RenderType.solid()`, `cutout()`, ...) and sets it only while it draws ships, so until the first ship it was 0 and a renderer of ours that draws with one of them had no sky light. `client/render/ShipSkyLight` sets it to 1 at each frame's start: a new renderer may use those render types.
- **ImmediatelyFast:** draw all HUD and screens through `GuiGraphics` and NeoForge GUI layers (`RegisterGuiLayersEvent`). No raw `Tesselator` drawing in the HUD, and restore any render state you change.
  The kit 3 restyle of vanilla's container screens (`docs/design/ui.md`, "Vanilla screens in kit 3") draws only through `GuiGraphics`, inside vanilla's own `renderBg`, and its screens are looked at with ImmediatelyFast loaded, as every dev run has it.
- **Mixins:** every mixin of ours keeps `defaultRequire` 1 (`void_reclaimer.mixins.json`), the kit 3 screen mixins included (row `n1203i-da-vkit-require`): a hook that no longer applies fails at launch rather than leaving a half-styled screen.
- **ModernFix:** don't cache baked models or resources at startup outside the normal reload listeners. Don't depend on class-loading or registry-event order beyond what NeoForge guarantees.
- **FerriteCore:** treat `BlockState`s, their property maps, and baked model quads as immutable and shared.
- Every phase's in-game test checklist is run with these four mods loaded.

## Before a public release (checklist; the owner's answer n1201a-r-release-list, 2026-12-01)
Nothing is released yet: the maven is on the owner's private network. Each item below is the owner's to answer before any public upload; the list keeps them in one place instead of in memory notes and old audits. Tick one off by writing its answer here.
- **Modrinth's AI rule.** Modrinth's content rules (section 6, from 2026-08-13) ask AI-assisted projects to say so, and rule 6.2.2 says a project "primarily a product of AI output" may not be published publicly. Decide where the mod is published, and how this project meets that host's rules.
- **The mod's own licence.** `LICENSE` (All Rights Reserved, with a written yes for modpacks and addons; the owner, 2026-11-30) goes in the mod's jar and the api jar. Check the terms still say what the owner wants before the first upload.
- **A machine's own Sable (the owner, 2026-12-17, after the Sable A/B rounds):** `sable_jar=/path/to.jar` in `~/.gradle/gradle.properties` (never in the repo) makes `runClient`, `runServer`, `runGameTestServer` and `runData` load that jar in place of Modrinth's Sable, and `tools/pack/cf_pack.py build` and `server` carry it in the play-test pack (in `overrides/mods/`, Sable left out of the manifest, a row in `modlist.html` naming it a patched build under PolyForm Shield; the jar must say `modId="sable"` and carry its `LICENSE`). Compiling, the unit tests and CI stay on Modrinth's 2.0.6. Opt out once with `-Psable_jar=` (Gradle) or `--stock-sable` (the pack). The Omen names the owner's patched 2.0.7 build (S-05, S-06, S-07; `~/Projects/reclaimer-audit/sable-ab-1217/jars/MANIFEST.md`), so its runs and its packs are on 2.0.7 while CI and a stock pack are on 2.0.6.
- **The required mods' licences** (the table below). Two required addons are All Rights Reserved and published on CurseForge only: a modpack on another host may not be allowed to carry them, so players may have to fetch them by hand. Sable and Sodium are under PolyForm Shield, which allows depending on them.
- **The tests in the jar.** The jar carries every GameTest, the test datapack and the test hooks (about a third of it). The owner's answer (n1201a-r-tests-in-jar): split them out before the first public release.
- **Where the art came from.** Art drop 2 (the logo, three GUI kits and fifteen models) is recorded only as "sent as files in chat", and whether Retro Diffusion's terms allow its art in a published mod is unchecked. The owner's answer (n1201a-r-art-source): leave it until a release, so it is answered here.
- **Version numbers.** `mod_version` has been 0.1.0 since the start; a release needs a real number (the build-stamp answer, n1201a-r-build-stamp, puts the commit in the jar and the startup log, not in the shown version).
- **Upper version bounds.** Every mod our required hooks patch should have an upper bound in `gradle.properties` (Create Propulsion had none until the owner's answer n1201a-r-propulsion-range; a unit test checks it once that PR lands).

### The dependencies' licences (from each jar's own `neoforge.mods.toml` or `LICENSE.md`, read 2026-12-01)
| Mod | Needed | Licence |
|---|---|---|
| NeoForge | required | LGPL v2.1 |
| GeckoLib | required | MIT |
| JEI | optional | MIT |
| Create | required | code MIT, assets All Rights Reserved |
| Create Aeronautics (with Simulated and Offroad) | required | code MIT, assets All Rights Reserved |
| Sable | required | PolyForm Shield 1.0.0 |
| Create Crafts & Additions | required | MIT |
| Create Propulsion: Simulated | required | MIT |
| Create: The Factory Must Grow | required | MIT |
| Create: Advanced Electricity / Technology Addon | required | All Rights Reserved (CurseForge only) |
| Create: Advanced Computer Technic | required | All Rights Reserved (CurseForge only) |
| CC: Tweaked | optional | ComputerCraft Public License |
| Jade | optional | CC BY-NC-SA 4.0 |
| Jade Sable Compat | dev runs only | MIT |
| Sodium | dev runs only (supported) | PolyForm Shield 1.0.0 |
| ModernFix | dev runs only (supported) | LGPL 3.0 |
| FerriteCore | dev runs only (supported) | MIT |
| ImmediatelyFast | dev runs only (supported) | LGPL 3.0 or later |
