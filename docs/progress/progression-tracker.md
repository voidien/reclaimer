## Progression tracker
- `docs/progression.md` is the record of what unlocks what, the gates that aren't recipes and every owner decision with its status. `tools/progression.py` writes `docs/recipes.md`, which `tools/verify.sh` and CI check, and `tools/reachability.py` writes `docs/reachability.md`.
- The Progression Map page is built from the same tool, from `tools/progression_page.html`.
