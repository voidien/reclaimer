## CC: the functions on our blocks belong to no computer mod (shared-functions, 2026-12-26)
Step 3 of the computers and servers plan (the owner's go, `n1226s-computers-go`), first part. The main computers become Advanced Electricity's, so what a script can do with a block must work with CC: Tweaked away.
- **What moved:** the 136 functions of 26 peripherals that used nothing of CC's are written in `compat/functions/<Name>Functions` now. The peripheral in `compat/cc` extends that class and adds its id, so CC finds the same functions under the same names. The bundled help did not change by a letter.
- **The rule:** a class there names nothing of CC's but the `@LuaFunction` mark. Java ignores a mark whose class is missing, so the class still loads without CC. `SharedFunctionsTest` holds it, and that every public method there is marked, final and takes its block entity first.
- **A hole closed on the way:** `CCPeripheralsListedTest` did not see a function with `@Nullable` under its mark; it does now, and all of them were on the page.
- The CC wiki, the section map, `tools/verify.sh` and the `new-block` skill know the new folder.

Tests: `SharedFunctionsTest`; `test_cc_wiki.py` (a shared function is its peripheral's); the CC GameTests as they were.

Seen to fail (`tools/fault.py`): a shared function that is not final, and one that throws CC's `LuaException` (`SharedFunctionsTest`); a new `@Nullable` function nobody wrote on the page (`CCPeripheralsListedTest`); `cc_wiki.py` leaving out inherited functions (`test_cc_wiki.py`).

Not seen in a client: nothing a player sees changed.
