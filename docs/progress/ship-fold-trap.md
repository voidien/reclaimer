## Tools: the folding ship's copy of the body is cleaned up (2026-11-12)

The first landing with the body copy (2aed1922) ended with "kept: unbound variable": the exit trap named a local that was gone by then, so the copy stayed in the temp directory. The landing itself was whole. The trap now carries the path, and `tools/test_ship.sh` fails on that message.
