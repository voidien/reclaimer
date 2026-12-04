#!/usr/bin/env python3
"""tools/mission/server.py and tools/mission/index.html (Mission Control, 2026-12-03): the server on a free port with a fixture
snapshot (its shape, the 3 s cache, the token under --lan, the host rule, no route that writes), and the page (it parses, has its
element ids, loads nothing from outside, builds the DOM with textContent only, runs on a snapshot in node when node is there).

    python3 tools/test_mission_server.py
"""
import contextlib
import http.client
import io
import json
import os
import re
import shutil
import socket
import subprocess
import sys
import tempfile
import threading
import unittest
from html.parser import HTMLParser

sys.dont_write_bytecode = True
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "mission"))
import collect  # noqa: E402
import server  # noqa: E402

PAGE = os.path.join(HERE, "mission", "index.html")
REQUIRED_IDS = ("clock", "ci", "plans", "queue-len", "refreshed", "status", "count-running", "count-waiting", "count-finished",
                "agents-running", "agents-waiting", "agents-finished", "merges", "branches", "queue", "sessions")


def card(label, state, idle, **extra):
    base = {"id": label, "label": label, "tier_tag": "sonnet-high", "model": "claude-sonnet-5-5", "branch": "b", "worktree": "reclaimer-w4",
            "phase": "Build", "state": state, "idle_s": idle, "context_tokens": 50000, "output_tokens": 900, "output_partial": False,
            "last_tool": "Bash", "last_tool_arg": "ls", "result": None, "error": None}
    base.update(extra)
    return base


FIXTURE = {
    "generated": "2026-12-04T03:00:00Z", "hours": 24.0,
    "agents": [card("running one", "started", 5), card("waiting one", "started", 600),
               card("done one", "finished", 3000, result={"merged": True, "mergeHash": "abc123", "first_problem": "slow"}),
               card("<img src=x onerror=alert(1)>", "failed", 100, error="Boom <script>alert(2)</script>")],
    "sessions": [{"id": "2b37ae12-7651", "model": "claude-opus-5-5", "context_tokens": 800000, "idle_s": 9}],
    "pipeline": {"merges": [{"sha": "7f7d47fcc", "time": "2026-12-03T21:11:53-06:00", "subject": "Merge x: y"}],
                 "worktrees": [{"path": "/home/void/Projects/reclaimer-w11", "branch": "vkit-merchant", "head": "3ae7", "ahead": 2,
                                "dirty_files": 1}],
                 "ci_due": "Full CI: not due: 5 of 10", "last_ci": {"time": "2026-12-03T18:49:30-0600", "sha": "b8631bc598", "result": "ok"},
                 "plans": [{"name": "cp-plan-final", "landed": 15, "total": 64}], "handoffs": []},
    "queue": {"held": True, "free": False, "holder": {"pid": 7, "held_for": "30s", "folder": "~/w11", "command": "tools/ship.sh x"},
              "waiters": [{"pid": 8, "asked_ago": "2m", "folder": "~/w4", "command": "tools/verify.sh"}], "lines": []},
}


class Live:
    """A server on a free port in a thread, with a counting collector."""

    def __init__(self, test, quiet=True, **options):
        self.calls = 0
        self.lock = threading.Lock()
        self.fail = None
        self.delay = 0.0
        options.setdefault("collect_fn", self.collect)
        self.server = server.make_server("127.0.0.1", 0, **options)
        self.port = self.server.server_address[1]
        if quiet:
            self.server.RequestHandlerClass.log_message = lambda *args: None
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()
        test.addCleanup(self.close)

    def collect(self):
        with self.lock:
            self.calls += 1
        if self.delay:
            threading.Event().wait(self.delay)
        if self.fail:
            raise RuntimeError(self.fail)
        return FIXTURE

    def close(self):
        self.server.shutdown()
        self.server.server_close()
        self.thread.join(5)

    def ask(self, method, path, headers=None):
        connection = http.client.HTTPConnection("127.0.0.1", self.port, timeout=10)
        try:
            connection.request(method, path, headers=headers or {})
            response = connection.getresponse()
            return response.status, dict((k.lower(), v) for k, v in response.getheaders()), response.read()
        finally:
            connection.close()


