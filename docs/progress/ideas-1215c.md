## Docs: the stretch's last idea (2026-12-15, ideas-1215c)
- One idea from the display-events-world builder, for the owner.
- Not seen in a client: docs only.

## Ideas for the owner
- (n1215l-idea-fault-file-separator) **`tools/fault.py --file` names a missing `--` line.** A faults file with two faults on consecutive lines and no `--` between them is read as one fault, and fault.py prints only its usage text with no error; it cost a whole heavy-queue slot twice this stretch (display-holo's ship and the display-events-world builder). It could split on each line that starts a new target, or say "a -- line is missing before line N". Why later: a tool change; saves a heavy run each time a faults file is written by hand. (section: tests)
