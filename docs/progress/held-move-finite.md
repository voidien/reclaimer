## A held player's move claim must be finite
- **Why:** a low finding of the repository review. `Holds.acceptMove` checked a claim's length against 5 blocks and the bank with "longer than", which NaN always passes: a claim with NaN in it was taken, left the bank NaN, and every later claim then passed the bank's check. An infinite speed became a NaN speed through `normalize`.
- **Done:** a claim whose feet or speed is not finite is not taken and is corrected, as one for another frame is. The rule is in `space/hold/CLAUDE.md`.
- **Test:** `HeldPlayerGameTests.aHeldPlayersClaimThatIsNotFiniteIsRefused`: a NaN claim and an infinite speed leave the body and its speed as they were, and the bank still runs dry after 4 claims of 4.9 blocks in one tick.
- **Fault checked:** the guard off (`if (false)`): caught ("a claim that is not finite moved the body: feet (NaN, ...)").