class Snapshot(unittest.TestCase):
    def test_snapshot_is_json_with_the_collector_shape(self):
        live = Live(self)
        status, headers, body = live.ask("GET", "/api/snapshot")
        self.assertEqual(status, 200)
        self.assertTrue(headers["content-type"].startswith("application/json"))
        data = json.loads(body)
        self.assertEqual(data["agents"][0]["label"], "running one")
        self.assertEqual(set(data), {"generated", "hours", "agents", "sessions", "pipeline", "queue"})

    def test_the_real_collector_answers_with_its_keys(self):
        tmp = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, tmp, True)
        live = Live(self, collect_fn=lambda: collect.snapshot(hours=1, projects=tmp, audit=tmp))
        status, _, body = live.ask("GET", "/api/snapshot")
        self.assertEqual(status, 200)
        data = json.loads(body)
        self.assertEqual(set(data), {"generated", "hours", "agents", "sessions", "pipeline", "queue"})
        self.assertEqual(data["agents"], [])
        self.assertEqual(data["hours"], 1)

    def test_a_failing_collector_is_a_500_and_the_server_lives(self):
        live = Live(self)
        live.fail = "disk gone"
        status, _, body = live.ask("GET", "/api/snapshot")
        self.assertEqual(status, 500)
        self.assertIn("disk gone", json.loads(body)["error"])
        status, _, _ = live.ask("GET", "/")
        self.assertEqual(status, 200)

    def test_the_page_is_served_as_the_file(self):
        live = Live(self)
        status, headers, body = live.ask("GET", "/")
        self.assertEqual(status, 200)
        self.assertTrue(headers["content-type"].startswith("text/html"))
        with open(PAGE, "rb") as handle:
            self.assertEqual(body, handle.read())
        self.assertEqual(headers["x-content-type-options"], "nosniff")
        self.assertIn("default-src 'none'", headers["content-security-policy"])
        self.assertEqual(headers["cache-control"], "no-store")

    def test_head_has_no_body(self):
        live = Live(self)
        status, headers, body = live.ask("HEAD", "/api/snapshot")
        self.assertEqual((status, body), (200, b""))
        self.assertGreater(int(headers["content-length"]), 100)
        # http.client skips a HEAD body, so read the raw bytes: nothing may follow the header block.
        with socket.create_connection(("127.0.0.1", live.port), timeout=10) as raw:
            raw.sendall(b"HEAD /api/snapshot HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n")
            data = b""
            while True:
                chunk = raw.recv(65536)
                if not chunk:
                    break
                data += chunk
        self.assertTrue(data.endswith(b"\r\n\r\n"), data[-80:])

    def test_unknown_paths_and_traversal_are_404(self):
        live = Live(self)
        for path in ("/nope", "/api/", "/../server.py", "/tools/mission/server.py", "/%2e%2e/server.py", "/index.html/x"):
            self.assertEqual(live.ask("GET", path)[0], 404, path)
        self.assertEqual(live.calls, 0)


class Cache(unittest.TestCase):
    def test_two_requests_inside_three_seconds_collect_once(self):
        now = [100.0]
        live = Live(self, clock=lambda: now[0])
        live.ask("GET", "/api/snapshot")
        now[0] += 2.9
        live.ask("GET", "/api/snapshot")
        self.assertEqual(live.calls, 1)
        now[0] += 0.2
        live.ask("GET", "/api/snapshot")
        self.assertEqual(live.calls, 2)

    def test_tabs_asking_together_cost_one_collect(self):
        live = Live(self)
        live.delay = 0.3
        results = []
        threads = [threading.Thread(target=lambda: results.append(live.ask("GET", "/api/snapshot")[0])) for _ in range(8)]
        for thread in threads:
            thread.start()
        for thread in threads:
            thread.join(10)
        self.assertEqual(results, [200] * 8)
        self.assertEqual(live.calls, 1)

    def test_the_default_ttl_is_three_seconds(self):
        self.assertEqual(server.CACHE_SECONDS, 3.0)


