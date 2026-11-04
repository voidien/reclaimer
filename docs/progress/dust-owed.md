## A broken Fabricator gives its dust back
- A broken Fabricator now gives each job's dust back to whoever paid it, as dust never drops: at once if they're online, or at their next login through a ledger saved with the overworld (`fabricator/DustOwed`, the `dust_owed` attachment). The same for a job whose result can't be read back. In full, past the body's capacity, with a message. (The owner left this to "your best calls", 2026-11-04.)
- Test: `FabricatorGameTests.aBrokenFabricatorGivesItsDustBack`, an online owner and one away; fault-checked on the break and on the login.
