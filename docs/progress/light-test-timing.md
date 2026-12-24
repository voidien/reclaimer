## 2026-12-24: the test of `tools/light.sh` no longer measures time (`light-test-timing`)
- `tools/test_light.sh` said a light job runs beside a heavy one by finding that no whole second had passed, so a busy machine failed it. It now holds the heavy lock until the light job has run, and waits for each lock and message instead of sleeping a while.
- Tests: three faults put into `tools/light.sh`, each caught.