class Token(unittest.TestCase):
    def test_lan_refuses_every_route_without_the_token(self):
        live = Live(self, token="s3cret", lan=True)
        for path in ("/", "/api/snapshot", "/index.html", "/?t=wrong", "/api/snapshot?t=", "/api/snapshot?t=s3cre", "/api/snapshot?x=s3cret"):
            self.assertEqual(live.ask("GET", path)[0], 403, path)
        self.assertEqual(live.ask("HEAD", "/api/snapshot")[0], 403)
        self.assertEqual(live.calls, 0)

    def test_lan_with_the_token_answers(self):
        live = Live(self, token="s3cret", lan=True)
        self.assertEqual(live.ask("GET", "/?t=s3cret")[0], 200)
        status, _, body = live.ask("GET", "/api/snapshot?t=s3cret")
        self.assertEqual(status, 200)
        self.assertIn("agents", json.loads(body))
        self.assertEqual(live.ask("GET", "/api/snapshot?a=1&t=s3cret")[0], 200)

    def test_lan_does_not_log_the_token(self):
        live = Live(self, quiet=False, token="s3cret", lan=True)
        log = io.StringIO()
        with contextlib.redirect_stderr(log):
            live.ask("GET", "/api/snapshot?t=s3cret")
            live.ask("GET", "/api/snapshot?t=wrong")
        self.assertIn("/api/snapshot", log.getvalue())
        self.assertNotIn("s3cret", log.getvalue())
        self.assertNotIn("wrong", log.getvalue())

    def test_a_bad_request_line_gets_its_400_and_logs_no_traceback_or_token(self):
        live = Live(self, quiet=False, token="s3cret", lan=True)
        log = io.StringIO()
        with contextlib.redirect_stderr(log):
            with socket.create_connection(("127.0.0.1", live.port), timeout=10) as raw:
                raw.sendall(b"GET /?t=s3cret HTTP/x\r\n\r\n")
                data = b""
                while True:
                    chunk = raw.recv(65536)
                    if not chunk:
                        break
                    data += chunk
        self.assertTrue(data.startswith(b"HTTP/1.1 400") or data.startswith(b"HTTP/1.0 400"), data[:80])
        self.assertNotIn("Traceback", log.getvalue())
        self.assertNotIn("s3cret", log.getvalue())

    def test_logging_before_any_request_is_read_does_not_crash(self):
        handler = server.Handler.__new__(server.Handler)
        log = io.StringIO()
        with contextlib.redirect_stderr(log):
            handler.log_error("Request timed out: %r", "x")
        self.assertIn("- -", log.getvalue())

    def test_the_icon_needs_the_token_too(self):
        live = Live(self, token="s3cret", lan=True)
        self.assertEqual(live.ask("GET", "/favicon.ico")[0], 403)
        self.assertEqual(live.ask("GET", "/favicon.ico?t=s3cret")[0], 204)

    def test_lan_does_not_check_the_host_but_local_does(self):
        lan = Live(self, token="s3cret", lan=True)
        self.assertEqual(lan.ask("GET", "/?t=s3cret", {"Host": "192.168.1.20:8765"})[0], 200)
        local = Live(self)
        self.assertEqual(local.ask("GET", "/", {"Host": "evil.example"})[0], 403)
        self.assertEqual(local.ask("GET", "/api/snapshot", {"Host": "evil.example:8765"})[0], 403)
        self.assertEqual(local.ask("GET", "/api/snapshot", {"Host": "localhost:8765"})[0], 200)
        self.assertEqual(local.ask("GET", "/api/snapshot", {"Host": "[::1]:8765"})[0], 200)

    def test_helpers(self):
        self.assertEqual(server.host_name("localhost:8765"), "localhost")
        self.assertEqual(server.host_name("[::1]:8765"), "::1")
        self.assertEqual(server.host_name("127.0.0.1"), "127.0.0.1")
        self.assertEqual(server.host_name(None), "")
        self.assertTrue(server.token_ok("", None))
        self.assertTrue(server.token_ok("t=a%2Bb", "a+b"))
        self.assertFalse(server.token_ok("", "a"))
        self.assertFalse(server.token_ok("t=b", "a"))


