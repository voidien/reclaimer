## 2026-12-24: CI runs the Aeronautics restart tests in two jobs (`ci-aero-split`)
- The Aeronautics job of the run on be268353f (51652832637) reached its 30 minutes on a slow runner, where each restart test took a minute, and its last three tests never ran. The later half of them runs in a job of its own now, `aeronautics-restarts`; both should take under 20 minutes there.
- `tools/ci-lanes.sh` and `RestartListedTest` find the same tests as before, as they read the steps wherever they stand.
- Not seen in a client: CI alone.
