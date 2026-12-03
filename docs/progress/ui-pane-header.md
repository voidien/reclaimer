## UI redo, step 5: the pane header, on the Replicator's queue and output (2026-12-02)
From row(s): n1202k-ui-production, n1202k-ui-machine-standard (panes that show how full they are); the plan: `docs/design/ui.md`, "Redo (2026-12)", step 5
- **What changed:** a shared pane header, and the Replicator's queue and output panes use it.
  - `client/screen/PaneHeader` (new): a pane's name in dim capitals on the left, how full it is ("4/5") on the right, and a 2 px bar under them: cyan, amber from four fifths full, red when full or past (`PaneHeader.colour`, `filled`). 12 px tall.
  - `ReplicatorScreen`: "Queue 3/5" in cyan becomes the header QUEUE with its count and bar; "Output" with a "+N" beside it when a cancel overflowed the slots becomes OUTPUT with its count, which then reads past the capacity in red. The output's slots moved down 3 px under the header, in one place (`outputTop`, `outputSlotY`) that the drawing and JEI's hit test both use.
  - Lang: `replicator.void_reclaimer.queue` is "Queue" (was "Queue %s/%s"; the count is the header's).
- **Tests:** `PaneHeaderTest` (new, 3): cyan, amber from four fifths, red when full, past full and for a pane that holds nothing; the bar's fill by share, never past its width; the header's height. All client unit tests pass.
- **Faults: 3 of 3 caught** (`tools/fault.py`, each failure read): "near full" moved to nine tenths; full no longer red; the fill not capped at the capacity (120 of 100 px).
- **Client look:** the Replicator at GUI scale 3 with four jobs queued (`/void_reclaimer replicator unreadable @s` four times; `quick.sh shot pane-header`): QUEUE in dim capitals, "4/5" and the bar amber at four fifths; OUTPUT "0/9" with an empty bar, its slots clear of the bar.

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- (n1202k-da-widgets-where-used) **The shared widgets come with the screens that first use them: the pane header now, on the Replicator; the status strip with the Matter Extractor's screen (step 8); the queue keeps its rows in the Production layout.** I decided this alone (the plan's order and screen layout). Why: a widget lands where it is seen and tested in a client, rather than unused; the queue's rows already drag to reorder, cancel and take the keyboard, which an icon grid would lose.