class Command(unittest.TestCase):
    """The tool as it is started: the printed address, and the token that only --lan has."""

    def start(self, *flags):
        process = subprocess.Popen([sys.executable, "-B", os.path.join(HERE, "mission", "server.py"), "--port", "0", *flags],
                                   stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True)
        self.addCleanup(process.wait)
        self.addCleanup(process.kill)
        return process

    def get(self, port, path, host="127.0.0.1"):
        connection = http.client.HTTPConnection(host, port, timeout=10)
        try:
            connection.request("GET", path)
            return connection.getresponse().status
        finally:
            connection.close()

    def test_lan_prints_a_url_with_a_random_token_and_needs_it(self):
        first = self.start("--lan").stdout.readline()
        match = re.search(r"http://([^:/ ]+):(\d+)/\?t=([\w-]{12,})", first)
        self.assertTrue(match, first)
        host, port, token = match.group(1), int(match.group(2)), match.group(3)
        self.assertEqual(self.get(port, "/api/snapshot"), 403)
        self.assertEqual(self.get(port, "/"), 403)
        self.assertEqual(self.get(port, "/?t=" + token), 200)
        # The printed address is the one a phone uses: the server must answer there, not on the loopback only.
        try:
            socket.gethostbyname(host)
        except OSError:
            self.skipTest("the printed host %s does not resolve here" % host)
        self.assertEqual(self.get(port, "/?t=" + token, host), 200)

    def test_the_token_is_new_at_each_start(self):
        tokens = {re.search(r"t=([\w-]+)", self.start("--lan").stdout.readline()).group(1) for _ in range(2)}
        self.assertEqual(len(tokens), 2)

    def test_without_lan_it_binds_the_local_address_and_has_no_token(self):
        first = self.start().stdout.readline()
        match = re.search(r"http://127\.0\.0\.1:(\d+)/", first)
        self.assertTrue(match, first)
        self.assertNotIn("?t=", first)
        self.assertEqual(self.get(int(match.group(1)), "/"), 200)


class ReadOnly(unittest.TestCase):
    def test_every_method_that_changes_something_is_refused(self):
        live = Live(self)
        for method in ("POST", "PUT", "DELETE", "PATCH", "OPTIONS"):
            for path in ("/", "/api/snapshot", "/api/write", "/anything"):
                status, headers, _ = live.ask(method, path)
                self.assertEqual(status, 405, "%s %s" % (method, path))
                self.assertEqual(headers["allow"], "GET, HEAD")
        self.assertEqual(live.calls, 0)

    def test_the_handler_has_no_method_but_get_and_head_that_works(self):
        for name in dir(server.Handler):
            if name.startswith("do_"):
                self.assertTrue(name in ("do_GET", "do_HEAD") or getattr(server.Handler, name) is server.Handler.refuse, name)

    def test_the_server_source_opens_no_file_for_writing(self):
        with open(os.path.join(HERE, "mission", "collect.py"), encoding="utf-8") as handle:
            self.assertEqual(re.findall(r"open\([^)]*[\"'][wax+]", handle.read()), [], "collect.py")
        with open(os.path.join(HERE, "mission", "server.py"), encoding="utf-8") as handle:
            source = handle.read()
        self.assertEqual(re.findall(r"open\([^)]*[\"'][wax+]", source), [])
        for name in ("os.remove", "os.unlink", "shutil.", "os.rename", "os.makedirs", "os.mkdir", "subprocess"):
            self.assertNotIn(name, source)

    def test_serving_changes_no_file_in_the_tree(self):
        tmp = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, tmp, True)
        open(os.path.join(tmp, "x.jsonl"), "w").close()
        before = sorted((n, os.stat(os.path.join(tmp, n)).st_mtime_ns) for n in os.listdir(tmp))
        live = Live(self, collect_fn=lambda: collect.snapshot(hours=1, projects=tmp, audit=tmp))
        live.ask("GET", "/api/snapshot")
        live.ask("POST", "/api/snapshot")
        self.assertEqual(before, sorted((n, os.stat(os.path.join(tmp, n)).st_mtime_ns) for n in os.listdir(tmp)))


class Collect(HTMLParser):
    def __init__(self):
        super().__init__()
        self.ids = []
        self.tags = []
        self.attrs = []

    def handle_starttag(self, tag, attrs):
        self.tags.append(tag)
        self.attrs.append((tag, dict(attrs)))
        for name, value in attrs:
            if name == "id":
                self.ids.append(value)


def page_text():
    with open(PAGE, encoding="utf-8") as handle:
        return handle.read()


def page_script():
    return re.search(r"<script>(.*?)</script>", page_text(), re.S).group(1)


