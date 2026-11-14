## Fabricator answers, PR 15: standing orders may fill the queue

The owner's answer of 2026-11-14 on the Running page (`n1114c-fab-orders-pace`: "Let orders fill the queue"). A standing order used to leave the queue's last place to a player or a computer, so that no number of orders could fill it; now the orders may use every place the queue has (`fabricator.queueSize`, one to nine). What else orders do is as it was: one job a check for an order, at most two of an order's jobs waiting at once, each check starting from a different order so none is always left out. `StockOrders.room` (the number of places orders may fill) is gone: the check and what `getStock` says (`queue_full` for an order that is short when every place is taken) both use the queue's size. A player or a computer that finds the queue full is given a place when a job finishes or is cancelled (the screen's cancel, or `cancel`).

Tests: `FabricatorGameTests.aStandingOrderQueuesJobsUntilTheStorageHoldsEnough` now has six orders fill the queue and a computer's `craft` find it full (it required the last place to be free), and `CCPeripheralGameTests.aComputerGivesAFabricatorStandingOrders` asks `getStock` about a short order with two jobs in a queue of three places (`ready`) and of two places (`queue_full`). `FabricatorGameTests.standingOrdersTakeTurnsForAShortQueue` (found by the stack's full verify, which a filter by test name had missed) takes turns in a queue of one place, and with two places gives both orders a place in one check and leaves a computer's `craft` a `QUEUE_FULL`.

Faults (`tools/fault.py`, 2 of 2 caught, run again with the third test in the filter): the orders' check keeping the queue's last place free again, and what `getStock` says keeping it free again. The first is caught by `aStandingOrderQueuesJobsUntilTheStorageHoldsEnough` and by `standingOrdersTakeTurnsForAShortQueue` (no job in round 0 with a queue of one), the second by `aComputerGivesAFabricatorStandingOrders`.

## Decisions pending (for the owner)
- None. The answer is taken as it was given.

## Ideas for the owner
- **A player's job waits behind orders that fill the queue.** An order queues again within a second or so (`fabricator.stockTicks`) as one of its jobs finishes, so on a busy base a player may have to cancel one of an order's jobs (a click on its cell) to put one of their own in. The other way, if it bites: a config number of places orders keep free (it was one), or a player's job going ahead of an order's. Not built without a yes.
