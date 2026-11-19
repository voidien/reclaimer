## 2026-11-19: a click on a repair drone says what it is doing
**Found while planning the watch drone:** a right-click on a Helper Drone prints one line about its job, made from the job's phase. The line was picked among the ferry, the miner and the collector only. A repair drone (block wear PR 7) keeps its ferry phase at idle, so a click on one at work, at its pad or with its pad gone read "Idle: set both links and release it again", which is wrong for that job.

**Fixed:** the phase word now comes from `LinkMarks.phaseWord`, a pure function that takes the phase of the job the links name. A repair drone gets words of its own, `repair_` plus its phase, with six new lines (`message.void_reclaimer.helper.status.repair_*`):
- idle, before its first tick on the job (how to link it to a pad);
- flying back to its Charging Pad;
- at its pad with no work the pad's storage can pay for;
- waiting with no pad where it was linked, or the pad's chunk not loaded;
- flying to a block to mend or put back;
- mending or putting back a block.
The ferry, the miner and the collector say what they said before. `HelperDrone.status()` calls the new function.

**Test:** `LinkMarksTest.aClickOnADroneReadsThePhaseOfItsOwnJobAndEveryLineIsWritten`. It checks the word for each kind of job, and that the generated `en_us.json` has a line for every repair phase.

Seen to fail (`tools/fault.py`, 2 of 2 caught): with the `repair_` prefix dropped ("a repair drone said the ferry's phase: expected repair_at_pad but was at_pad"), and with the repair phase not picked ("expected repair_at_pad but was repair_idle").

Not seen in a client: the words are a chat line under the hotbar, checked by the unit test against the lang file.
