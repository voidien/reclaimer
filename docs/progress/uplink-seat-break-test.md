## A broken Uplink Seat is tested like a broken Link Relay (2026-11-24, `uplink-seat-break-test`)
The T14's lane of the 2026-11-24 stretch ("CI plus known issues", the owner's pick, relayed by the Omen): a known-issues line that needs no decision. It said the Link Relay's and the Uplink Seat's break paths "were not traced" for the items they keep as saved. Traced: both blocks drop through `IonShields.withUpgrade`, which drops a kept ion shield that can be read again and logs one that can't as lost, as the Station Core, the Relic Locker and the Blueprint Printer do. The Relay had a test (`aBrokenRelayDropsAKeptShieldThatCanBeRead`); the Seat had none.
- `KeptItemsGameTests.aBrokenUplinkSeatDropsAKeptShieldThatCanBeRead`: a seat loaded with a shield in its slot, a readable kept shield and one with a component from a gone mod; broken, it drops the first two and loses the third.
- `docs/known-issues.md`: the line "Blocks that keep items they can't read lose them when broken" now says both break paths are traced and tested.
- No change for the player, and no code change.

Seen to fail: one fault was caught (`tools/fault.py`): the seat's `getDrops` returning `super.getDrops(...)` with no kept shield (`aBrokenUplinkSeatDropsAKeptShieldThatCanBeRead`: "the broken seat dropped [1 void_reclaimer:uplink_seat]").

Not seen in a client: a test only; nothing a player sees changes.
