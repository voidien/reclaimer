## Tests: no new `@Redirect` in our mixins unless listed (2026-12-10, `no-new-redirects`)
- `NoNewRedirectsTest` reads every `@Redirect` in `src/main/java` (also written fully qualified) and fails on one whose `Class#handler` is not on its allow list. Two mods redirecting the same call clash and the game stops at start; `@WrapOperation` or an inject chains instead. A listed redirect that is gone fails too, so the list only shrinks. A source check, in `fastTest`.
- Today's eight are listed, one line why each: six are GameTest-server or warm-server only (`GameTestStopMixin` x2, `GameTestHoldersMixin` x2, `GameTestServerMixin`, `GameTestWarmMixin`), two patch the Create advanced-electricity addon's storm client (`StormInSpaceMixin`, `StormSoundInSpaceMixin`).
- Fault check (`tools/fault.py "unit *NoNewRedirectsTest"`), 3 of 3 caught: a listed handler renamed, a listed one gone, and a new one written as `@org.spongepowered...Redirect` (the first run of that fault found the qualified form missed; the pattern now reads it).
- Closes: n1201c-no-new-redirects
- Not seen in a client: a unit test only.

## Decisions pending (for the owner)
- (Decided alone: tests.) The two storm redirects stay listed rather than moved to `@WrapOperation` in this PR: the test only guards; moving them is a gameplay-path change for its own PR.
- (Decided alone: tests.) A redirect is named by its class and handler method, so renaming a listed handler counts as a new one.
