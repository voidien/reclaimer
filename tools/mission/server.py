#!/usr/bin/env python3
"""Mission Control's web server (the owner's go, 2026-12-03): the dashboard page and the collector's snapshot, read only.

    python3 tools/mission/server.py [--port 8765] [--lan] [--hours N]

It serves tools/mission/index.html at / and tools/mission/collect.py's snapshot at /api/snapshot (cached for 3 s, so any number of
tabs cost one collect). It costs no model tokens, writes nothing and has no route that changes anything: GET and HEAD only, every
other method is answered 405. Python standard library only.

  default  binds 127.0.0.1 and answers only a Host of localhost, 127.0.0.1 or [::1] (a web page on another site cannot read it
           through a rebound name).
  --lan    binds 0.0.0.0, for a phone on the home network, and needs a random token printed at the start: the URL ends in ?t=TOKEN,
           and a request without it is refused with 403, because the snapshot names branches and tasks. The token is not logged.
"""
import argparse
import hmac
import http.server
import json
import os
import secrets
import socket
import sys
import threading
import time
import urllib.parse

sys.dont_write_bytecode = True  # read only: not even a .pyc

HERE = os.path.dirname(os.path.abspath(__file__))
if HERE not in sys.path:
    sys.path.insert(0, HERE)
import collect  # noqa: E402

INDEX = os.path.join(HERE, "index.html")
CACHE_SECONDS = 3.0
LOCAL_HOSTS = ("localhost", "127.0.0.1", "::1")
ALLOWED = "GET, HEAD"
POLICY = ("default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'self'; "
          "base-uri 'none'; form-action 'none'; frame-ancestors 'none'")


class SnapshotCache:
    """The collector's answer as encoded JSON, reused for `ttl` seconds; one lock, so tabs asking together cost one collect."""

    def __init__(self, collect_fn, ttl=CACHE_SECONDS, clock=time.monotonic):
        self.collect_fn = collect_fn
        self.ttl = ttl
        self.clock = clock
        self.lock = threading.Lock()
        self.stamp = None
        self.body = None
        self.error = None

    def get(self):
        """(body bytes, error text): exactly one of them is None. A failed collect is kept for the same few seconds."""
        with self.lock:
            if self.stamp is None or self.clock() - self.stamp >= self.ttl:
                try:
                    self.body = json.dumps(self.collect_fn(), ensure_ascii=False).encode("utf-8")
                    self.error = None
                except Exception as error:  # a broken file must not take the server down
                    self.body = None
                    self.error = "%s: %s" % (type(error).__name__, error)
                self.stamp = self.clock()
            return self.body, self.error


def host_name(header):
    """The host part of a Host header: "localhost:8765" gives localhost, "[::1]:8765" gives ::1."""
    header = (header or "").strip().lower()
    if header.startswith("["):
        return header[1:].split("]", 1)[0]
    return header.rsplit(":", 1)[0] if header.count(":") == 1 else header


def token_ok(query, token):
    """True when no token is needed, else when the query's t= matches it (compared in constant time)."""
    if token is None:
        return True
    given = (urllib.parse.parse_qs(query).get("t") or [""])[0]
    return hmac.compare_digest(given.encode("utf-8"), token.encode("utf-8"))


def route(path):
    """"page", "snapshot", "icon" or None for a request path."""
    if path in ("/", "/index.html"):
        return "page"
    if path == "/api/snapshot":
        return "snapshot"
    if path == "/favicon.ico":
        return "icon"
    return None


