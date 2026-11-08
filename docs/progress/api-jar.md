## Addon workshop Phase 2: the api jar: done
- `./gradlew apiJar` and `apiSourcesJar` build `void_reclaimer-<version>-api.jar` (and its sources) from `com.voidreclaimer.api` alone: 138 entries. `publishToMavenLocal` publishes it as `com.voidreclaimer:void_reclaimer-api` and the mod as `com.voidreclaimer:void_reclaimer`, artifacts only. Checked: both in `~/.m2`.
- A composite build reaches the api jar by the capability `com.voidreclaimer:void_reclaimer-api` (the `apiJarElements` variant). The addon workshop (`voidien/reclaimer-workshop`, Phase 3) uses it.
- The forge's Maven (`/api/packages/voidien/maven`) is set up only when `forgeMavenToken` is in `~/.gradle/gradle.properties`.
- `ApiReachesTest` (unit) keeps the classes of ours outside `api` that the api package names to the list in `docs/design/extension-points.md`, "The api jar". Fault-checked: dropping `dust.DustData` from the list fails it.

### Known issues
- The api leaks four internal types through signatures: `BodyData` and `BodyStats` (`BodyChangedEvent`, `BodyStatsEvent`), `DustData` (`MilestoneContext`) and `OnlineSystems.Kind` (`SystemOnlineEvent`). An addon that calls those methods against the api jar alone fails to compile until each gets an api type in front.

## Decisions pending (for the owner)
- **A forge token for publishing the api jar (2026-11-07).** The token in `~/.git-credentials` lacks `write:package`, so `./gradlew publish` to the forge's Maven isn't set up, and only mavenLocal is used. Default: mavenLocal only. To turn it on, make a Forgejo token with `write:package` and `read:package` and put `forgeMavenToken=<token>` in `~/.gradle/gradle.properties`. The forge account's visibility is "public", but the instance requires sign-in and is reachable only on the tailnet, so packages stay private in practice.

## Ideas for the owner
- **Put api types in front of the four leaked ones (2026-11-07).** For example, a `BodyView` interface in `api.body` that `BodyData` implements, used by `BodyChangedEvent`/`BodyStatsEvent`, and likewise for `DustData` and `OnlineSystems.Kind`. Then an addon can handle every api event against the api jar alone. Why: those events are the ones an addon most wants. It's a small refactor, but it touches gameplay classes, so it waits for your yes.
