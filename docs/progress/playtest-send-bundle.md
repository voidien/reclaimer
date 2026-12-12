## Docs: PLAYTEST §9d sends the bundle, not the folders (2026-12-12, playtest-send-bundle)

- `docs/PLAYTEST.md` §9d still told the host to "send that folder" and each player to send their recording files, written before the bundles; §10 now has one zip each (`/vrclient record bundle`, the server's `debug record bundle`). Both §9d lines now point at §10's bundle.
- Tests: none needed (docs).
- Decisions pending (for the owner):
  - None.
- Not seen in a client: docs only.
- Ref: `playtest-send-bundle`.
