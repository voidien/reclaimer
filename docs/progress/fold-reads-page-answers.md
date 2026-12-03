## Tools: the fold and its cap check count the Running page's answers (2026-12-03): done
- The fold, `--sizes` and `--near-cap` take `--answers ANSWERS_DIR` (the page's `answers` saved by `ArtifactData` with `out_dir`, read as `--move-answered` reads it). The size plan the cap refusal checks and the move after folding then treat the bullets of rows answered there as answered: the page keeps its answers from 12-02 on and the archive only older ones, so they had counted as open and the fold was refused by bullets already answered. Without `--answers` nothing changes. `--answers` with another command, twice, bare or naming no folder is refused (exit 2) before a file is touched.
- `tools/ship.sh`: `VR_PAGE_ANSWERS=DIR` passes `--answers DIR` to its near-cap warning and to the fold of `SHIP_FOLD=1`; a value that is not a folder is warned about and the archive alone is read.
- Measured on 0d53f2a28 (45 notes waiting, a scratch copy): "Decisions pending" after the fold 82,908 without the page's answers, 49,979 with them (cap 45,000); the 4,979 still over are bullets of rows not yet answered (115 row ids in the notes, mostly today's).
- `--help`, `docs/progress/README.md` and the `progress_fold.py` paragraph of `docs/debug-commands.md` say it.
- Tests: four in `tools/test_progress_fold.py` (`Caps`: a bullet answered only in the folder is left out by `--sizes` and moved out by the fold; without the folder it counts and stays; `--near-cap` counts its share as 0; the refusals), and two in `tools/test_ship.sh` (`VR_PAGE_ANSWERS` quiets the near-cap warning; `SHIP_FOLD=1` passes it, and passes nothing without it).
- Seen to fail, in /home/void/Projects/reclaimer-w7, with `tools/fault.py`, 7 of 7 caught: the plan reading the archive alone (two tests), the move after folding reading the archive alone, a default folder read without `--answers`, the missing-folder and wrong-command checks taken out, and each of ship.sh's two passes taken out.
- Known issues: none.

## Decisions pending (for the owner)
- Decided alone (n1203s-da-fold-reads-page-answers-flag): a flag, `--answers ANSWERS_DIR`, not a bare folder: `--near-cap` already takes note paths, and a stray argument must still never start a fold.
- Decided alone (n1203s-da-fold-reads-page-answers-env): ship.sh reads `VR_PAGE_ANSWERS`, warning and going on when it is not a folder, as the near-cap line only warns.
- Decided alone (n1203s-da-fold-reads-page-answers-room): `--room` (stretch-status) still reads the archive alone; one flag more there is easy if wanted.
