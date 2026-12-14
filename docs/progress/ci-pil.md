## Tools: CI installs the Python Imaging Library for the tool tests (2026-12-14, ci-pil)
- Main went red on f442cd48f (`mod-wiki-publish`): GitHub's tool-test step failed on `ModuleNotFoundError: No module named 'PIL'` in `tools/test_mod_wiki.py`, since the Handbook packs its pictures into one sprite sheet with PIL, which the machines here have and the `ubuntu-latest` runner's system Python does not. `.github/workflows/build.yml` now installs Ubuntu's `python3-pil` before the tool tests. (The `ConnectionResetError` in the same step's log is the fake Retro Diffusion server's noise; those tests pass.)
- Tests: the next GitHub run on main.

## Decisions pending (for the owner)
- None.
