## Debug: a camcheck sweep of one case on one body (2026-12-14, camcheck-sweep-filter)
- The owner's "Build it" on `n1213c-idea-sweep-filter`. `/vrclient camcheck sweep CASE@BODY[,CASE@BODY...]` (and `camcheck.sh sweep ship-spin@titan`) sweeps a case on one body only, `drone` or `titan`: both perspectives (third only for `orbit`) and the three cursor rates. `all@titan` sweeps every case on that body. Before, a sweep-only failure could only be reproduced with the whole 50-minute sweep or with every body of a case. Each case sets up its own scene, so none of the cases before it needs to run. A body outside a sweep, or a body other than those two, is refused with a line naming the form.
- Client check: `tools/heavy.sh tools/client-test/camcheck.sh sweep turn@drone` (2026-12-14) ran 6 cases, `turn/drone/{1p,3p}/x{0.5,1,2.0}`, all PASS, and no Titan variant (the whole sweep of `turn` is 12). Log: `~/Projects/reclaimer-audit/solo-1213b/sweep-filter/run.log`. The refusal of a body outside a sweep was not run in a client.
- Not seen in a client: no player text.

## Decisions pending (for the owner)
- None.
