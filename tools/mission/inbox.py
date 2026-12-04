"""Mission Control's event inbox (the owner's go, 2026-12-03): the one thing the dashboard writes.

The other machine (the T14) posts a small JSON {machine, kind, text, hash?} to POST /api/event; the server checks it here and
appends one line to a capped JSONL file in the repository's git common dir (collect.inbox_path). The collector reads that file
into the timeline. Nothing else is written, and nothing but this file: it is the only module of Mission Control that opens a file
for writing. Python standard library only; no model tokens.
"""
import json
import os
import re
import sys
import threading
import time

sys.dont_write_bytecode = True

MAX_BODY = 4096        # bytes of a posted body; a bigger one is refused (413) before it is read
MAX_EVENTS = 2000      # lines kept: the oldest go when one more arrives
MAX_TEXT = 500
NAME = re.compile(r"^[A-Za-z0-9][A-Za-z0-9._-]{0,39}$")     # a machine and a kind: a short word, no spaces
HASH = re.compile(r"^[0-9A-Za-z]{4,64}$")
CONTROL = re.compile(r"[\x00-\x1f\x7f]+")


def parse_event(body):
    """(event dict, None) for a good body, else (None, reason). The event is {machine, kind, text, hash}: the time is the server's,
    never the sender's, and a key the inbox does not know is dropped, not stored."""
    try:
        data = json.loads(body.decode("utf-8"))
    except (UnicodeDecodeError, ValueError, RecursionError):
        return None, "the body is not JSON"
    if not isinstance(data, dict):
        return None, "the body must be a JSON object"
    event = {}
    for key in ("machine", "kind"):
        value = data.get(key)
        if not isinstance(value, str) or not NAME.match(value):
            return None, "%s must be a word of 1 to 40 letters, digits, dots, dashes or underscores" % key
        event[key] = value
    text = data.get("text")
    if not isinstance(text, str):
        return None, "text must be a string"
    text = " ".join(CONTROL.sub(" ", text).split())
    if not 1 <= len(text) <= MAX_TEXT:
        return None, "text must be 1 to %d characters" % MAX_TEXT
    event["text"] = text
    given = data.get("hash")
    if given is not None and (not isinstance(given, str) or not HASH.match(given)):
        return None, "hash must be 4 to 64 letters or digits"
    event["hash"] = given
    return event, None


def stamp(event, now=None):
    """The stored line: the event with the server's time."""
    seconds = time.time() if now is None else now
    return dict(event, time=time.strftime("%Y-%m-%dT%H:%M:%S%z", time.localtime(seconds)))


class Inbox:
    """The capped file. One lock for the process; the server is the only writer."""

    def __init__(self, path, max_events=MAX_EVENTS):
        self.path = path
        self.max_events = max_events
        self.lock = threading.Lock()

    def add(self, event, now=None):
        """Append one event line; when that leaves more than max_events, the file is rewritten with the newest max_events
        (to a temp file in the same folder, then moved over it, so a crash leaves the old file or the new one)."""
        line = json.dumps(stamp(event, now), ensure_ascii=False, separators=(",", ":")) + "\n"
        with self.lock:
            with open(self.path, "a", encoding="utf-8") as handle:
                handle.write(line)
            with open(self.path, "rb") as handle:
                lines = handle.read().splitlines(keepends=True)
            if len(lines) > self.max_events:
                temp = self.path + ".tmp"
                with open(temp, "wb") as handle:
                    handle.write(b"".join(lines[-self.max_events:]))
                os.replace(temp, self.path)
