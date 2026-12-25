#!/usr/bin/env python3
"""Freezes one process for a while and lets it go on: a client that hangs, as a slow machine's does (tools/client-test/mp.sh second stall MS).

    python3 tools/client-test/stall.py PID MS

The process is let go again however this ends: at its time, at Ctrl+C, or when it is told to stop.
"""
import os
import signal
import sys
import time

# The server drops a client that has not answered for 30 seconds; a check wants a stall, not a kick.
MOST_MS = 20000


def milliseconds(text):
    """The stall asked for, or a ValueError that says what is wrong with it."""
    if not text.isascii() or not text.isdigit() or not 1 <= int(text) <= MOST_MS:
        raise ValueError(f"a stall is 1 to {MOST_MS} ms (the server drops a client silent for 30 s), not {text!r}")
    return int(text)


def stall(pid, ms):
    """Stops PID for MS milliseconds; how long it really was, in milliseconds."""
    began = time.monotonic()
    os.kill(pid, signal.SIGSTOP)
    try:
        time.sleep(ms / 1000)
    finally:
        os.kill(pid, signal.SIGCONT)
    return round((time.monotonic() - began) * 1000)


def main(args):
    if len(args) != 2 or not args[0].isdigit():
        print("stall.py PID MS", file=sys.stderr)
        return 2
    try:
        ms = milliseconds(args[1])
    except ValueError as wrong:
        print(wrong, file=sys.stderr)
        return 2
    # Told to stop, it leaves by the finally above, so the client is never left frozen.
    signal.signal(signal.SIGTERM, lambda *_: sys.exit(143))
    try:
        print(f"stalled for {stall(int(args[0]), ms)} ms")
    except ProcessLookupError:
        print(f"no process {args[0]}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
