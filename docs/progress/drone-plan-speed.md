## 2026-11-17: drone takeover, where the drone's speed cap goes
The plan's last open code question (`docs/design/plans.md`, "Next, drone takeover", PR 3) is answered, docs only. The drone body's top speed goes in `flight/Handling.of`, the one place both sides read top speed, the server's speed check included. The afterburner's factor already works there, so the drone needs a flag the client has, and the number (`helper.speed`, in the common config) must reach the client too.
Not seen in a client: docs only, nothing in the game changes.
