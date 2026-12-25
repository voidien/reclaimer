# Hull Redstone Link

A redstone link on Create's own network: it reaches every link with the same two items in the same order, Create's Redstone Links and Linked Controllers too, so one computer can switch channels and send to any of them.

- `isReceiver()`: whether it receives; else it sends
- `setReceiver(receiver)`: has it receive, or send; what a script had it send is forgotten when it switches
- `isOwnVessel()`: whether it talks only to the Hull Redstone Links of its own vessel that are set so too
- `setOwnVessel(own)`: keeps it to its own vessel, or lets it talk to every link in reach
- `getSignal()`: the strength it sends or receives now, 0 to 15
- `send(strength)`: has it send at least that much, whatever the redstone beside it says; 0 leaves it to the redstone. An error on a receiver
- `getFrequency()`: the ids of its two items, nil for an empty slot; nil, nil and `"unread"` when one is from a mod that is gone
- `setFrequency(first, second)`: sets both by id, nil for an empty slot; no item is used
