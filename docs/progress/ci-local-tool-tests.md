## Local CI reads its tool tests from the workflow
- `tools/ci-local.sh` runs the commands of `build.yml`'s "Tool tests" step, read from the file, the way it already read the restart tests. So a tool test added to the workflow runs locally too (the art drop checker adds one).