class Handler(http.server.BaseHTTPRequestHandler):
    server_version = "MissionControl"
    protocol_version = "HTTP/1.1"
    timeout = 10  # a client that stalls does not hold a thread for ever

    cache = None   # set by make_server
    token = None
    lan = False
    index = INDEX

    def log_message(self, format, *args):  # noqa: A002
        # The default line holds the whole request, token included: log the method and the path only.
        # The standard library also calls this before a request is read (an idle connection timing out, a bad request line),
        # when the handler has no path or command yet; its message is left out too, since a bad request line it quotes can hold the token.
        path = urllib.parse.urlsplit(getattr(self, "path", "") or "").path or "-"
        command = getattr(self, "command", None) or "-"
        sys.stderr.write("%s %s %s\n" % (self.log_date_time_string(), command, path))

    def send(self, status, body=b"", content_type="text/plain; charset=utf-8", head=False, extra=()):
        self.send_response(status)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("Content-Security-Policy", POLICY)
        self.send_header("Referrer-Policy", "no-referrer")
        for name, value in extra:
            self.send_header(name, value)
        self.end_headers()
        if not head:
            self.wfile.write(body)

    def serve(self, head):
        split = urllib.parse.urlsplit(self.path)
        kind = route(split.path)
        if not self.lan and host_name(self.headers.get("Host")) not in LOCAL_HOSTS:
            return self.send(403, b"forbidden host\n", head=head)
        if not token_ok(split.query, self.token):
            return self.send(403, b"forbidden: this address needs the token printed when the server started\n", head=head)
        if kind == "icon":
            return self.send(204, head=head)
        if kind == "page":
            try:
                with open(self.index, "rb") as handle:
                    page = handle.read()
            except OSError:
                return self.send(500, b"index.html is missing\n", head=head)
            return self.send(200, page, "text/html; charset=utf-8", head)
        if kind == "snapshot":
            body, error = self.cache.get()
            if body is None:
                return self.send(500, json.dumps({"error": error}).encode("utf-8"), "application/json; charset=utf-8", head)
            return self.send(200, body, "application/json; charset=utf-8", head)
        return self.send(404, b"not found\n", head=head)

    def do_GET(self):
        self.serve(head=False)

    def do_HEAD(self):
        self.serve(head=True)

    def refuse(self):
        # 405 for every way to change something; the body of the request is never read.
        self.close_connection = True
        self.send(405, b"read only\n", extra=(("Allow", ALLOWED),))

    do_POST = do_PUT = do_DELETE = do_PATCH = do_OPTIONS = refuse


def make_server(host="127.0.0.1", port=8765, token=None, lan=False, hours=24.0, collect_fn=None, index=INDEX, ttl=CACHE_SECONDS,
                clock=time.monotonic):
    """The server, not yet serving. `collect_fn` (no arguments, returns the snapshot dict) defaults to the real collector."""
    if collect_fn is None:
        def collect_fn():
            return collect.snapshot(hours=hours)
    handler = type("MissionHandler", (Handler,), {"cache": SnapshotCache(collect_fn, ttl, clock), "token": token, "lan": lan,
                                                  "index": index})
    server = http.server.ThreadingHTTPServer((host, port), handler)
    server.daemon_threads = True
    return server


def lan_address():
    """This machine's address on the home network (a UDP socket that sends nothing), or its host name."""
    probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        probe.connect(("10.255.255.255", 1))
        return probe.getsockname()[0]
    except OSError:
        return socket.gethostname()
    finally:
        probe.close()


def main(argv=None):
    parser = argparse.ArgumentParser(description="Mission Control: a read-only dashboard of the mod's development.")
    parser.add_argument("--port", type=int, default=8765)
    parser.add_argument("--lan", action="store_true", help="bind 0.0.0.0 for a phone, with a random token in the URL")
    parser.add_argument("--hours", type=float, default=24.0, help="only agents and sessions changed in the last N hours (default 24)")
    args = parser.parse_args(argv)
    token = secrets.token_urlsafe(12) if args.lan else None
    server = make_server("0.0.0.0" if args.lan else "127.0.0.1", args.port, token, args.lan, args.hours)
    port = server.server_address[1]
    if args.lan:
        print("Mission Control on the home network: http://%s:%d/?t=%s" % (lan_address(), port, token))
        print("(the token is new at every start; without it every address answers 403)")
    else:
        print("Mission Control: http://127.0.0.1:%d/" % port)
    sys.stdout.flush()
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()
    return 0


if __name__ == "__main__":
    sys.exit(main())
