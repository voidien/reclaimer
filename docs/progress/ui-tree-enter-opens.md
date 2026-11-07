## The body's socket tree: Enter opens a socket's details and never closes them
- The owner's answer of 2026-11-07 on the decisions page (call "Enter opens or closes a socket", 4.4e): "Enter only opens". `BodyPanel.open(socket)` is the row's Enter: it opens the socket's details, and on the open socket does nothing, so its chosen mount stays. A click on the row still opens or closes them, as before. This answers the 4.4e decision pending "Enter opens or closes a socket's details".
- Docs: `docs/design/ui.md` (the list-row rule's 4.4e line).
- Tests: `BodyPanelEnterTest` (2). Fault caught with `tools/fault.py`: with Enter toggling again, the first test fails. Not seen in the client: the row's Enter calls the tested method and nothing else changed.