class Page(unittest.TestCase):
    def test_the_page_parses_and_has_its_ids(self):
        parser = Collect()
        parser.feed(page_text())
        parser.close()
        for needed in REQUIRED_IDS:
            self.assertIn(needed, parser.ids)
        self.assertEqual(len(parser.ids), len(set(parser.ids)), "duplicate id")
        self.assertIn("title", parser.tags)

    def test_the_page_works_on_a_phone_and_in_both_themes(self):
        parser = Collect()
        parser.feed(page_text())
        metas = [attrs for tag, attrs in parser.attrs if tag == "meta"]
        self.assertTrue(any(m.get("name") == "viewport" and "width=device-width" in m.get("content", "") for m in metas))
        self.assertIn("prefers-color-scheme: dark", page_text())

    def test_the_page_loads_nothing_from_outside(self):
        parser = Collect()
        parser.feed(page_text())
        for tag, attrs in parser.attrs:
            self.assertNotIn("src", attrs, tag)
            self.assertFalse(tag == "link" and attrs.get("rel") == "stylesheet", "external stylesheet")
        self.assertEqual(re.findall(r"https?://", page_text()), [])

    def test_the_page_builds_its_dom_with_text_only(self):
        script = page_script()
        for risky in ("innerHTML", "outerHTML", "insertAdjacentHTML", "document.write", "eval(", "new Function"):
            self.assertNotIn(risky, script)

    def test_the_page_asks_for_the_snapshot_every_five_seconds_with_the_token(self):
        script = page_script()
        self.assertIn("REFRESH_MS = 5000", script)
        self.assertIn("/api/snapshot", script)
        self.assertIn('get("t")', script)


HARNESS = r"""
const vm = require('vm'), fs = require('fs');
const ids = JSON.parse(process.argv[2]), snapshot = JSON.parse(fs.readFileSync(process.argv[3], 'utf8')), code = fs.readFileSync(process.argv[4], 'utf8');
function Node(tag) { this.tagName = String(tag).toUpperCase(); this.children = []; this.className = ''; this.style = {}; this._text = ''; }
Node.prototype.appendChild = function (c) { this.children.push(c); return c; };
Node.prototype.replaceChildren = function () { this.children = Array.prototype.slice.call(arguments); };
Object.defineProperty(Node.prototype, 'textContent', {
  get() { return this._text + this.children.map(c => c.textContent).join(''); },
  set(v) { this._text = String(v); this.children = []; } });
const nodes = {};
ids.forEach(id => { nodes[id] = new Node('div'); });
let asked = [];
const context = {
  console, URLSearchParams, Date, Math, String, Array, Error, isNaN, encodeURIComponent, Promise,
  document: { hidden: false, getElementById: id => nodes[id] || null, createElement: t => new Node(t), createTextNode: s => { const n = new Node('#text'); n._text = s; return n; },
              addEventListener() {} },
  location: { search: process.argv[5] || '' },
  setInterval() { return 1; },
  fetch: url => { asked.push(url); return Promise.resolve({ ok: !process.argv[6], status: process.argv[6] ? 500 : 200, json: () => Promise.resolve(snapshot) }); },
};
vm.runInNewContext(code, context);
setTimeout(() => {
  const out = { asked };
  ids.forEach(id => { out[id] = nodes[id].textContent; });
  out.status_shown = nodes.status.style.display === 'block';
  out.cards = {};
  ['running', 'waiting', 'finished'].forEach(g => { out.cards[g] = nodes['agents-' + g].children.map(c => c.className); });
  const walk = n => [n].concat(...n.children.map(walk));
  out.idle = {};
  ['running', 'waiting', 'finished'].forEach(g => nodes['agents-' + g].children.forEach(c => {
    const idle = walk(c).find(n => /^idle /.test(n._text));
    if (c.children.length) out.idle[c.children[0].textContent] = idle ? idle.className : null; }));
  console.log(JSON.stringify(out));
}, 100);
"""


