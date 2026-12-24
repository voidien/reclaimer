## 2026-12-24: the last four screens lose the blur (`no-blur-left`)
- The owner's answer of 2026-12-02 was no blur behind our screens (`n1202k-ui-backdrop`). The Backup Core, the HUD settings, the Jump List and the shell picker still had vanilla's, found in the survival run at a Backup Core. They draw Kit's light tint now, as the Replicator does.
- Tests: `BackdropTest.noScreenOfOursBlursTheWorld` scans every plain screen of ours that calls vanilla's background.
