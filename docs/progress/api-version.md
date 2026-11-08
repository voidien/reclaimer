## Addon workshop Phase 2: `API_VERSION` (2026-11-07)
- `com.voidreclaimer.api.VoidReclaimerApi`: `API_VERSION = 1` and `apiVersion()`. The constant is inlined into an addon at compile time; the method reads the running game's value. It goes up by one with any change that could break an addon built against the last api, and additions leave it alone (`docs/design/extension-points.md`, "The api jar").
- `ApiVersionTest` (unit) keeps the number in that doc equal to the constant. Fault-checked: with `API_VERSION = 2` it fails.
- This was the last missing item of the workshop prompt's Phase 2.