@unittest.skipUnless(shutil.which("node"), "node is not installed")
class PageRuns(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.tmp, True)
        for name, text in (("harness.js", HARNESS), ("page.js", page_script()), ("snapshot.json", json.dumps(FIXTURE))):
            with open(os.path.join(self.tmp, name), "w", encoding="utf-8") as handle:
                handle.write(text)

    def run_page(self, query="", snapshot=None, fail=False):
        if snapshot is not None:
            with open(os.path.join(self.tmp, "snapshot.json"), "w", encoding="utf-8") as handle:
                json.dump(snapshot, handle)
        ids = json.dumps(re.findall(r'id="([^"]+)"', page_text()))
        run = subprocess.run(["node", os.path.join(self.tmp, "harness.js"), ids, os.path.join(self.tmp, "snapshot.json"),
                              os.path.join(self.tmp, "page.js"), query] + (["fail"] if fail else []), capture_output=True, text=True, timeout=30)
        self.assertEqual(run.returncode, 0, run.stderr)
        return json.loads(run.stdout)

    def test_the_script_is_valid(self):
        run = subprocess.run(["node", "--check", os.path.join(self.tmp, "page.js")], capture_output=True, text=True, timeout=30)
        self.assertEqual(run.returncode, 0, run.stderr)

    def test_it_renders_the_groups_the_header_and_the_pipeline(self):
        out = self.run_page()
        self.assertEqual(out["asked"], ["/api/snapshot"])
        self.assertFalse(out["status_shown"], out["status"])
        self.assertEqual((out["count-running"], out["count-waiting"], out["count-finished"]), ("1", "1", "2"))
        self.assertIn("running one", out["agents-running"])
        self.assertIn("waiting one", out["agents-waiting"])
        self.assertIn("merged abc123", out["agents-finished"])
        self.assertIn("ok b8631bc59", out["ci"])
        self.assertIn("cp 15/64", out["plans"].replace("-plan-final", ""))
        self.assertEqual(out["queue-len"], "1 running, 1 waiting")
        self.assertIn("7f7d47fcc", out["merges"])
        self.assertIn("vkit-merchant", out["branches"])
        self.assertIn("tools/ship.sh x", out["queue"])
        self.assertIn("tools/verify.sh", out["queue"])
        self.assertIn("ctx 800k", out["sessions"])
        self.assertTrue(out["refreshed"].startswith("refreshed"))

    def test_an_idle_queue_and_no_agents_render(self):
        quiet = dict(FIXTURE, agents=[], queue={"held": False, "free": True, "holder": None, "waiters": [], "lines": []})
        out = self.run_page(snapshot=quiet)
        self.assertEqual(out["queue-len"], "empty")
        self.assertEqual((out["count-running"], out["count-waiting"], out["count-finished"]), ("0", "0", "0"))
        self.assertIn("lock free", out["queue"])
        self.assertFalse(out["status_shown"], out["status"])

    def test_idle_colors_and_card_kinds(self):
        out = self.run_page()
        self.assertEqual(out["cards"]["running"], ["card running"])
        self.assertEqual(out["cards"]["waiting"], ["card waiting"])
        self.assertIn("card bad", out["cards"]["finished"])

    def test_idle_turns_amber_at_four_minutes_and_red_at_fifteen(self):
        cards = [card("fresh", "started", 60), card("quiet", "started", 200), card("amber", "started", 300),
                 card("red", "started", 1000), collect.unreadable_card("workflow", "x", "/p/agent-x.jsonl", ValueError("bad"), 1000.0)]
        out = self.run_page(snapshot=dict(FIXTURE, agents=cards))
        self.assertEqual(out["idle"], {"fresh": "", "quiet": "", "amber": "amber", "red": "red", "agent-x.jsonl": None})
        self.assertEqual(out["cards"]["waiting"], ["card waiting"] * 3)
        self.assertEqual(out["cards"]["finished"], ["card bad"])
        self.assertIn("ValueError: bad", out["agents-finished"])
        self.assertFalse(out["status_shown"], out["status"])

    def test_a_first_failure_says_never_refreshed(self):
        out = self.run_page(fail=True)
        self.assertTrue(out["status_shown"])
        self.assertIn("HTTP 500", out["status"])
        self.assertIn("never refreshed", out["refreshed"])

    def test_a_label_with_markup_stays_text(self):
        out = self.run_page()
        self.assertIn("<img src=x onerror=alert(1)>", out["agents-finished"])

    def test_the_token_goes_on_the_snapshot_request(self):
        out = self.run_page("?x=1&t=a%2Bb")
        self.assertEqual(out["asked"], ["/api/snapshot?t=a%2Bb"])


if __name__ == "__main__":
    unittest.main()
