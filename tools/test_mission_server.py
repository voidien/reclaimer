#!/usr/bin/env python3
"""tools/mission/server.py and tools/mission/index.html (Mission Control, 2026-12-03): the server on a free port with a fixture
snapshot (its shape, the 3 s cache, the token under --lan, the host rule, no route that writes), and the page (it parses, has its
element ids, loads nothing from outside, builds the DOM with textContent only, runs on a snapshot in node when node is there).

    python3 tools/test_mission_server.py
"""
import contextlib
import datetime
import gzip
import http.client
import io
import copy
import json
import os
import re
import shutil
import socket
import subprocess
import sys
import tempfile
import threading
import time
import unittest
from html.parser import HTMLParser
from unittest import mock

sys.dont_write_bytecode = True
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT_DIR = os.path.dirname(HERE)
sys.path.insert(0, os.path.join(HERE, "mission"))
sys.path.insert(0, HERE)
import access  # noqa: E402
import collect  # noqa: E402
import nettest  # noqa: E402
import server  # noqa: E402

PAGE = os.path.join(HERE, "mission", "index.html")
REQUIRED_IDS = ("refreshed", "status", "now-lanes", "now-lock", "needs", "box-needs", "needs-title", "branches-box", "health-ci", "health-plans", "last12", "lanes",
                "lanes-older", "cost-note", "older-count", "older-lanes", "problems", "problems-more", "problems-older", "problems-count", "problems-routine", "routine-count", "ov-quick",
                "merges", "branches", "queue", "sessions", "timeline", "timeline-kinds",
                "timeline-count", "view-now", "view-overnight", "nav-now", "nav-overnight", "ov-since", "ov-links", "ov-counts",
                "ov-unshipped", "ov-failed", "ov-problems", "ov-events", "ov-events-count", "sources-box", "sources", "sources-count",
                "view-sections", "nav-sections", "sec-chips", "sec-panel", "now-sections")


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
                 "ci_due": "Full CI: not due: 5 of 10 game-code merges", "last_ci": {"time": "2026-12-03T18:49:30-0600", "sha": "b8631bc598", "result": "ok"},
                 "plans": [{"name": "cp-plan-final", "landed": 15, "total": 64}], "handoffs": []},
    "queue": {"held": True, "free": False, "holder": {"pid": 7, "held_for": "30s", "folder": "~/w11", "command": "tools/ship.sh x"},
              "waiters": [{"pid": 8, "asked_ago": "2m", "folder": "~/w4", "command": "tools/verify.sh"}], "lines": []},
    "timeline": [
        {"time": "2026-12-04T02:59:00Z", "ts": collect.parse_time("2026-12-04T02:59:00Z"), "kind": "merge", "tone": "ok", "text": "Merge x: y", "machine": None, "hash": "7f7d47fcc"},
        {"time": "2026-12-04T02:58:00Z", "ts": collect.parse_time("2026-12-04T02:58:00Z"), "kind": "ci", "tone": "bad", "text": "full CI RED on b8631bc598", "machine": "t14", "hash": None},
        {"time": "2026-12-04T02:57:00Z", "ts": collect.parse_time("2026-12-04T02:57:00Z"), "kind": "heavy", "tone": "ok", "text": "heavy job exit 0 after 6m", "machine": None, "hash": None},
        {"time": "2026-12-04T02:56:00Z", "ts": collect.parse_time("2026-12-04T02:56:00Z"), "kind": "inbox", "tone": "info", "text": "[note] <b>hello</b>", "machine": "t14", "hash": None}],
}


def with_glance(snap):
    """The snapshot with the glance the collector would add (the page draws its summary and lanes from it)."""
    snap = {key: value for key, value in snap.items() if key != "glance"}
    return dict(snap, glance=collect.glance.glance(snap, collect.parse_time))


FIXTURE = with_glance(FIXTURE)


class Live:
    """A server on a free port in a thread, with a counting collector."""

    def __init__(self, test, quiet=True, **options):
        self.calls = 0
        self.lock = threading.Lock()
        self.fail = None
        self.delay = 0.0
        options.setdefault("collect_fn", self.collect)
        inbox_dir = tempfile.mkdtemp()  # never the live inbox in the git common dir
        test.addCleanup(shutil.rmtree, inbox_dir, True)
        options.setdefault("inbox_file", os.path.join(inbox_dir, "events.jsonl"))
        self.server = server.make_server("127.0.0.1", 0, **options)
        self.port = self.server.server_address[1]
        if quiet:
            self.server.RequestHandlerClass.log_message = lambda *args: None
        self.thread = nettest.start(test, self.server)

    def collect(self):
        with self.lock:
            self.calls += 1
        if self.delay:
            threading.Event().wait(self.delay)
        if self.fail:
            raise RuntimeError(self.fail)
        return FIXTURE

    def ask(self, method, path, headers=None):
        connection = http.client.HTTPConnection("127.0.0.1", self.port, timeout=10)
        try:
            connection.request(method, path, headers=headers or {})
            response = connection.getresponse()
            return response.status, dict((k.lower(), v) for k, v in response.getheaders()), response.read()
        finally:
            connection.close()


class NetEdges(unittest.TestCase):
    """tools/mission/nettest.py, the socket edges the Mission Control tests share (mission-test-hygiene)."""

    def free_port(self):
        _, port = nettest.listener(self)
        return port

    def test_a_started_server_answers_at_once_and_its_port_is_closed_after_the_test(self):
        results = {}

        class Case(unittest.TestCase):
            def runTest(case):
                live = Live(case)
                results["port"] = live.port
                results["answering"] = nettest.listening(live.port)
                results["live"] = live
        outcome = unittest.TestResult()
        Case().run(outcome)
        self.assertEqual(outcome.errors + outcome.failures, [])
        self.assertTrue(results["answering"])
        # The server's own socket and thread, not the port number: another job may take the freed port at once (mission-r2-nits).
        self.assertEqual(results["live"].server.socket.fileno(), -1)
        self.assertFalse(results["live"].thread.is_alive())

    def fake_server(self, sock):
        class Fake:
            socket = sock
            server_address = sock.getsockname()

            def shutdown(self):
                pass

            def server_close(self):
                pass
        return Fake()

    def test_stop_fails_for_a_server_that_kept_its_port_open(self):
        sock, port = nettest.listener(self)
        with self.assertRaises(AssertionError):
            nettest.stop(self, self.fake_server(sock))

    def test_stop_fails_while_the_serving_thread_still_runs(self):
        sock, port = nettest.listener(self)
        fake = self.fake_server(sock)
        sock.close()  # the socket let go, the thread did not
        release = threading.Event()
        self.addCleanup(release.set)
        thread = threading.Thread(target=release.wait, daemon=True)
        thread.start()
        with mock.patch.object(thread, "join"):  # the stuck thread is not waited for
            with self.assertRaises(AssertionError):
                nettest.stop(self, fake, thread)

    def test_stop_passes_when_another_job_took_the_freed_port(self):
        # mission-r2-nits: a server that closed passes even if its port number answers again, as it does when another light job binds the
        # freed ephemeral port at once; the old check connected to the port and failed here although the server had closed.
        closed = socket.socket()
        closed.bind(("127.0.0.1", 0))
        port = closed.getsockname()[1]
        fake = self.fake_server(closed)
        closed.close()
        other = socket.socket()
        self.addCleanup(other.close)
        other.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        other.bind(("127.0.0.1", port))
        other.listen(1)
        self.assertTrue(nettest.listening(port))
        nettest.stop(self, fake)

    def test_wait_listening_gives_up_on_a_closed_port(self):
        sock, port = nettest.listener(self)
        sock.close()
        self.assertFalse(nettest.wait_listening(port, seconds=0.2))

    def test_exchange_reads_to_the_close(self):
        sock, port = nettest.listener(self)
        got = []

        def peer():
            connection, _ = sock.accept()
            with connection:
                got.append(connection.recv(100))
                connection.sendall(b"one ")
                connection.sendall(b"two")
        thread = threading.Thread(target=peer, daemon=True)
        thread.start()
        self.assertEqual(nettest.exchange(port, b"ask"), b"one two")
        thread.join(5)
        self.assertEqual(got, [b"ask"])


class Snapshot(unittest.TestCase):
    def test_snapshot_is_json_with_the_collector_shape(self):
        live = Live(self)
        status, headers, body = live.ask("GET", "/api/snapshot")
        self.assertEqual(status, 200)
        self.assertTrue(headers["content-type"].startswith("application/json"))
        data = json.loads(body)
        self.assertEqual(data["agents"][0]["label"], "running one")
        self.assertEqual(set(data), {"generated", "hours", "agents", "sessions", "pipeline", "queue", "timeline", "glance"})

    def test_the_real_collector_answers_with_its_keys(self):
        tmp = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, tmp, True)
        live = Live(self, collect_fn=lambda: collect.snapshot(hours=1, projects=tmp, repo=tmp, audit=tmp, inbox=os.devnull, joblog=os.devnull))
        status, _, body = live.ask("GET", "/api/snapshot")
        self.assertEqual(status, 200)
        data = json.loads(body)
        self.assertEqual(set(data), {"generated", "hours", "agents", "sessions", "pipeline", "queue", "timeline", "glance", "live_work", "sources", "sections"})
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
        data = nettest.exchange(live.port, b"HEAD /api/snapshot HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n")
        self.assertTrue(data.endswith(b"\r\n\r\n"), data[-80:])

    def test_unknown_paths_and_traversal_are_404(self):
        live = Live(self)
        for path in ("/nope", "/api/", "/../server.py", "/tools/mission/server.py", "/%2e%2e/server.py", "/index.html/x"):
            self.assertEqual(live.ask("GET", path)[0], 404, path)
        self.assertEqual(live.calls, 0)


def busy_day():
    """A snapshot with a running lane that started 20 h ago, seven lanes that ended 1 to 7 h ago and two that ended 14 and 20 h ago,
    each agent with a long tool argument, a raw field the page never draws and a full result."""
    def agent(name, hours_ago, state="finished", **extra):
        ended = "2026-12-04T%02d:00:00Z" % (3 - hours_ago) if hours_ago <= 3 else \
            "2026-12-03T%02d:00:00Z" % (27 - hours_ago)
        return card("build:" + name, state, 60, slug=name, source="workflow", run="wf_" + name, workflow="lane-" + name,
                    last_activity=ended, started=ended, session="s" * 200, turns=40, last_tool_arg="x" * 1000,
                    result={"merged": False, "commit": "abc1234", "summary": "did " + name, "keys": ["k" * 50] * 5,
                            "first_problem": "p" * 300, "problems": ["The owner must pick for " + name, "Not shipped, as asked."]},
                    **extra)
    agents = [agent("live", 20, state="started")] + [agent("near%d" % hours, hours) for hours in range(1, 8)] + \
        [agent("old14", 14), agent("old20", 20)]
    timeline = [{"time": "2026-12-04T02:00:00Z", "ts": collect.parse_time("2026-12-04T02:00:00Z"), "kind": "agent-finished",
                 "tone": "ok", "text": "t" * 900, "machine": None, "hash": None, "agent": {"label": "build:near1", "summary": "z" * 500},
                 "status": "0", "file": "/x"}]
    return with_glance(dict(FIXTURE, agents=agents, timeline=timeline))


LONG_TITLE = ("Ships, the helm keeps its target through a reload and a dimension change, and the screen names the target in words; " * 3)[:305]


def note_group(total, exact, tracked=True):
    """One kind of a section's notes as collect.note_group gives it: `exact` of `total` rows placed exactly, 10 shown."""
    rows = [{"title": "A problem or idea title %d that is about as long as a real one is" % number, "text": "word " * 120,
             "source": "known issue", "ref": "note-%d" % number, "how": "exact" if number < exact else "guessed"} for number in range(min(total, 10))]
    return {"tracked": tracked, "exact": exact, "guessed": total - exact, "total": total, "rows": rows}


def busy_day_sections():
    """busy_day with the sections of the real map, each with a merge list and plans, six folders at work, two in each of three sections (what collect.collect_sections
    gives: the whole answer in `sections`, its slim view in the glance), as a busy day would carry."""
    import glance
    import sections
    order = sections.load_map().order
    labels = {sec["id"]: sec["label"] for sec in sections.load_map().sections}
    groups = {sec["id"]: sec["group"] for sec in sections.load_map().sections}
    worlds = {sec["id"]: sec["world"] for sec in sections.load_map().sections}
    by_id = {}
    for sid in order:
        by_id[sid] = {"id": sid, "label": labels[sid], "group": groups[sid], "world": worlds[sid], "cuts_across": sid == "perf", "landed_7d": 40, "landed_30d": 180,
                      "moves_30d": 3, "last_landed_at": "2026-12-04T02:00:00Z", "waiting_ci": 4, "verified_recent": 176, "ci_unknown": 0,
                      "not_looked": 6, "other_count": 9,
                      "landed": [{"sha": "abcdef012", "time": "2026-12-04T02:00:00Z", "title": "A merge title that is fairly long to be like a real one " + sid,
                                  "how": "paths", "tags": [], "shared_with": [], "ci": "green", "look": "n/a"}] * 15,
                      "planned": [{"slug": "p-%d" % number, "title": "Planned %d" % number} for number in range(20)],
                      "live": [{"tree": "reclaimer-w%d" % number, "branch": "feature-%s-%d" % (sid, number), "slug": "feature-%s-%d" % (sid, number),
                                "label": "A lane of work", "agents": ["agent-%d" % number], "how": "paths", "shared_with": []}
                               for number in range(2 if sid in ("ships", "tooling", "ui") else 0)]}
    # ships carries a 305-character merge title and plan title, and live lanes started by known agents; a red full run came after the green one
    by_id["ships"]["landed"] = [dict(by_id["ships"]["landed"][0], title=LONG_TITLE, slug="ships-long-title")] + by_id["ships"]["landed"][1:]
    by_id["ships"]["planned"][0] = {"slug": "ships-long-plan", "title": LONG_TITLE, "ready": True}
    for number, item in enumerate(by_id["ships"]["live"]):
        item["agents"] = ["build:live" if number == 0 else "build:near1"]
        item["label"] = "Helm keeps its target" if number == 0 else LONG_TITLE
    # the notes (mission-section-ideas): ships has 2 exact and 1 guessed problem, 5 exact and 3 guessed ideas, each row's text long as a
    # real one; perf has no known-issue area; every other section has 10 rows of each kind shown of 30
    for sid in order:
        by_id[sid]["notes"] = {kind: note_group(30, 20, sid != "perf" or kind != "broken") for kind in ("broken", "planned", "ideas")}
    by_id["ships"]["notes"] = {"broken": note_group(3, 2), "planned": note_group(0, 0), "ideas": note_group(8, 5)}
    notes = {"ok": True, "stray_headings": [],
             "any_area": {"total": 13, "rows": [{"title": "Earth: A crash can lose a Spire's sector claim", "section": "earth", "ref": "L181",
                                                 "area": "Can strand a player or lose items (any area)"}] * 10},
             "next": {"total": 2, "rows": [{"title": "Levelling a held body waits on the owner's own flight"}, {"title": "The T14 runs only the full CI"}]}}
    for sid in order:  # the Earlier fold (mission-section-history): five weeks, then two months
        by_id[sid]["history"] = {"weeks": [{"key": key, "count": 30 + number} for number, key in
                                           enumerate(("2026-11-23", "2026-11-16", "2026-11-09", "2026-11-02", "2026-10-26"))],
                                 "months": [{"key": "2026-09", "count": 1}, {"key": "2025-12", "count": 2}]}
    for sid in order:  # the problems found and fixed each week (mission-issue-trend): the 8 weeks the fold lists
        by_id[sid]["issue_trend"] = {"found_7d": 3, "fixed_7d": 5, "weeks": [{"key": key, "found": 3, "fixed": 2} for key in (
            "2026-11-30", "2026-11-23", "2026-11-16", "2026-11-09", "2026-11-02", "2026-10-26", "2026-10-19", "2026-10-12")]}
    data = {"ok": True, "error": None, "tip": "f" * 40, "order": order, "by_id": by_id, "rev": "0123456789abcdef", "notes": notes,
            "link_words": sections.load_map().link_words(),
            "unplaced": [{"tree": "reclaimer-w9", "branch": "x", "slug": "x", "label": "Nothing yet", "agents": [], "why": "has changed nothing the map reads yet"}]}
    day = busy_day()
    day["pipeline"] = dict(day["pipeline"], green={"sha": "b8631bc5981234", "time": "2026-12-03T18:00:00Z", "source": "run log",
                                                   "last_red": {"sha": "c0ffee1234567", "time": "2026-12-04T01:00:00Z", "source": "inbox"}})
    day["sections"] = data
    day["glance"] = dict(day["glance"], **glance.section_view(data))
    return day


class SectionsSlim(unittest.TestCase):
    """The sections in the slim snapshot (mission-sections-collect): the whole answer stays out of it, the summary stays small."""

    def test_the_whole_answer_stays_in_the_cache_and_the_page_gets_the_summary(self):
        full = busy_day_sections()
        page = server.page_view(full)
        self.assertNotIn("sections", page)
        self.assertIn("sections", full)
        view = page["glance"]["sections"]
        self.assertEqual(len(view), 17)
        self.assertEqual(page["glance"]["sections_rev"], "0123456789abcdef")
        self.assertEqual(len(page["glance"]["sections_unplaced"]), 1)

    def test_the_summary_is_under_4_kb_for_every_section(self):
        glance = server.page_view(busy_day_sections())["glance"]
        size = len(json.dumps({key: glance[key] for key in ("sections", "sections_unplaced", "sections_rev")}, separators=(",", ":")))
        self.assertLess(size, 4096, "the summary of the 17 sections is %d bytes" % size)

    def test_a_snapshot_with_no_sections_pages_as_before(self):
        page = server.page_view(busy_day())
        self.assertNotIn("sections", page)


def section_entry(**counts):
    """One section's entry as collect.collect_sections gives it, empty but for `counts`."""
    base = {"landed": [], "landed_7d": 0, "landed_30d": 0, "moves_30d": 0, "last_landed_at": None, "live": [], "planned": [], "waiting_ci": 0,
            "verified_recent": 0, "ci_unknown": 0, "not_looked": 0, "other_count": 0, "doc_check": None}
    base.update(counts)
    return base


GREEN = {"sha": "b8631bc5981234", "time": "2026-12-03T18:00:00Z", "source": "run log", "last_red": None}
RED = dict(GREEN, last_red={"sha": "c0ffee1234567", "time": "2026-12-04T01:00:00Z", "source": "inbox"})


class SectionWords(unittest.TestCase):
    """tools/mission/words.py (mission-section-page): the fixed sentences of the section panel, their counts and the plain-English lint."""

    @classmethod
    def setUpClass(cls):
        import sections
        import words
        cls.words, cls.smap = words, sections.load_map()
        cls.day = busy_day_sections()

    def texts(self, lines):
        return [item["text"] for item in lines]

    def test_plurals_for_one_none_and_many(self):
        words, sec = self.words, self.smap.by_id["ships"]
        said = {number: self.texts(words.unverified_lines(sec, section_entry(landed_7d=number, waiting_ci=number, not_looked=number), GREEN, True))
                for number in (0, 1, 2)}
        self.assertEqual(said[0], ["0 changes landed in the 7 days before today; 0 landed after the last full test run that passed."])
        self.assertEqual(said[1][0], "1 change landed in the 7 days before today; 1 landed after the last full test run that passed.")
        self.assertEqual(said[1][1], "Of its changes in the last 30 days, 1 that changes the screen was not looked at in a client.")
        self.assertEqual(said[2][1], "Of its changes in the last 30 days, 2 that change the screen were not looked at in a client.")
        day = words.day_words(words.parse_time(GREEN["time"]))
        for number, form in ((0, "were"), (1, "was"), (2, "were")):
            self.assertEqual(self.texts(words.verified_lines(sec, section_entry(verified_recent=number), GREEN, True)),
                             ["The last full test run that passed was on %s; %d of Ships' changes in the last 30 days %s in it." % (day, number, form)])
        planned = [{"slug": "p-%d" % n, "title": "Plan %d" % n, "ready": n == 0} for n in range(2)]
        self.assertEqual(self.texts(words.planned_lines(section_entry(planned=planned[:1])))[0], "1 change planned for it is not built yet; 1 can start now.")
        self.assertEqual(self.texts(words.planned_lines(section_entry(planned=planned)))[0], "2 changes planned for it are not built yet; 1 can start now.")
        self.assertEqual(self.texts(words.planned_lines(section_entry())), ["No planned change is waiting for it."])
        facts = {"code": 1, "dirs": 1, "java": True, "files": 3, "doc_title": None}
        self.assertEqual(self.texts(words.now_lines(sec, facts))[1:], ["It is built from 1 code file in 1 package.", "It has no design notes of its own."])
        facts = {"code": 412, "dirs": 9, "java": False, "files": 500, "doc_title": "Ships, stations and addons"}
        self.assertEqual(self.texts(words.now_lines(sec, facts))[1:], ["It is built from 412 code files in 9 folders.",
                                                                       'Its design notes are "Ships, stations and addons".'])
        self.assertEqual(self.texts(words.now_lines(sec, dict(facts, code=0, files=2, dirs=1)))[1], "It holds 2 files in 1 folder.")

    def test_a_section_whose_design_notes_lag_gets_an_amber_mark_and_the_day_of_the_full_run(self):
        words = self.words
        stale = {"merges": 20, "untouched": 14, "window": 20, "limit": 14, "stale": True}
        found = words.build(dict(self.day, sections=dict(self.day["sections"], by_id=dict(
            self.day["sections"]["by_id"], ships=dict(self.day["sections"]["by_id"]["ships"], doc_check=stale),
            held=dict(self.day["sections"]["by_id"]["held"], doc_check=dict(stale, untouched=13, stale=False))))), "ships", self.smap)
        text = "Its design notes may be out of date: 14 of its last 20 code changes did not touch them."
        self.assertEqual(found["marks"][0], text)
        self.assertEqual(found["header"]["doc_stale"], {"tone": "amber", "text": text})
        self.assertEqual(found["header"]["ci_covered_at"], GREEN["time"], "the section the full run checks says when it passed")
        self.assertEqual(found["details"]["doc_check"], stale, "the counts are behind the details tap")
        self.assertNotIn("docs/", text, "doc names stay in the details")
        self.assertEqual(words.plain_problems(text), [])
        self.assertIn("docs/design/ships-and-stations.md", found["details"]["design_docs"])
        held = words.build(dict(self.day, sections=dict(self.day["sections"], by_id=dict(
            self.day["sections"]["by_id"], held=dict(self.day["sections"]["by_id"]["held"], doc_check=dict(stale, untouched=13, stale=False))))), "held", self.smap)
        self.assertIsNone(held["header"]["doc_stale"])
        self.assertFalse(any("design notes may" in mark for mark in held["marks"]))
        self.assertIsNone(words.build(self.day, "tooling", self.smap)["header"]["ci_covered_at"], "a section the full run does not check has no day")
        self.assertEqual(words.possessive("Ships"), "Ships'")
        self.assertEqual(words.possessive("Held"), "Held's")

    def test_the_game_tests_a_section_holds_are_said_in_plain_words(self):
        words, sec = self.words, self.smap.by_id["ships"]
        found = {"ok": True, "sha": GREEN["sha"], "tests": 80, "restart_pairs": 4, "generated": 1,
                 "classes": [{"name": "Hull %d" % n, "tests": n, "restart_pairs": 0, "generated": False} for n in range(1, 8)]}
        said = words.verified_lines(sec, section_entry(verified_recent=3, gametests=found), GREEN, True)
        day = words.day_words(words.parse_time(GREEN["time"]))
        self.assertEqual(self.texts(said)[1], "About 84 game tests for %s passed in the last full test run (%s), 4 of them across a restart." % (sec["label"], day))
        self.assertEqual([item["text"] for item in said if item.get("row")], ["Hull 7: 7 tests", "Hull 6: 6 tests", "Hull 5: 5 tests", "Hull 4: 4 tests", "Hull 3: 3 tests"])
        self.assertIn("And 2 more groups of tests.", self.texts(said))
        self.assertIn("It also has generated showcase tests, which are not counted.", self.texts(said))
        for item in said:
            self.assertEqual(words.plain_problems(item["text"], item["quoted"]), [], item["text"])
        one = words.gametest_lines(sec, section_entry(gametests=dict(found, tests=1, restart_pairs=0, classes=[], generated=0)), 0)
        self.assertEqual(self.texts(one)[0][:25], "About 1 game test for Shi")
        none = self.smap.by_id["tooling"]
        self.assertEqual(self.texts(words.gametest_lines(none, section_entry(gametests=dict(found, tests=0, restart_pairs=0, classes=[], generated=0)), 0)),
                         ["No game test is mapped to Tooling."])
        self.assertEqual(self.texts(words.gametest_lines(sec, section_entry(gametests=dict(found, ok=False)), 0)),
                         ["The game tests of %s could not be counted just now." % sec["label"]])
        self.assertEqual(words.gametest_lines(sec, section_entry(), 0), [], "an older snapshot has no count and says nothing")
        seen = self.texts(words.verified_lines(sec, section_entry(looked_seen=2), GREEN, True))
        self.assertEqual(seen[-1], "2 of its changes that change the screen were looked at in a client.")

    def test_a_red_run_after_the_green_one_is_said_and_never_called_untested(self):
        words, sec = self.words, self.smap.by_id["ships"]
        said = self.texts(words.unverified_lines(sec, section_entry(landed_7d=9, waiting_ci=3), RED, True))
        red_day = words.day_words(words.parse_time(RED["last_red"]["time"]))
        self.assertEqual(said, ["9 changes landed in the 7 days before today; 3 landed after the last full test run that passed.",
                                "The run on %s failed." % red_day])
        for text in said:
            self.assertNotIn("been through", text, "a merge a failed run covered did go through a full test run")
        self.assertEqual(len(words.unverified_lines(sec, section_entry(landed_7d=9, waiting_ci=3), GREEN, True)), 1, "no failed run, no line")
        no_green = self.texts(words.verified_lines(sec, section_entry(ci_unknown=4), None, True))
        self.assertEqual(no_green, ["No full test run is recorded as passed yet, so none of its changes are counted as tested by one."])

    def test_a_section_the_full_run_does_not_check_says_so(self):
        words = self.words
        self.assertFalse(words.checked_by_full_run(self.smap, "tooling"))
        for sid in ("ships", "world", "tests", "other", "ui"):
            self.assertTrue(words.checked_by_full_run(self.smap, sid), sid)
        sec = self.smap.by_id["tooling"]
        self.assertEqual(self.texts(words.verified_lines(sec, section_entry(verified_recent=5), RED, False)),
                         ["The full test run does not check Tooling; every change passed its own checks before it landed."])
        self.assertEqual(self.texts(words.unverified_lines(sec, section_entry(landed_7d=2, waiting_ci=2), RED, False)),
                         ["2 changes landed in the 7 days before today."], "no test-run clause and no failed run for a section it does not check")
        found = words.build(self.day, "tooling", self.smap)
        self.assertIn("Not in the full test run", found["marks"])

    def test_a_section_the_full_run_does_not_check_but_holds_game_tests_says_only_those_are_checked(self):
        words, sec = self.words, self.smap.by_id["tooling"]
        tests = {"ok": True, "sha": GREEN["sha"], "tests": 7, "restart_pairs": 0, "classes": [{"name": "PerfScenes", "tests": 7}]}
        texts = self.texts(words.verified_lines(sec, section_entry(gametests=tests), GREEN, False))
        self.assertEqual(texts[0], "The full test run checks only Tooling's game tests; its other changes passed their own checks before they landed.")
        self.assertNotIn("does not check", " ".join(texts), "never 'does not check' beside a count of its tests that passed in it")
        self.assertTrue(texts[1].startswith("About 7 game tests for Tooling passed in the last full test run"), texts)
        none = dict(tests, tests=0, classes=[])
        self.assertEqual(self.texts(words.verified_lines(sec, section_entry(gametests=none), GREEN, False))[0],
                         "The full test run does not check Tooling; every change passed its own checks before it landed.")

    def test_the_numbers_are_the_datas(self):
        found = self.words.build(self.day, "ships", self.smap)
        entry = self.day["sections"]["by_id"]["ships"]
        group = {item["key"]: [line["text"] for line in item["lines"]] for item in found["groups"]}
        self.assertEqual([item["key"] for item in found["groups"]], ["now", "verified", "unverified", "broken", "active", "planned", "ideas"])
        self.assertIn("; %d of Ships' changes in the last 30 days" % entry["verified_recent"], group["verified"][0])
        self.assertTrue(group["unverified"][0].startswith("%d changes landed" % entry["landed_7d"]))
        self.assertIn("; %d landed after" % entry["waiting_ci"], group["unverified"][0])
        self.assertIn(", %d that change the screen" % entry["not_looked"], group["unverified"][2])
        self.assertTrue(group["planned"][0].startswith("%d changes planned" % len(entry["planned"])))
        self.assertEqual(group["planned"][-1], "And %d more." % (len(entry["planned"]) - self.words.PLANNED_SHOWN))
        self.assertEqual(len(group["active"]), len(entry["live"]))
        self.assertEqual((found["header"]["landed_7d"], found["header"]["landed_30d"], found["header"]["live"]),
                         (entry["landed_7d"], entry["landed_30d"], len(entry["live"])))
        self.assertIn("%d changes placed by a guess" % entry["other_count"], found["marks"])

    def test_a_live_lane_has_its_start_for_the_browser_to_age(self):
        found = self.words.build(self.day, "ships", self.smap)
        active = next(item for item in found["groups"] if item["key"] == "active")["lines"]
        started = {card["id"]: card["started"] for card in self.day["agents"]}
        self.assertEqual(active[0]["text"], 'A lane is working on "Helm keeps its target" right now (started {age:a1} ago).')
        self.assertEqual(active[0]["ages"], {"a1": started["build:live"]})
        self.assertEqual(active[1]["ages"], {"a2": started["build:near1"]})
        self.assertLessEqual(len(active[1]["quoted"][0]), 70, "a 305-character title is cut")
        self.assertEqual(self.words.fill_ages("started {age:a1} ago", {"a1": "2026-12-04T02:00:00Z"}, self.words.parse_time("2026-12-04T02:20:00Z")),
                         "started 20 min ago")
        self.assertEqual(self.texts(self.words.active_lines(section_entry(), {})), ["No lane is working on it right now."])

    def test_every_sentence_of_every_section_is_plain_on_a_busy_day_and_an_empty_one(self):
        slugs = self.words.known_slugs(self.day["sections"]) | {"ships-long-title", "feature-ships-0"}
        empty = dict(self.day, sections=dict(self.day["sections"], by_id={sid: section_entry() for sid in self.day["sections"]["by_id"]}))
        facts = {"code": 12, "dirs": 2, "java": True, "files": 20, "doc_title": "Ships, stations and addons"}
        for snap in (self.day, empty):
            for sid in self.smap.order:
                found = self.words.build(snap, sid, self.smap)
                lines = self.words.all_lines(found) + self.words.now_lines(self.smap.by_id[sid], facts)
                for item in lines:
                    self.assertEqual(self.words.plain_problems(item["text"], item["quoted"], slugs), [], (sid, item["text"]))
                for mark in found["marks"]:
                    self.assertEqual(self.words.plain_problems(mark, (), slugs), [], (sid, mark))
                self.assertNotIn("ships-long-title", json.dumps(found["groups"]), "slugs stay in the details")
                self.assertNotIn("b8631bc", json.dumps(found["groups"]).replace("ci:b8631bc5", ""), "hashes stay in the details")

    def test_the_lint_refuses_what_is_not_plain(self):
        lint, slugs = self.words.plain_problems, {"mission-section-page", "stowage"}
        self.assertEqual(lint("The run on origin and HEAD passed; stowage is a word."), [])
        self.assertEqual(lint("started {age:a1} ago"), [])
        self.assertEqual(lint("A well-known step-by-step look -- in i18n, at 4-5 ships"), [], "a hyphenated word, a dash and i18n are plain")
        self.assertEqual(lint('Its design notes are "a/b".', ["a/b"]), [], "a quoted title is taken out first")
        for text, problem in (("on b8631bc598", "a hex run"), ("the mission-section-page work", "the slug mission-section-page"),
                              ("tools/ship.sh", "a path"), ("ahead of origin/main", "a path"), ("HEAD~3", "a path"),
                              ("reads words.py", "a file extension"), ("a note.md", "a file extension"), ("a `code` span", "a backtick or a brace"),
                              ("a {brace}", "a backtick or a brace"), ("An item carrying kept_unread", "a code name"),
                              ("known issues --answers DIR", "a flag"), ("holds i089 and", "a row id"), ("see n1204e-idea-mission-gzip", "a row id"),
                              ("the ap-speed-cap row", "a row id"), ("approved-ideas, Build it", "a file's name")):
            self.assertIn(problem, lint(text, (), slugs), text)

    def test_a_panel_is_cut_to_30_kb_details_first(self):
        big = copy.deepcopy(self.day)
        entry = big["sections"]["by_id"]["ships"]
        entry["landed"] = [dict(row, title="t" * 2000) for row in entry["landed"]] * 4
        entry["planned"] = [dict(item, title="p" * 1500) for item in entry["planned"]] * 5
        body = self.words.fit(self.words.build(big, "ships", self.smap))
        self.assertLessEqual(len(body), self.words.BODY_LIMIT)
        data = json.loads(body)
        self.assertTrue(data["details"]["cut"])
        self.assertEqual([item["key"] for item in data["groups"]], ["now", "verified", "unverified", "broken", "active", "planned", "ideas"])

    def test_broken_counts_exact_problems_and_says_so_for_none_and_no_source(self):
        words, ships = self.words, self.smap.by_id["ships"]
        group = lambda total, exact, tracked=True: {"broken": note_group(total, exact, tracked)}
        said = lambda notes, sec=ships: self.texts(words.broken_lines(sec, notes))[0]
        self.assertEqual(said(group(2, 2)), "2 known problems are open.")
        self.assertEqual(said(group(1, 1)), "1 known problem is open.")
        self.assertEqual(said(group(3, 2)), "2 known problems are open. 1 more was matched by keyword and may be wrong.")
        self.assertEqual(said(group(0, 0)), "No known problems are open.")
        self.assertEqual(said(group(2, 0)), "No known problems are open. 2 were matched by keyword and may be wrong.")
        self.assertEqual(said(group(0, 0, False), self.smap.by_id["tooling"]), "Problems are not tracked for Tooling.")
        self.assertEqual(said({"broken": None}), "The known problems could not be read.")
        rows = words.broken_lines(ships, group(3, 2))
        self.assertEqual([item.get("row", False) for item in rows], [False, True, True, True], "one row for each problem, after the count")
        self.assertEqual(rows[1]["text"], "A problem or idea title 0 that is about as long as a real one is")

    def test_ideas_and_approved_ideas_in_words(self):
        words = self.words
        ideas = lambda total, exact: self.texts(words.ideas_lines({"ideas": note_group(total, exact)}))
        self.assertEqual(ideas(8, 5)[0], "5 ideas wait for later; 3 more were matched by keyword and may be wrong.")
        self.assertEqual(ideas(1, 1)[0], "1 idea waits for later.")
        self.assertEqual(ideas(0, 0), ["No idea waits for it."])
        self.assertEqual(ideas(30, 20)[-1], "And 20 more.", "10 rows are shown, the rest counted")
        self.assertEqual(len(ideas(30, 20)), 12)
        approved = lambda total, exact: self.texts(words.approved_lines({"planned": note_group(total, exact)}))
        self.assertEqual(approved(0, 0), [], "no approved idea adds nothing to Planned")
        self.assertEqual(approved(3, 2)[0], "2 ideas are approved and wait to be built. 1 more was matched by keyword and may be wrong.")
        self.assertEqual(approved(1, 0)[0], "No approved idea is placed here for sure; 1 was matched by keyword and may be wrong.")
        found = words.build(self.day, "ships", self.smap)
        self.assertEqual([line["text"] for line in found["groups"][-1]["lines"]][0], "5 ideas wait for later; 3 more were matched by keyword and may be wrong.")
        self.assertEqual(len(found["details"]["notes"]), 3 + 8, "every row's whole text is behind Details")

    def test_the_busiest_panel_is_under_30_kb(self):
        for sid in self.smap.order:
            self.assertLess(len(self.words.fit(self.words.build(self.day, sid, self.smap))), 30 * 1024, sid)


@unittest.skipUnless(subprocess.run(["git", "-C", ROOT_DIR, "rev-parse", "--verify", "-q", "origin/main"], capture_output=True).returncode == 0,
                     "origin/main is not there")
class SectionWordsRealData(unittest.TestCase):
    """Every sentence of every section built from origin/main (read only: git log and ls-tree) passes the lint."""

    def test_every_sentence_built_from_origin_main_is_plain(self):
        import sections
        import words
        smap = sections.load_map()
        data = collect.collect_sections(collect.ROOT, {"green": GREEN, "plans": []}, [], time.time())
        self.assertTrue(data["ok"], data["error"])
        facts = words.section_facts(collect.ROOT, data["tip"], smap)
        self.assertEqual(set(facts), set(smap.order))
        self.assertGreater(facts["ships"]["code"], 0)
        slugs = words.known_slugs(data)
        snap = {"sections": data, "pipeline": {"green": RED}, "agents": []}
        for sid in smap.order:
            found = words.panel(smap.by_id[sid], data["by_id"][sid], RED, words.checked_by_full_run(smap, sid), facts[sid], {}, slugs)
            for item in words.all_lines(found):
                self.assertEqual(words.plain_problems(item["text"], item["quoted"], slugs), [], (sid, item["text"]))
            self.assertIsNotNone(words.build(snap, sid, smap))


class SectionRoute(unittest.TestCase):
    """/api/section?id=ID: a section's panel, read on open, kept for each sections_rev."""

    def setUp(self):
        self.live = Live(self, token="s3cret-key-0123456", lan=True, collect_fn=busy_day_sections, repo="/nonexistent")

    def test_it_answers_a_section_with_the_key_in_group_order(self):
        status, headers, body = self.live.ask("GET", "/api/section?id=ships&t=s3cret-key-0123456")
        self.assertEqual(status, 200)
        self.assertIn("application/json", headers["content-type"])
        data = json.loads(body)
        self.assertEqual(set(data), {"id", "rev", "header", "marks", "groups", "earlier", "trend", "details", "summary"})
        self.assertEqual(data["header"]["name"], "Ships, stations & Sable")
        self.assertEqual(data["rev"], "0123456789abcdef")
        self.assertLess(len(body), 30 * 1024)
        self.assertEqual(self.live.ask("HEAD", "/api/section?id=ships&t=s3cret-key-0123456")[0], 200)

    def test_the_panel_says_the_weeks_problems_and_folds_one_sentence_per_week(self):
        data = json.loads(server.section_answer(busy_day_sections(), "ships", {})[1])
        broken = [item["text"] for item in next(group for group in data["groups"] if group["key"] == "broken")["lines"]]
        self.assertEqual(broken[1], "In the 7 days before today 3 problems were found and 5 fixed.", "right after the count of open problems")
        self.assertEqual(len(data["trend"]), 8)
        self.assertEqual(data["trend"][0]["text"], "Week of 30 November: 3 problems found, 2 fixed.")
        self.assertNotIn("%", json.dumps(data["trend"]))

    def test_it_needs_the_key_under_lan(self):
        for path in ("/api/section?id=ships", "/api/section?id=ships&t=wrong"):
            status, _, body = self.live.ask("GET", path)
            self.assertEqual(status, 403, path)
            self.assertNotIn(b"Ships", body)

    def test_an_unknown_id_is_404_json(self):
        for query in ("id=nope", "id=", "", "id=../ships", "id=Ships"):
            status, headers, body = self.live.ask("GET", "/api/section?" + query + "&t=s3cret-key-0123456")
            self.assertEqual(status, 404, query)
            self.assertEqual(json.loads(body), {"error": "no section with that id"})

    def test_a_bad_period_is_404_json(self):
        for query in ("id=ships&week=", "id=ships&week=2026-11-31", "id=ships&month=2026-1", "id=ships&week=2026-11-23&month=2026-09",
                      "id=nope&week=2026-11-23", "id=ships&week=2026-11-23&week=2026-11-16"):
            status, headers, body = self.live.ask("GET", "/api/section?" + query + "&t=s3cret-key-0123456")
            self.assertEqual(status, 404, query)
            self.assertEqual(json.loads(body), {"error": "no such period in that section"})
        self.assertEqual(self.live.ask("GET", "/api/section?id=ships&week=2026-11-23")[0], 403, "a period needs the key too")

    def test_the_panel_says_each_period_in_one_sentence(self):
        data = json.loads(server.section_answer(busy_day_sections(), "ships", {})[1])
        self.assertEqual([item["text"] for item in data["earlier"]],
                         ["Week of 23 November: 30 changes.", "Week of 16 November: 31 changes.", "Week of 9 November: 32 changes.",
                          "Week of 2 November: 33 changes.", "Week of 26 October: 34 changes.", "September 2026: 1 change.", "December 2025: 2 changes."])
        self.assertEqual([(item["kind"], item["key"]) for item in data["earlier"]][-1], ("month", "2025-12"))
        import words
        self.assertEqual(words.period_words("week", "2025-12-29", today=__import__("datetime").date(2026, 12, 4)), "Week of 29 December 2025",
                         "a week of another year says its year")
        self.assertIsNone(words.period_words("week", "2026-02-30"))

    def test_the_route_is_known(self):
        self.assertEqual(server.route("/api/section"), "section")
        self.assertIsNone(server.route("/api/section/ships"))

    def test_a_panel_is_built_once_for_each_rev(self):
        import words
        built = []
        real = words.build

        def counting(*args, **kwargs):
            built.append(args[1])
            return real(*args, **kwargs)
        words.build = counting
        self.addCleanup(setattr, words, "build", real)
        memo, day = {}, busy_day_sections()
        first = server.section_answer(day, "ships", memo)
        self.assertEqual(server.section_answer(day, "ships", memo), first)
        self.assertEqual(built, ["ships"])
        day["sections"] = dict(day["sections"], rev="fedcba9876543210")
        status, body = server.section_answer(day, "ships", memo)
        self.assertEqual((status, built), (200, ["ships", "ships"]), "a new rev builds the panel again")
        self.assertEqual(json.loads(body)["rev"], "fedcba9876543210")
        day["pipeline"]["green"] = dict(day["pipeline"]["green"], last_red=None)
        server.section_answer(day, "ships", memo)
        self.assertEqual(len(built), 2, "the key is the page's own rev (a failed run is in it, collect.collect_sections), nothing more")
        self.assertEqual(server.section_answer(busy_day(), "ships", {})[0], 503, "a snapshot with no sections")


PROBLEM_TITLE = "A problem or idea title 1 that is about as long as a real one is"


def summary_day(new=2, open_issues=11, keys=None):
    """busy_day_sections with Ships' merges told apart (each its own sha, `new` of them after 4 December 00:00, the rest on 3 December,
    none through a full run yet), `open_issues` exact known problems and every problem's key listed (collect.note_group)."""
    day = busy_day_sections()
    ships = day["sections"]["by_id"]["ships"]
    ships["landed"] = [dict(row, sha="%02dabcdef0" % number, slug="ships-%d" % number, ci="waiting",
                            time="2026-12-04T03:%02d:00Z" % number if number < new else "2026-12-03T10:00:00Z")
                       for number, row in enumerate(ships["landed"])]
    ships["notes"] = dict(ships["notes"], broken=dict(note_group(open_issues + 2, open_issues),
                                                      keys=keys if keys is not None else ["note-%d" % number for number in range(open_issues + 2)]))
    return day


def stored_summary(**changes):
    """A paragraph as summaries.store_batch keeps it, written at 4 December 00:00 from the records at eeee...: a count, a problem, an
    older change that had not been through a full run, and a plan."""
    record = {"section": "ships",
              "sentences": [{"text": 'Ships has 9 known problems open, among them "%s".' % PROBLEM_TITLE, "cites": ["n:open_issues", "ki:note-1"]},
                            {"text": 'The change "Old helm" of 3 December 2026 has not yet been through a full test run.', "cites": ["m:05abcdef"]},
                            {"text": 'The work "Planned 3" is planned for Ships after the helm.', "cites": ["plan:k/p-3"]}],
              "cited_values": {"n:open_issues": {"value": 9, "date": "2026-12-04"},
                               "ki:note-1": {"title": PROBLEM_TITLE, "date": None, "flags": {}},
                               "m:05abcdef": {"title": "Old helm", "date": "2026-12-03", "flags": {"ci": False}},
                               "plan:k/p-3": {"title": "Planned 3", "date": None, "flags": {}}},
              "model": "a-test-model", "written_at": "2026-12-04T00:00:00Z", "data_sha": "eeeeeeeeeeee",
              "newest_merge_title": "Old helm", "evidence_rev": "0011223344556677", "pack_hash": "ab" * 20}
    record.update(changes)
    return record


class SummaryRoute(unittest.TestCase):
    """/api/section's written summary (mission-summary-page): read from the store, stamped, each claim with its records, greyed only on
    a changed status or enough new merges."""

    def setUp(self):
        self.store = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.store, True)
        self.write(stored_summary())

    def write(self, record, sid="ships"):
        path = os.path.join(self.store, "%s.json" % sid)
        with open(path, "w", encoding="utf-8") as handle:
            json.dump(record, handle)
        stamp = time.time() + len(server._STORED)   # a new mtime each write, so the cache by mtime reads it again
        os.utime(path, (stamp, stamp))

    def answer(self, day=None, memo=None):
        status, body = server.section_answer(day or summary_day(), "ships", {} if memo is None else memo, store=self.store)
        self.assertEqual(status, 200)
        self.assertLess(len(body), 30 * 1024, "the route stays under 30 KB")
        return json.loads(body)["summary"]

    def test_the_paragraph_has_its_stamp_its_sentences_and_their_records(self):
        summary = self.answer()
        when = time.localtime(collect.parse_time("2026-12-04T00:00:00Z"))
        self.assertEqual(summary["stamp"], 'Written %d December, %02d:%02d, from the records up to "Old helm".' % (when.tm_mday, when.tm_hour, when.tm_min))
        self.assertEqual([sentence["text"] for sentence in summary["sentences"]][1],
                         'The change "Old helm" of 3 December 2026 has not yet been through a full test run.')
        self.assertEqual(summary["sentences"][1]["cites"], [{"id": "m:05abcdef", "text": "Change: Old helm, 3 December 2026"}])
        self.assertEqual(summary["sentences"][0]["cites"][1], {"id": "ki:note-1", "text": "Known problem: " + PROBLEM_TITLE})
        self.assertEqual(summary["tech"], {"model": "a-test-model", "data_sha": "eeeeeeeeeeee", "written_at": "2026-12-04T00:00:00Z",
                                           "evidence_rev": "0011223344556677"})
        self.assertNotIn("eeeeeeee", summary["stamp"] + json.dumps(summary["sentences"]), "the sha is behind details only")
        self.assertNotIn("a-test-model", summary["stamp"] + json.dumps(summary["sentences"]))

    def test_two_new_merges_do_not_grey_it_and_a_moved_count_says_was_and_now(self):
        summary = self.answer(summary_day(new=2, open_issues=11))
        self.assertFalse(summary["stale"])
        self.assertIsNone(summary["stale_reason"])
        self.assertEqual(summary["sentences"][0]["was_now"], "was 9 when written, now 11")
        self.assertFalse(summary["sentences"][0]["changed"], "a moved count does not grey the sentence")
        self.assertEqual(summary["sentences"][0]["cites"][0], {"id": "n:open_issues", "text": "Known problems open: 11 (9 when it was written)"})
        self.assertEqual([sentence["was_now"] for sentence in summary["sentences"][1:]], [None, None], "only the sentence that cites it")
        self.assertIsNone(self.answer(summary_day(new=2, open_issues=9))["sentences"][0]["was_now"])

    def test_six_new_merges_grey_it_out_of_date(self):
        summary = self.answer(summary_day(new=6))
        self.assertTrue(summary["stale"])
        self.assertEqual(summary["stale_reason"], "Out of date: 6 changes landed in Ships since it was written.")
        self.assertTrue(self.answer(summary_day(new=5))["stale"], "5 is the limit (thresholds.json)")
        self.assertFalse(self.answer(summary_day(new=4))["stale"])
        day = summary_day(new=6)
        day["glance"] = dict(day["glance"], limits=dict(collect.glance.DEFAULTS, summary_stale_merges=7))
        self.assertFalse(self.answer(day)["stale"], "the limit is read from the thresholds")
        day = summary_day(new=15)
        self.assertEqual(self.answer(day)["stale_reason"], "Out of date: 15 or more changes landed in Ships since it was written.",
                         "every listed merge is newer: the list may be cut")

    def test_no_new_merge_never_says_zero_changes(self):
        for most in (1, 0, -3, "x", None):
            day = summary_day(new=0)
            day["glance"] = dict(day["glance"], limits=dict(collect.glance.DEFAULTS, summary_stale_merges=most))
            summary = self.answer(day)
            self.assertFalse(summary["stale"], most)
            self.assertNotIn("0 changes", json.dumps(summary))
        day = summary_day(new=1)
        day["glance"] = dict(day["glance"], limits=dict(collect.glance.DEFAULTS, summary_stale_merges=1))
        self.assertEqual(self.answer(day)["stale_reason"], "Out of date: 1 change landed in Ships since it was written.")

    def test_the_merges_after_it_are_counted_by_git_when_git_can_say(self):
        def rev_list(repo, *args):
            self.assertEqual(args, ("rev-list", "--first-parent", "eeeeeeeeeeee.." + "f" * 40))
            return "".join("%02dabcdef0%s\n" % (number, "1" * 31) for number in range(7)) + "ffffffffff\n", None
        with mock.patch.object(collect, "git_checked", rev_list):
            server._SINCE.clear()
            found = server.summary_view(summary_day(new=0), "ships", stored_summary(), repo="/a/repo")
        self.assertEqual(found["stale_reason"], "Out of date: 7 changes landed in Ships since it was written.",
                         "by the shas after the stored data_sha, not by the times")
        with mock.patch.object(collect, "git_checked", lambda *args: ("", "not a git repository")):
            server._SINCE.clear()
            self.assertFalse(server.summary_view(summary_day(new=0), "ships", stored_summary(), repo="/a/repo")["stale"], "else by the times")
        server._SINCE.clear()

    def test_a_fixed_cited_problem_greys_it_with_its_own_reason(self):
        day = summary_day(new=0, keys=["note-0", "note-2"])
        summary = self.answer(day)
        self.assertTrue(summary["stale"])
        self.assertEqual(summary["stale_reason"], "A problem it mentions has since been fixed.")
        self.assertTrue(summary["sentences"][0]["changed"])
        self.assertFalse(summary["sentences"][1]["changed"])
        self.assertEqual(summary["sentences"][0]["cites"][1]["text"], "Known problem: %s (fixed since)" % PROBLEM_TITLE)
        day = summary_day(new=6, keys=["note-0"])
        self.assertEqual(self.answer(day)["stale_reason"], "A problem it mentions has since been fixed. "
                                                           "Out of date: 6 changes landed in Ships since it was written.", "both reasons")
        unlisted = summary_day(new=0)
        del unlisted["sections"]["by_id"]["ships"]["notes"]["broken"]["keys"]
        self.assertFalse(self.answer(unlisted)["stale"], "a problem merely not shown (an older snapshot with no keys) is not fixed")

    def test_a_cited_change_through_a_full_run_or_a_landed_plan_greys_it(self):
        day = summary_day(new=0)
        day["sections"]["by_id"]["ships"]["landed"][5]["ci"] = "green"
        summary = self.answer(day)
        self.assertEqual(summary["stale_reason"], "A change it mentions has since passed a full test run.")
        self.assertTrue(summary["sentences"][1]["changed"])
        day = summary_day(new=0)
        day["sections"]["by_id"]["ships"]["landed"][9]["slug"] = "p-3"
        self.assertEqual(self.answer(day)["stale_reason"], "Work it says is planned has since landed.")

    def test_a_live_lane_change_gives_nothing(self):
        before = self.answer(summary_day(new=0))
        day = summary_day(new=0)
        ships = day["sections"]["by_id"]["ships"]
        ships["planned"] = [plan for plan in ships["planned"] if plan["slug"] != "p-3"]   # a lane took the plan up: it leaves the planned list
        ships["live"] = ships["live"] + [{"tree": "reclaimer-w5", "branch": "p-3", "slug": "p-3", "label": "Planned 3", "agents": [], "how": "plan", "shared_with": []}]
        day["sections"]["rev"] = "another-rev-0000"
        after = self.answer(day)
        self.assertEqual((after["stale"], after["sentences"]), (False, before["sentences"]))

    def test_no_file_says_none_written_yet(self):
        empty = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, empty, True)
        status, body = server.section_answer(summary_day(), "ships", {}, store=empty)
        self.assertEqual(json.loads(body)["summary"]["empty"], "No summary written yet; one is written at the end of a work stretch.")
        self.assertEqual(json.loads(server.section_answer(summary_day(), "ships", {})[1])["summary"]["sentences"], [], "no store at all")
        self.write({"not": "a summary"}, "earth")
        self.assertIn("empty", json.loads(server.section_answer(summary_day(), "earth", {}, store=self.store)[1])["summary"], "a bad file")

    def test_the_file_is_read_once_for_each_change_and_never_written(self):
        reads, real = [], server.summaries.read_stored

        def counting(folder, sid):
            reads.append(sid)
            return real(folder, sid)
        listing = lambda: sorted((name, os.stat(os.path.join(self.store, name)).st_mtime_ns) for name in os.listdir(self.store))
        with mock.patch.object(server.summaries, "read_stored", counting), \
                mock.patch.object(socket, "socket", side_effect=AssertionError("a network call")):
            memo, day = {}, summary_day()
            first = server.section_answer(day, "ships", memo, store=self.store)
            day["sections"]["rev"] = "a-newer-rev-0000"
            server.section_answer(day, "ships", memo, store=self.store)
            self.assertEqual(reads, ["ships"], "a new rev does not read the same file again")
            before = listing()
            server.section_answer(summary_day(new=9, keys=[]), "ships", {}, store=self.store)
            self.assertEqual(listing(), before, "the route never writes the store, even for a stale paragraph")
            self.write(stored_summary(sentences=stored_summary()["sentences"][:1]))
            again = server.section_answer(day, "ships", memo, store=self.store)
        self.assertEqual(reads, ["ships", "ships"])
        self.assertNotEqual(first, again, "a newer file is a newer answer, though the rev is the same")
        self.assertEqual(len(json.loads(again[1])["summary"]["sentences"]), 1)

    def test_a_refusal_newer_than_the_kept_file_shows_in_sources(self):
        def source(lines):
            with open(os.path.join(self.store, "refusals.jsonl"), "w", encoding="utf-8") as handle:
                handle.write("".join(json.dumps(line) + "\n" for line in lines))
            found = collect.Sources()
            collect.summaries_source(self.store, found, {"ships": "Ships", "earth": "Earth"}, now=collect.parse_time("2026-12-04T12:00:00Z"))
            return found.as_dict()["summaries"]
        older = {"time": "2026-12-03T22:00:00Z", "section": "ships", "rule": "number", "sentence": "", "reason": "sentence 1 says 3"}
        quiet = source([older])
        self.assertEqual((quiet["ok"], quiet["amber"], quiet["detail"]), (True, False, "1 section has one"))
        self.assertEqual(quiet["as_of"], "2026-12-04T00:00:00Z")
        newer = dict(older, time="2026-12-04T01:00:00Z")
        late = source([older, newer])
        self.assertTrue(late["amber"])
        self.assertEqual(late["detail"], "1 section has one; a newer one for Ships was refused because it gave a number the records do not, "
                                         "so the older one still shows")
        self.assertNotIn("sentence 1 says", late["detail"])
        many = source([newer, dict(newer, section="earth", rule="time"), dict(newer, section=None, rule="writer")])
        self.assertEqual(many["detail"], "1 section has one; a first one for Earth was refused because it used a relative time, so it has none yet; "
                                         "newer ones for Ships and a whole batch were refused, so the older ones still show")
        made_up = source([dict(newer, section="made_up", rule="section")])
        self.assertEqual((made_up["amber"], made_up["detail"]), (False, "1 section has one"), "a part the model made up replaced nothing")
        stale = source([dict(newer, section="earth", time="2026-11-20T00:00:00Z")])
        self.assertEqual((stale["amber"], stale["detail"]), (False, "1 section has one"), "a refused first one is named for a week")

    def test_a_refusal_with_no_kept_file_says_none_shows_yet(self):
        os.remove(os.path.join(self.store, "ships.json"))
        with open(os.path.join(self.store, "refusals.jsonl"), "w", encoding="utf-8") as handle:
            for line in ({"time": "2026-12-04T01:00:00Z", "section": "ships", "rule": "number"},
                         {"time": "2026-12-04T01:00:00Z", "section": "made_up", "rule": "section"}):
                handle.write(json.dumps(line) + "\n")
        found = collect.Sources()
        collect.summaries_source(self.store, found, {"ships": "Ships"}, now=collect.parse_time("2026-12-04T12:00:00Z"))
        got = found.as_dict()["summaries"]
        self.assertTrue(got["amber"])
        self.assertEqual(got["detail"], "0 sections have one; a first one for Ships was refused because it gave a number the records do not, "
                                        "so it has none yet")
        self.assertNotIn("made_up", got["detail"])
        with open(os.path.join(self.store, "refusals.jsonl"), "w", encoding="utf-8") as handle:
            handle.write(json.dumps({"time": "2026-12-04T01:00:00Z", "section": None, "rule": "writer"}) + "\n")
        found = collect.Sources()
        collect.summaries_source(self.store, found, {"ships": "Ships"}, now=collect.parse_time("2026-12-04T12:00:00Z"))
        self.assertEqual(found.as_dict()["summaries"]["detail"], "0 sections have one; the first batch was refused because there was no record "
                                                                  "of who wrote it, so none shows yet")
        found = collect.Sources()
        collect.summaries_source(os.path.join(self.store, "nothing-here"), found)
        self.assertEqual(found.as_dict()["summaries"]["detail"], "none written yet")


class Slim(unittest.TestCase):
    """The smaller snapshot the page asks for (/api/snapshot?slim=1, mission-phone-slim): what it drops and what it keeps."""

    def setUp(self):
        self.full = busy_day()
        self.page = server.page_view(self.full)

    def test_it_keeps_the_lanes_the_page_shows_and_counts_the_rest(self):
        names = [lane["name"] for lane in self.page["glance"]["lanes"]]
        self.assertEqual(names, ["lane-live"] + ["lane-near%d" % hours for hours in range(1, 8)])
        self.assertEqual(self.page["glance"]["lanes_left_out"], 2)
        self.assertEqual(sorted(card["label"] for card in self.page["agents"]),
                         sorted(["build:live"] + ["build:near%d" % hours for hours in range(1, 8)]))
        problems = self.page["glance"]["problems"]
        self.assertFalse(any("old" in item["text"] for item in problems["items"]))
        self.assertEqual((problems["worth"], problems["routine"]), (sum(1 for item in problems["items"] if not item["routine"]),
                                                                    sum(1 for item in problems["items"] if item["routine"])))
        self.assertEqual(len(problems["items"]), 16)

    def test_a_card_and_a_lane_carry_their_cost(self):
        full = busy_day()
        full["agents"][0]["cost"] = {"usd": 1.234, "output": 5, "max_context": 6, "turns": 1, "by_family": {}, "unpriced": []}
        full["glance"]["lanes"][0]["cost"] = {"usd": 1.23, "output": 5, "largest_context": 6, "agents": 1, "by_family": {}, "unpriced": []}
        page = server.page_view(full)
        self.assertEqual(page["agents"][0]["cost_usd"], 1.234)
        self.assertNotIn("cost", page["agents"][0])  # the page gets the one number, not the whole dict
        self.assertEqual(page["glance"]["lanes"][0]["cost"]["usd"], 1.23)
        self.assertIsNone(server.page_card({"id": "x", "label": "x"})["cost_usd"])
        self.assertEqual(page["agents"][0]["cost_unpriced"], [])  # every model priced: an empty list
        self.assertEqual(server.page_card({"id": "x", "label": "x"})["cost_unpriced"], [])

    def test_a_card_keeps_its_unpriced_models(self):
        card = {"id": "x", "label": "x", "cost": {"usd": 0.0, "output": 9, "by_family": {}, "unpriced": ["claude-haiku-9"]}}
        self.assertEqual(server.page_card(card)["cost_unpriced"], ["claude-haiku-9"])

    def test_it_counts_the_problems_of_the_lanes_it_left_out(self):
        problems = self.page["glance"]["problems"]
        whole = self.full["glance"]["problems"]
        self.assertEqual(whole["worth"] + whole["routine"], 20)
        self.assertEqual(problems["left_out"], {"worth": 2, "routine": 2})  # the two old lanes had one of each
        self.assertEqual(problems["worth"] + problems["left_out"]["worth"], whole["worth"])
        self.assertEqual(problems["routine"] + problems["left_out"]["routine"], whole["routine"])
        # a page that keeps every lane has none left out
        quiet = server.page_view(with_glance(dict(busy_day(), agents=[agent for agent in busy_day()["agents"]
                                                                       if "old" not in agent["label"]])))
        self.assertEqual(quiet["glance"]["problems"]["left_out"], {"worth": 0, "routine": 0})

    def test_problems_match_their_lane_by_key_not_by_name(self):
        """Two lanes with one name and one PR slug (a workflow run twice): only the kept lane's problems show, the other's are counted."""
        full = twin_day()
        lanes = [lane for lane in full["glance"]["lanes"] if lane["name"] == "lane-old20"]
        self.assertEqual(len(lanes), 2)
        self.assertEqual(len({lane["key"] for lane in lanes}), 2)
        self.assertTrue(all("key" in item for item in full["glance"]["problems"]["items"]))
        page = server.page_view(full)
        texts = [item["text"] for item in page["glance"]["problems"]["items"]]
        self.assertIn("The twin kept note", texts)
        self.assertNotIn("The owner must pick for old20", texts)
        self.assertTrue(all(item["key"] in {lane["key"] for lane in page["glance"]["lanes"]} for item in page["glance"]["problems"]["items"]))
        whole = full["glance"]["problems"]
        left = page["glance"]["problems"]["left_out"]
        self.assertEqual(page["glance"]["problems"]["worth"] + left["worth"], whole["worth"])
        self.assertGreaterEqual(left["worth"] + left["routine"], 4)  # old14 and old20: one worth, one routine each

    def test_a_lane_a_needs_you_item_jumps_to_stays_however_old(self):
        snap = dict(self.full, glance=dict(self.full["glance"], needs_you=[
            {"kind": "failed", "text": "x", "target": {"lane": "run:wf_old20", "slug": "old20"}}]))
        names = [lane["name"] for lane in server.page_view(snap)["glance"]["lanes"]]
        self.assertIn("lane-old20", names)
        self.assertNotIn("lane-old14", names)

    def test_at_least_the_newest_six_lanes_stay_however_old(self):
        snap = dict(self.full, generated="2026-12-06T03:00:00Z")
        page = server.page_view(snap)
        self.assertEqual(len(page["glance"]["lanes"]), 6)
        self.assertEqual(page["glance"]["lanes_left_out"], 4)

    def test_each_agent_keeps_what_details_draws_and_drops_the_rest(self):
        for card in self.page["agents"]:
            self.assertLessEqual(set(card), set(server.CARD_FIELDS) | {"result", "cost_usd", "cost_unpriced"})
            self.assertNotIn("session", card)
            self.assertEqual(len(card["last_tool_arg"]), server.ARG_MOST)
            self.assertTrue(card["last_tool_arg"].endswith("\u2026"))
            self.assertEqual(card["result"], {"summary": "did " + card["label"].split(":")[1]})
            for key in ("label", "state", "model", "worktree", "branch", "context_tokens", "output_tokens", "idle_s", "last_activity", "run"):
                self.assertIn(key, card)
        line = self.page["glance"]["lanes"][1]["prs"][0]
        self.assertEqual(set(line["stages"][0]), {"stage", "state"})
        self.assertEqual(set(line["problems"][0]), {"text", "routine"})
        self.assertEqual(line["agents"], ["build:near1"])

    def test_the_timeline_keeps_what_it_draws(self):
        event = self.page["timeline"][0]
        self.assertEqual(set(event), set(server.EVENT_FIELDS))
        self.assertEqual(len(event["text"]), server.TEXT_MOST)

    def test_the_summary_and_the_folds_stay_whole(self):
        for key in ("right_now", "needs_you", "health", "last_12h"):
            self.assertEqual(self.page["glance"][key], self.full["glance"][key], key)
        for key in ("pipeline", "queue", "sessions", "generated", "hours"):
            self.assertEqual(self.page[key], self.full[key], key)
        self.assertTrue(self.page["slim"])
        self.assertNotIn("slim", self.full)

    def test_it_is_much_smaller(self):
        full = len(json.dumps(server.slim(self.full)))
        self.assertLess(len(json.dumps(self.page, separators=(",", ":"))), full / 3)

    def test_it_leaves_out_the_plan_prs_the_file_lists_and_the_waiting_hashes_the_page_does_not_draw(self):
        tree = {"path": "/p/reclaimer-w3", "branch": "b", "ahead": 1, "dirty_files": 0, "files": ["a.py"] * 200, "files_more": 9,
                "stacked_on": ["reclaimer-w2"]}
        plan = {"name": "cp", "key": "cp-plan-1203", "file": "/a/cp-plan-1203/cp.json", "landed": 3, "total": 9, "warnings": [],
                "titles": {"one": "One"}, "prs": [{"slug": "one", "stages": {"landed": True}}]}
        green = {"sha": "a" * 40, "text": "passed", "waiting": {"count": 2, "merges": ["b" * 40, "c" * 40]}}
        full = dict(self.full, pipeline=dict(self.full["pipeline"], plans=[plan], worktrees=[tree], green=green),
                    live_work=[{"tree": "reclaimer-w3", "label": "B", "live": True, "files": ["a.py"], "files_more": 0, "stacked_on": []}])
        page = server.page_view(full)
        self.assertEqual(page["pipeline"]["plans"], [{"name": "cp", "key": "cp-plan-1203", "landed": 3, "total": 9}])
        self.assertEqual(page["pipeline"]["worktrees"], [{"path": "/p/reclaimer-w3", "branch": "b", "ahead": 1, "dirty_files": 0}])
        self.assertEqual(page["pipeline"]["green"], dict(green, waiting={"count": 2}))
        self.assertEqual(page["live_work"], [{"tree": "reclaimer-w3", "label": "B", "live": True}])
        self.assertEqual(full["pipeline"]["plans"][0]["prs"], plan["prs"], "the whole snapshot keeps them")
        self.assertEqual(len(full["pipeline"]["worktrees"][0]["files"]), 200)
        self.assertLess(len(json.dumps(page["pipeline"])) * 3, len(json.dumps(full["pipeline"])))

    def test_a_snapshot_without_a_glance_still_slims_its_agents(self):
        bare = {key: value for key, value in self.full.items() if key != "glance"}
        page = server.page_view(bare)
        self.assertEqual(len(page["agents"]), 10)
        self.assertNotIn("glance", page)
        self.assertEqual(page["agents"][0]["result"], {"summary": "did live"})

    def test_how_far_back_it_keeps_a_lane_is_the_limits_page_hours(self):
        limits = dict(collect.glance.DEFAULTS, page_hours=24)
        wide = server.page_view(dict(self.full, glance=dict(self.full["glance"], limits=limits)))
        self.assertEqual(wide["glance"]["lanes_left_out"], 0, "the lanes that ended 14 and 20 hours ago are inside 24")
        self.assertEqual(sorted(wide["glance"]["limits"]), sorted(server.PAGE_LIMITS), "the page gets only the limits it draws")
        older = dict(self.full, glance={key: value for key, value in self.full["glance"].items() if key != "limits"})
        self.assertEqual(server.page_view(older)["glance"]["lanes_left_out"], 2, "a glance with no limits keeps PAGE_HOURS")
        self.assertEqual(server.page_hours({"limits": {"page_hours": "x"}}), server.PAGE_HOURS)

    def test_the_mission_row_names_the_limits_file(self):
        with open(os.path.join(os.path.dirname(HERE), "docs", "debug-commands.md"), encoding="utf-8") as handle:
            rows = [line for line in handle if line.startswith("| `python3 tools/mission/server.py")]
        self.assertEqual(len(rows), 1)
        self.assertIn("tools/mission/thresholds.json", rows[0])
        for key in collect.glance.DEFAULTS:
            self.assertIn("`%s`" % key, rows[0])

    def test_the_server_sends_it_for_slim_1_and_the_whole_one_otherwise(self):
        live = Live(self)
        live.collect = lambda: (setattr(live, "calls", live.calls + 1), busy_day())[1]
        live.server.RequestHandlerClass.cache.collect_fn = live.collect
        status, headers, body = live.ask("GET", "/api/snapshot?slim=1")
        self.assertEqual(status, 200)
        self.assertTrue(headers["content-type"].startswith("application/json"))
        page = json.loads(body)
        self.assertTrue(page["slim"])
        self.assertEqual(page["glance"]["lanes_left_out"], 2)
        whole = json.loads(live.ask("GET", "/api/snapshot")[2])
        self.assertNotIn("slim", whole)
        self.assertEqual(len(whole["agents"]), 10)
        self.assertIn("problems", whole["agents"][0]["result"])
        self.assertEqual(live.calls, 1, "both shapes come from one collect")
        self.assertEqual(json.loads(live.ask("GET", "/api/snapshot?slim=0")[2]).get("slim"), None)


class Gzip(unittest.TestCase):
    """The page and the JSON answers go out gzipped to a client that asks (mission-gzip, 2026-12-04)."""
    GZ = {"Accept-Encoding": "gzip"}

    def test_the_snapshot_is_gzipped_when_asked_and_decodes_to_the_plain_one(self):
        live = Live(self)
        _, plain_headers, plain = live.ask("GET", "/api/snapshot")
        status, headers, body = live.ask("GET", "/api/snapshot", self.GZ)
        self.assertEqual(status, 200)
        self.assertEqual(headers["content-encoding"], "gzip")
        self.assertEqual(headers["vary"], "Accept-Encoding")
        self.assertEqual(int(headers["content-length"]), len(body))
        self.assertEqual(gzip.decompress(body), plain)
        self.assertTrue(headers["content-type"].startswith("application/json"))
        self.assertNotIn("content-encoding", plain_headers)
        self.assertEqual(plain_headers["vary"], "Accept-Encoding")

    def test_a_real_sized_slim_snapshot_gets_several_times_smaller(self):
        live = Live(self, collect_fn=busy_day)
        _, _, plain = live.ask("GET", "/api/snapshot?slim=1")
        _, headers, body = live.ask("GET", "/api/snapshot?slim=1", self.GZ)
        self.assertEqual(headers["content-encoding"], "gzip")
        self.assertLess(len(body) * 3, len(plain))
        self.assertEqual(json.loads(gzip.decompress(body)), json.loads(plain))

    def test_the_page_and_the_overnight_report_are_gzipped_too(self):
        live = Live(self)
        _, headers, body = live.ask("GET", "/", self.GZ)
        self.assertEqual(headers["content-encoding"], "gzip")
        self.assertTrue(headers["content-type"].startswith("text/html"))
        with open(PAGE, "rb") as handle:
            self.assertEqual(gzip.decompress(body), handle.read())
        _, headers, body = live.ask("GET", "/api/overnight?since=12h", self.GZ)
        self.assertEqual(headers["vary"], "Accept-Encoding")
        report = gzip.decompress(body) if headers.get("content-encoding") == "gzip" else body
        self.assertIn("since", json.loads(report))

    def test_without_the_header_or_with_gzip_refused_the_body_is_plain(self):
        live = Live(self)
        for value in (None, "identity", "br", "gzip;q=0", "gzip;q=junk", "deflate, gzip; q=0"):
            headers = {"Accept-Encoding": value} if value else {}
            _, got, body = live.ask("GET", "/api/snapshot", headers)
            self.assertNotIn("content-encoding", got, value)
            self.assertEqual(json.loads(body)["agents"][0]["label"], "running one", value)

    def test_the_header_is_read_with_its_qualities(self):
        for value in ("gzip", "GZIP", "x-gzip", "br, gzip", "gzip;q=0.5", "deflate, gzip;q=1.0", "*", "*;q=0.1", "gzip, *;q=0"):
            self.assertTrue(server.accepts_gzip(value), value)
        for value in (None, "", "identity", "br", "gzip;q=0", "gzip; q=0.0", "*;q=0", "*, gzip;q=0", "gzip;q=x"):
            self.assertFalse(server.accepts_gzip(value), value)

    def test_a_small_answer_and_an_error_stay_plain_and_the_icon_has_no_body(self):
        live = Live(self, token="k" * 20, lan=True)
        status, headers, body = live.ask("GET", "/api/snapshot", self.GZ)
        self.assertEqual(status, 403)
        self.assertNotIn("content-encoding", headers)
        self.assertIn(b"forbidden", body)
        live = Live(self)
        live.fail = "disk gone"  # a small JSON error is under GZIP_MIN
        status, headers, body = live.ask("GET", "/api/snapshot", self.GZ)
        self.assertEqual(status, 500)
        self.assertNotIn("content-encoding", headers)
        self.assertEqual(headers["vary"], "Accept-Encoding")
        self.assertIn("disk gone", json.loads(body)["error"])
        status, headers, _ = live.ask("GET", "/favicon.ico?t=" + "k" * 20, self.GZ)
        self.assertEqual(status, 204)
        self.assertNotIn("content-encoding", headers)

    def test_head_says_the_gzipped_length_and_sends_no_body(self):
        live = Live(self)
        _, headers, body = live.ask("GET", "/api/snapshot", self.GZ)
        status, head_headers, head_body = live.ask("HEAD", "/api/snapshot", self.GZ)
        self.assertEqual((status, head_body), (200, b""))
        self.assertEqual(head_headers["content-encoding"], "gzip")
        self.assertEqual(int(head_headers["content-length"]), len(body))

    def test_gzip_keeps_the_key_rules(self):
        token = "k" * 20
        live = Live(self, token=token, lan=True)
        _, headers, body = live.ask("GET", "/api/snapshot?t=" + token, self.GZ)
        self.assertEqual(headers["content-encoding"], "gzip")
        self.assertEqual(headers["referrer-policy"], "no-referrer")
        self.assertNotIn(token.encode(), gzip.decompress(body))
        self.assertEqual(live.ask("GET", "/api/snapshot?t=wrong", self.GZ)[0], 403)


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

    def test_a_failing_slim_view_sends_the_whole_snapshot_and_logs_it(self):
        live = Live(self)
        real, errors = server.page_view, io.StringIO()
        def broken(snap):
            raise KeyError("lanes")
        server.page_view = broken
        self.addCleanup(setattr, server, "page_view", real)
        old, sys.stderr = sys.stderr, errors
        try:
            status, _, body = live.ask("GET", "/api/snapshot?slim=1")
            whole = live.ask("GET", "/api/snapshot")[2]
        finally:
            sys.stderr = old
        self.assertEqual(status, 200)
        self.assertEqual(json.loads(body)["agents"], FIXTURE["agents"], "the whole snapshot, not the slim one")
        self.assertEqual(body, whole)
        self.assertIn("page_view failed, sending the whole snapshot: KeyError", errors.getvalue())

    def test_a_failing_collect_is_still_an_error_answer(self):
        live = Live(self)
        live.fail = "boom"
        self.assertEqual(live.ask("GET", "/api/snapshot?slim=1")[0], 500)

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
            data = nettest.exchange(live.port, b"GET /?t=s3cret HTTP/x\r\n\r\n")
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


class StableToken(unittest.TestCase):
    """--lan's token from a file or VR_MISSION_TOKEN, so the other machine's posts keep working across restarts."""

    def test_a_token_file_then_the_variable_then_the_default_file(self):
        folder = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, folder, True)
        path = os.path.join(folder, "token")
        with open(path, "w") as handle:
            handle.write("abcdefghijklmnop_-12\nsecond line\n")
        env = {"VR_MISSION_TOKEN": "fromtheenvironment0", "XDG_CONFIG_HOME": folder}
        self.assertEqual(server.lan_token(path, env), ("abcdefghijklmnop_-12", path))
        self.assertEqual(server.lan_token(None, env), ("fromtheenvironment0", "VR_MISSION_TOKEN"))
        self.assertFalse(os.path.exists(os.path.join(folder, "void-reclaimer")), "a given key must not make the default file")
        token, where = server.lan_token(None, {"XDG_CONFIG_HOME": folder})
        self.assertIn("made now", where)
        self.assertRegex(token, r"^[A-Za-z0-9_-]{32}$")
        self.assertEqual(server.lan_token(None, {"XDG_CONFIG_HOME": folder}), (token, os.path.join(folder, "void-reclaimer", "mission-token")))

    def test_new_token_writes_only_the_default_file(self):
        folder = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, folder, True)
        env = {"XDG_CONFIG_HOME": folder}
        first, _ = server.lan_token(None, env)
        second, where = server.lan_token(None, env, new=True)
        self.assertNotEqual(first, second)
        self.assertIn("a new key", where)
        self.assertEqual(server.lan_token(None, env)[0], second)
        path = os.path.join(folder, "given")
        with open(path, "w") as handle:
            handle.write("abcdefghijklmnop_-12\n")
        with self.assertRaises(ValueError):
            server.lan_token(path, env, new=True)
        with self.assertRaises(ValueError):
            server.lan_token(None, dict(env, VR_MISSION_TOKEN="fromtheenvironment0"), new=True)
        with open(path) as handle:
            self.assertEqual(handle.read(), "abcdefghijklmnop_-12\n")

    def test_a_short_or_odd_token_is_refused(self):
        for bad in ("short", "has space in it 12345", "slash/slash/slash/123", "a" * 257):
            with self.assertRaises(ValueError, msg=bad):
                server.lan_token(None, {"VR_MISSION_TOKEN": bad})
        with self.assertRaises(OSError):
            server.lan_token("/nonexistent/void-reclaimer-token", {})

    def test_the_stable_token_is_the_one_enforced(self):
        token, _ = server.lan_token(None, {"VR_MISSION_TOKEN": "stable-token-0123456"})
        live = Live(self, token=token, lan=True)
        self.assertEqual(live.ask("GET", "/api/snapshot")[0], 403)
        self.assertEqual(live.ask("GET", "/api/snapshot?t=stable-token-0123456")[0], 200)


class KeyFile(unittest.TestCase):
    """access.py: the default key file outside the repo, made once at 0600 and reused, refused when others may read it."""

    def setUp(self):
        self.folder = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.folder, True)
        self.path = access.default_path({"XDG_CONFIG_HOME": self.folder})

    def test_the_default_path_is_under_the_config_folder(self):
        self.assertEqual(access.default_path({"XDG_CONFIG_HOME": "/x"}), "/x/void-reclaimer/mission-token")
        self.assertEqual(access.default_path({"HOME": "/home/me"}), "/home/me/.config/void-reclaimer/mission-token")
        self.assertFalse(access.default_path().startswith(os.path.dirname(HERE) + os.sep), "the key file must be outside the repo")

    def test_made_once_at_0600_then_reused(self):
        key, made = access.load_or_make(self.path)
        self.assertTrue(made)
        self.assertEqual(os.stat(self.path).st_mode & 0o777, 0o600)
        self.assertEqual(os.stat(os.path.dirname(self.path)).st_mode & 0o777, 0o700)
        self.assertEqual(os.listdir(os.path.dirname(self.path)), ["mission-token"], "no temporary file left")
        stamp = os.stat(self.path).st_mtime_ns
        self.assertEqual(access.load_or_make(self.path), (key, False))
        self.assertEqual(os.stat(self.path).st_mtime_ns, stamp, "a kept key is read, not written again")

    def test_a_file_others_may_read_is_refused(self):
        key, _ = access.load_or_make(self.path)
        for mode in (0o644, 0o640, 0o604, 0o660):
            os.chmod(self.path, mode)
            with self.assertRaises(access.KeyFileError, msg=oct(mode)) as caught:
                access.load_or_make(self.path)
            self.assertIn("chmod 600", str(caught.exception))
            self.assertNotIn(key, str(caught.exception))
        os.chmod(self.path, 0o600)
        self.assertEqual(access.load_or_make(self.path)[0], key)

    def test_a_link_is_refused(self):
        target = os.path.join(self.folder, "elsewhere")
        with open(target, "w") as handle:
            handle.write("abcdefghijklmnop_-12\n")
        os.chmod(target, 0o600)
        os.makedirs(os.path.dirname(self.path))
        os.symlink(target, self.path)
        with self.assertRaises(access.KeyFileError):
            access.load_or_make(self.path)

    def test_new_replaces_the_key_at_0600(self):
        first, _ = access.load_or_make(self.path)
        second, made = access.load_or_make(self.path, new=True)
        self.assertTrue(made)
        self.assertNotEqual(first, second)
        self.assertEqual(os.stat(self.path).st_mode & 0o777, 0o600)
        self.assertEqual(access.load_or_make(self.path)[0], second)

    def test_the_qr_code_is_skipped_cleanly_without_qrencode(self):
        self.assertIsNone(access.qr_lines("http://x/?t=k", which=lambda name: None))

        def broken(*args, **kwargs):
            raise OSError("gone")
        self.assertIsNone(access.qr_lines("http://x/?t=k", which=lambda name: "/usr/bin/qrencode", run=broken))
        failed = subprocess.CompletedProcess([], 1, "", "bad")
        self.assertIsNone(access.qr_lines("http://x/?t=k", which=lambda name: "/q", run=lambda *a, **k: failed))
        seen = {}

        def fake(argv, **kwargs):
            seen.update(argv=argv, input=kwargs.get("input"))
            return subprocess.CompletedProcess(argv, 0, "QR\n", "")
        self.assertEqual(access.qr_lines("http://x/?t=k", which=lambda name: "/q", run=fake), "QR")
        self.assertNotIn("http://x/?t=k", seen["argv"], "the link goes on stdin, not in the process list")
        self.assertEqual(seen["input"], "http://x/?t=k")

    @unittest.skipUnless(shutil.which("qrencode"), "qrencode is not installed")
    def test_the_qr_code_is_drawn_with_qrencode(self):
        drawn = access.qr_lines("http://192.168.1.2:8765/?t=abcdefghijklmnop")
        self.assertTrue(drawn and len(drawn.splitlines()) > 10, drawn)


class Tailnet(unittest.TestCase):
    """access.classify names where a peer is (local, tailnet, lan, other) and the start line gives the tailnet link (mission-tailscale, 2026-12-04)."""

    def test_the_tailnet_ranges_are_their_own_class(self):
        for address in ("100.64.0.0", "100.107.131.110", "100.127.255.255", "fd7a:115c:a1e0::cf3b:836f", "fd7a:115c:a1e0:ab12::1",
                        "::ffff:100.107.131.110"):
            self.assertEqual(access.classify(address), "tailnet", address)
        for address in ("100.63.255.255", "100.128.0.0", "fd7a:115c:a1e1::1"):
            self.assertNotEqual(access.classify(address), "tailnet", address)

    def test_local_lan_and_other(self):
        for address in ("127.0.0.1", "127.9.9.9", "::1", "::ffff:127.0.0.1"):
            self.assertEqual(access.classify(address), "local", address)
        for address in ("192.168.1.20", "10.0.0.5", "172.16.3.4", "172.31.255.255", "169.254.1.1", "fe80::1", "fe80::1%eth0", "fc00::1"):
            self.assertEqual(access.classify(address), "lan", address)
        for address in ("8.8.8.8", "172.32.0.1", "2606:4700::1111", "", "not an address", None, "100.64.0.0/10"):
            self.assertEqual(access.classify(address), "other", address)

    def test_only_local_and_the_tailnet_may_use_controls(self):
        self.assertEqual(access.CONTROL_CLASSES, ("local", "tailnet"))
        for address, wanted in (("127.0.0.1", True), ("::1", True), ("100.107.131.110", True), ("fd7a:115c:a1e0::1", True),
                                ("192.168.1.20", False), ("10.1.2.3", False), ("8.8.8.8", False), ("junk", False)):
            self.assertEqual(access.allows_controls(address), wanted, address)

    STATUS = {"BackendState": "Running", "Self": {"TailscaleIPs": ["fd7a:115c:a1e0::1", "100.107.131.110"]}}

    @staticmethod
    def fake(status=None, code=0, out=None):
        def run(command, **kwargs):
            run.command = command
            return subprocess.CompletedProcess(command, code, json.dumps(status) if out is None else out, "")
        return run

    def test_the_tailnet_address_comes_from_a_running_status(self):
        run = self.fake(self.STATUS)
        self.assertEqual(access.tailnet_address(run, which=lambda name: "/usr/bin/tailscale"), "100.107.131.110")
        self.assertEqual(run.command, ["/usr/bin/tailscale", "status", "--json"], "read only: status, nothing that changes state")

    def test_no_tailnet_address_when_tailscale_is_missing_down_or_odd(self):
        there = lambda name: "/usr/bin/tailscale"  # noqa: E731
        self.assertIsNone(access.tailnet_address(self.fake(self.STATUS), which=lambda name: None))
        self.assertIsNone(access.tailnet_address(self.fake(dict(self.STATUS, BackendState="Stopped")), which=there))
        self.assertIsNone(access.tailnet_address(self.fake(self.STATUS, code=1), which=there))
        self.assertIsNone(access.tailnet_address(self.fake(out="not json"), which=there))
        self.assertIsNone(access.tailnet_address(self.fake(["a list"]), which=there))
        self.assertIsNone(access.tailnet_address(self.fake({"BackendState": "Running", "Self": {"TailscaleIPs": ["192.168.1.2"]}}), which=there))

        def broken(command, **kwargs):
            raise subprocess.TimeoutExpired(command, 5)
        self.assertIsNone(access.tailnet_address(broken, which=there))

    def test_the_start_line_holds_the_tailnet_link(self):
        self.assertEqual(server.tailnet_line("100.107.131.110", 8765, "abc"),
                         "Mission Control on the tailnet: http://100.107.131.110:8765/?t=abc")
        self.assertIsNone(server.tailnet_line(None, 8765, "abc"))


class KeyHints(unittest.TestCase):
    """The start lines say how old the key file is and how to replace a leaked key; a refusal is a readable page (mission-key-hints, 2026-12-04)."""
    TOKEN = "s3cret-key-0123456"
    BROWSER = {"Accept": "text/html,application/xhtml+xml,*/*;q=0.8"}

    def test_the_age_reads_in_hours_then_days(self):
        for seconds, wanted in ((-50, "under an hour old"), (0, "under an hour old"), (3599, "under an hour old"), (3600, "1 hour old"),
                                (5 * 3600 + 59, "5 hours old"), (47 * 3600, "47 hours old"), (48 * 3600, "2 days old"),
                                (12 * 86400 + 5, "12 days old")):
            self.assertEqual(access.age_text(seconds), wanted, seconds)

    def test_the_key_file_age_comes_from_its_modification_time(self):
        folder = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, folder, True)
        path = os.path.join(folder, "k")
        with open(path, "w") as handle:
            handle.write("x")
        os.utime(path, (1000, 1000))
        self.assertEqual(access.key_age(path, now=1000 + 3 * 86400), 3 * 86400)
        self.assertIsNone(access.key_age(os.path.join(folder, "missing")))

    def test_the_default_key_file_start_line_has_its_age_and_the_new_token_hint(self):
        folder = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, folder, True)
        env = {"XDG_CONFIG_HOME": folder}
        token, _ = server.lan_token(None, env)
        _, where = server.lan_token(None, env)
        path = access.default_path(env)
        os.utime(path, (1000, 1000))
        lines = server.key_lines(where, env, now=1000 + 12 * 86400)
        self.assertEqual(len(lines), 2)
        self.assertIn("%s, 12 days old;" % path, lines[0])
        self.assertIn("--new-token", lines[1])
        self.assertIn("phones need the new link once", lines[1])
        self.assertFalse([line for line in lines if token in line], "the key is never in a start line")

    def test_a_key_made_or_given_has_no_age_and_only_the_default_file_gets_the_hint(self):
        folder = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, folder, True)
        env = {"XDG_CONFIG_HOME": folder}
        _, made = server.lan_token(None, env)
        lines = server.key_lines(made, env)
        self.assertIn("made now", lines[0])
        self.assertNotIn(" old", lines[0])
        self.assertIn("--new-token", lines[-1])
        for given in ("VR_MISSION_TOKEN", os.path.join(folder, "mine")):
            lines = server.key_lines(given, env)
            self.assertEqual(len(lines), 1, given)
            self.assertNotIn("--new-token", lines[0])

    def test_a_token_file_at_the_default_path_gets_no_new_token_hint(self):
        folder = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, folder, True)
        env = {"XDG_CONFIG_HOME": folder}
        server.lan_token(None, env)  # makes the default file
        path = access.default_path(env)
        _, where = server.lan_token(path, env)  # the same file, given with --token-file
        self.assertEqual(where.kind, "token-file")
        lines = server.key_lines(where, env)
        self.assertEqual(len(lines), 1)
        self.assertNotIn("--new-token", lines[0])
        self.assertNotIn(" old", lines[0])
        # the default case keeps its hint, made now or not
        for made in (True, False):
            _, default = server.lan_token(None, env)
            self.assertEqual(default.kind, "default")
            self.assertIn("--new-token", server.key_lines(default, env)[-1])
        self.assertEqual(server.lan_token(None, {"VR_MISSION_TOKEN": "stable-token-0123456"})[1].kind, "env")

    def test_a_refused_browser_gets_a_small_readable_page(self):
        live = Live(self, token=self.TOKEN, lan=True)
        for path in ("/", "/index.html", "/api/snapshot", "/?t=wrong"):
            status, headers, body = live.ask("GET", path, self.BROWSER)
            self.assertEqual(status, 403, path)
            self.assertTrue(headers["content-type"].startswith("text/html"), path)
            self.assertEqual(headers["referrer-policy"], "no-referrer")
            self.assertEqual(headers["cache-control"], "no-store")
            self.assertIn("default-src 'none'", headers["content-security-policy"])
            self.assertNotIn("content-encoding", headers)
            text = body.decode("utf-8")
            self.assertIn("needs its key", text)
            self.assertIn("link", text)
            self.assertIn("QR code", text)
            self.assertIn("--new-token", text)
            self.assertIn("width=device-width", text)
        self.assertEqual(live.calls, 0)

    def test_the_refusal_page_echoes_no_key_and_loads_nothing_from_outside(self):
        live = Live(self, token=self.TOKEN, lan=True)
        _, _, body = live.ask("GET", "/?t=" + "z" * 18 + "&x=<script>", self.BROWSER)
        text = body.decode("utf-8")
        for secret in (self.TOKEN, "z" * 18, "<script"):
            self.assertNotIn(secret, text)
        self.assertEqual(re.findall(r"https?:|//|\burl\(|<script|<link|<img|<iframe|\bsrc=|\bhref=|@import", text), [])

    def test_a_script_and_the_page_without_an_accept_get_the_right_kind_of_refusal(self):
        live = Live(self, token=self.TOKEN, lan=True)
        status, headers, body = live.ask("GET", "/api/snapshot", {"Accept": "*/*"})
        self.assertEqual(status, 403)
        self.assertTrue(headers["content-type"].startswith("text/plain"))
        self.assertIn(b"forbidden", body)
        status, headers, _ = live.ask("GET", "/")
        self.assertEqual((status, headers["content-type"].split(";")[0]), (403, "text/html"))  # the page itself is a person's
        status, headers, body = live.ask("HEAD", "/", self.BROWSER)
        self.assertEqual((status, body), (403, b""))
        self.assertEqual(int(headers["content-length"]), len(server.KEY_PAGE))

    def test_the_right_key_still_gets_the_page_and_a_wrong_host_stays_plain(self):
        live = Live(self, token=self.TOKEN, lan=True)
        status, headers, _ = live.ask("GET", "/?t=" + self.TOKEN, self.BROWSER)
        self.assertEqual((status, headers["content-type"].split(";")[0]), (200, "text/html"))
        local = Live(self)
        status, headers, body = local.ask("GET", "/", dict(self.BROWSER, Host="evil.example"))
        self.assertEqual(status, 403)
        self.assertEqual(body, b"forbidden host\n")


class KeptKey(unittest.TestCase):
    """The phone keeps the key: the page asked for with ?t= hands it to an HttpOnly, SameSite=Strict cookie, which GET and HEAD take."""

    def test_the_page_with_the_key_sets_the_cookie(self):
        live = Live(self, token="s3cret-key-0123456", lan=True)
        status, headers, _ = live.ask("GET", "/?t=s3cret-key-0123456")
        self.assertEqual(status, 200)
        cookie = headers.get("set-cookie", "")
        self.assertTrue(cookie.startswith("mission_key_%d=s3cret-key-0123456;" % live.port), cookie)
        for part in ("HttpOnly", "SameSite=Strict", "Path=/", "Max-Age=34560000"):
            self.assertIn(part, cookie)
        self.assertEqual(headers["referrer-policy"], "no-referrer")

    def test_a_wrong_or_missing_key_sets_no_cookie_and_gets_no_data(self):
        live = Live(self, token="s3cret-key-0123456", lan=True)
        for path in ("/?t=wrong", "/", "/?t=s3cret-key-012345"):
            status, headers, body = live.ask("GET", path)
            self.assertEqual(status, 403, path)
            self.assertNotIn("set-cookie", headers)
            self.assertNotIn(b"agents", body)
        self.assertNotIn("set-cookie", live.ask("GET", "/")[1])
        self.assertEqual(live.calls, 0)

    def test_without_lan_no_cookie_is_set(self):
        live = Live(self)
        self.assertNotIn("set-cookie", live.ask("GET", "/?t=anything")[1])

    def test_the_cookie_opens_every_read_route(self):
        live = Live(self, token="s3cret-key-0123456", lan=True)
        jar = {"Cookie": "other=1; mission_key_%d=s3cret-key-0123456" % live.port}
        for path in ("/", "/index.html", "/api/snapshot", "/api/overnight", "/favicon.ico"):
            self.assertIn(live.ask("GET", path, jar)[0], (200, 204), path)
        self.assertEqual(live.ask("HEAD", "/api/snapshot", jar)[0], 200)
        self.assertIn("agents", json.loads(live.ask("GET", "/api/snapshot", jar)[2]))
        self.assertNotIn("set-cookie", live.ask("GET", "/", jar)[1], "only the link with ?t= hands out the cookie")

    def test_a_wrong_cookie_gets_403_and_no_data(self):
        live = Live(self, token="s3cret-key-0123456", lan=True)
        for cookie in ("mission_key_%d=wrong" % live.port, "mission_key_%d=s3cret-key-012345" % live.port,
                       "mission_key_1=s3cret-key-0123456", "mission_key=s3cret-key-0123456", "t=s3cret-key-0123456",
                       "mission_key_%d" % live.port, ";;=;"):
            for path in ("/", "/api/snapshot", "/api/overnight"):
                status, _, body = live.ask("GET", path, {"Cookie": cookie})
                self.assertEqual(status, 403, "%s %s" % (cookie, path))
                self.assertNotIn(b"agents", body)
        self.assertEqual(live.calls, 0)

    def test_the_post_takes_the_key_from_the_address_only(self):
        live = Live(self, token="s3cret-key-0123456", lan=True)
        jar = "mission_key_%d=s3cret-key-0123456" % live.port
        body = json.dumps({"machine": "t14", "kind": "note", "text": "hi"})
        for path, cookie, wanted in (("/api/event", jar, 403), ("/api/event?t=s3cret-key-0123456", "", 201)):
            connection = http.client.HTTPConnection("127.0.0.1", live.port, timeout=10)
            try:
                headers = {"Content-Type": "application/json"}
                if cookie:
                    headers["Cookie"] = cookie
                connection.request("POST", path, body=body, headers=headers)
                self.assertEqual(connection.getresponse().status, wanted, path)
            finally:
                connection.close()

    def test_the_cookie_is_not_logged(self):
        live = Live(self, quiet=False, token="s3cret-key-0123456", lan=True)
        log = io.StringIO()
        with contextlib.redirect_stderr(log):
            live.ask("GET", "/?t=s3cret-key-0123456")
            live.ask("GET", "/api/snapshot", {"Cookie": "mission_key_%d=s3cret-key-0123456" % live.port})
        self.assertIn("/api/snapshot", log.getvalue())
        self.assertNotIn("s3cret", log.getvalue())

    def test_helpers(self):
        self.assertEqual(server.cookie_keys("a=1; mission_key_8=x; mission_key_8=\"y\"; junk", "mission_key_8"), ["x", "y"])
        self.assertTrue(server.token_ok("", "k" * 16, "mission_key_8=" + "k" * 16, "mission_key_8"))
        self.assertFalse(server.token_ok("", "k" * 16, "mission_key_8=" + "k" * 16))
        self.assertFalse(server.token_ok("", "k" * 16, "mission_key_9=" + "k" * 16, "mission_key_8"))


class Command(unittest.TestCase):
    """The tool as it is started: the printed address, and the token that only --lan has."""

    def shim(self, body):
        """A folder holding a `tailscale` script with `body`, for the front of PATH: the start lines never depend on this machine's tailnet."""
        folder = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, folder, True)
        script = os.path.join(folder, "tailscale")
        with open(script, "w") as handle:
            handle.write("#!/bin/sh\n" + body + "\n")
        os.chmod(script, 0o755)
        return folder

    def start(self, *flags, path=None, tailscale="exit 1"):
        # Never the owner's key file: the default key file goes in a folder of this test.
        if not hasattr(self, "config"):
            self.config = tempfile.mkdtemp()
            self.addCleanup(shutil.rmtree, self.config, True)
        env = {key: value for key, value in os.environ.items() if key != "VR_MISSION_TOKEN"}
        env.update(XDG_CONFIG_HOME=self.config, HOME=self.config)
        env["PATH"] = path if path is not None else self.shim(tailscale) + os.pathsep + env.get("PATH", "")
        process = subprocess.Popen([sys.executable, "-B", os.path.join(HERE, "mission", "server.py"), "--port", "0", *flags],
                                   stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True, env=env)
        self.addCleanup(process.stdout.close)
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

    def test_lan_prints_a_url_with_the_key_and_needs_it(self):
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

    def key(self, *flags, path=None):
        return re.search(r"t=([\w-]+)", self.start("--lan", *flags, path=path).stdout.readline()).group(1)

    def test_the_key_is_the_same_across_starts_until_new_token(self):
        first = self.key()
        self.assertEqual(self.key(), first)
        with open(os.path.join(self.config, "void-reclaimer", "mission-token")) as handle:
            self.assertEqual(handle.read().strip(), first)
        fresh = self.key("--new-token")
        self.assertNotEqual(fresh, first)
        self.assertEqual(self.key(), fresh)

    def test_the_start_says_how_old_the_key_is_and_what_replaces_it(self):
        first = self.start("--lan").stdout
        link = first.readline()
        token = re.search(r"t=([\w-]+)", link).group(1)
        self.assertIn("made now", first.readline())
        self.assertIn("install qrencode" if not shutil.which("qrencode") else "\u2588", first.readline())
        process = self.start("--lan")
        self.assertIn(token, process.stdout.readline())
        line = process.stdout.readline()
        self.assertRegex(line, r"mission-token, under an hour old;")
        self.assertNotIn(token, line)
        process.kill()  # all the start lines went out in one flush, so the rest reads to the end without waiting
        rest = process.stdout.read().rstrip("\n").split("\n")
        self.assertIn("--new-token", rest[-1])  # the hint comes below the QR code, the last line printed

    def test_a_loose_key_file_stops_the_start(self):
        self.key()
        os.chmod(os.path.join(self.config, "void-reclaimer", "mission-token"), 0o644)
        process = self.start("--lan")
        self.assertEqual(process.stdout.read(), "")
        self.assertEqual(process.wait(timeout=30), 2)

    def test_lan_prints_the_tailnet_link_only_when_tailscale_is_up(self):
        up = "printf '%s' '%s'" % ("%s", json.dumps({"BackendState": "Running", "Self": {"TailscaleIPs": ["100.107.131.110"]}}))
        out = self.start("--lan", tailscale=up).stdout
        lan, _, tailnet = out.readline(), out.readline(), out.readline()
        token = re.search(r"t=([\w-]+)", lan).group(1)
        self.assertRegex(tailnet.rstrip("\n"), r"^Mission Control on the tailnet: http://100\.107\.131\.110:\d+/\?t=" + token + r"$")
        down = self.start("--lan", tailscale="exit 1").stdout
        self.assertNotIn("tailnet", "".join(down.readline() for _ in range(3)))
        stopped = "printf '%s' '%s'" % ("%s", json.dumps({"BackendState": "Stopped"}))
        out = self.start("--lan", tailscale=stopped).stdout
        self.assertNotIn("tailnet", "".join(out.readline() for _ in range(3)))
        self.assertNotIn("tailnet", self.start().stdout.readline(), "without --lan there is no tailnet line")

    def test_the_qr_code_is_printed_or_skipped(self):
        empty = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, empty, True)
        out = self.start("--lan", path=empty).stdout
        lines = [out.readline() for _ in range(3)]
        self.assertIn("?t=", lines[0])
        self.assertIn("install qrencode", lines[2])
        if shutil.which("qrencode"):
            out = self.start("--lan").stdout
            lines = [out.readline() for _ in range(3)]
            self.assertIn("\u2588", lines[2])

    def test_without_lan_it_binds_the_local_address_and_has_no_token(self):
        first = self.start().stdout.readline()
        match = re.search(r"http://127\.0\.0\.1:(\d+)/", first)
        self.assertTrue(match, first)
        self.assertNotIn("?t=", first)
        self.assertEqual(self.get(int(match.group(1)), "/"), 200)


class AgentRoute(unittest.TestCase):
    """/api/agent?id=ID: an agent's last tool calls, read on open, from the transcripts the snapshot reads."""

    def setUp(self):
        self.projects = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.projects, True)
        folder = os.path.join(self.projects, "sess-1", "subagents", "workflows", "wf_run")
        os.makedirs(folder)
        with open(os.path.join(folder, "agent-a1.jsonl"), "w", encoding="utf-8") as handle:
            for n in range(12):
                handle.write(json.dumps({"type": "assistant", "timestamp": "2026-12-04T02:00:%02dZ" % n, "message": {"id": "m%d" % n, "content": [
                    {"type": "tool_use", "id": "t%d" % n, "name": "Bash", "input": {"command": "echo <b>%d</b>" % n}}]}}) + "\n")
        with open(os.path.join(self.projects, "secret.jsonl"), "w", encoding="utf-8") as handle:
            handle.write("{}\n")
        self.live = Live(self, token="s3cret-key-0123456", lan=True, projects=self.projects)

    def test_it_answers_the_last_ten_calls_with_the_key(self):
        status, headers, body = self.live.ask("GET", "/api/agent?id=a1&t=s3cret-key-0123456")
        self.assertEqual(status, 200)
        self.assertIn("application/json", headers["content-type"])
        data = json.loads(body)
        self.assertEqual(data["id"], "a1")
        self.assertEqual(len(data["calls"]), 10)
        self.assertEqual(data["calls"][0]["arg"], "echo <b>11</b>")
        self.assertEqual(data["calls"][0]["tool"], "Bash")
        self.assertEqual(data["calls"][0]["time"], "2026-12-04T02:00:11Z")

    def test_it_finds_an_agent_in_a_second_folder_when_given_a_list_of_folders(self):
        other = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, other, True)
        path = os.path.join(other, "sess-9", "subagents", "agent-w9.jsonl")
        os.makedirs(os.path.dirname(path))
        with open(path, "w", encoding="utf-8") as handle:
            handle.write(json.dumps({"type": "assistant", "timestamp": "2026-12-04T02:00:00Z", "message": {"id": "m1", "content": [
                {"type": "tool_use", "id": "t1", "name": "Bash", "input": {"command": "echo worktree"}}]}}) + "\n")
        live = Live(self, token="s3cret-key-0123456", lan=True, projects=[self.projects, other])
        status, _, body = live.ask("GET", "/api/agent?id=w9&t=s3cret-key-0123456")
        self.assertEqual((status, json.loads(body)["calls"][0]["arg"]), (200, "echo worktree"))
        self.assertEqual(self.live.ask("GET", "/api/agent?id=w9&t=s3cret-key-0123456")[0], 404)  # the one-folder server does not know it

    def test_it_needs_the_key_like_every_other_route(self):
        for path in ("/api/agent?id=a1", "/api/agent?id=a1&t=wrong", "/api/agent", "/api/agent?id=a1&t="):
            status, _, body = self.live.ask("GET", path)
            self.assertEqual(status, 403, path)
            self.assertNotIn(b"echo", body)
        self.assertEqual(self.live.ask("HEAD", "/api/agent?id=a1")[0], 403)
        cookie = {"Cookie": "mission_key_%d=s3cret-key-0123456" % self.live.port}
        self.assertEqual(self.live.ask("GET", "/api/agent?id=a1", cookie)[0], 200)
        self.assertEqual(self.live.ask("GET", "/api/agent?id=a1", {"Cookie": "mission_key_%d=nope" % self.live.port})[0], 403)

    def test_an_unknown_id_or_a_path_is_404_and_reads_nothing_outside(self):
        key = "&t=s3cret-key-0123456"
        for query in ("id=nope", "id=", "", "id=../../secret", "id=..%2Fsecret", "id=%2Fetc%2Fpasswd", "id=a1%00", "id=a1/..", "id=" + "a" * 200,
                      "id=secret", "id=a1.jsonl"):
            status, _, body = self.live.ask("GET", "/api/agent?" + query + key)
            self.assertEqual(status, 404, query)
            self.assertNotIn(b"calls", body)

    def test_it_only_answers_get_and_head(self):
        self.assertEqual(self.live.ask("HEAD", "/api/agent?id=a1&t=s3cret-key-0123456")[0], 200)
        for method in ("POST", "PUT", "DELETE"):
            self.assertEqual(self.live.ask(method, "/api/agent?id=a1&t=s3cret-key-0123456")[0], 405, method)

    def test_the_snapshot_does_not_carry_the_calls(self):
        self.assertNotIn("calls", json.dumps(server.page_view(with_glance(FIXTURE))))

    def test_the_route_is_known(self):
        self.assertEqual(server.route("/api/agent"), "agent")
        self.assertIsNone(server.route("/api/agent/a1"))


def plan_pr(slug, order, title, landed=False, ci=False, look=None, needs_look=True):
    return {"slug": slug, "order": order, "title": title, "landed": landed, "sha": ("ab12cd34e" if landed else None),
            "landed_at": "2026-12-04T01:00:00Z" if landed else None, "ci": ("green" if ci else "waiting") if landed else None, "look": look,
            "needs_look": needs_look, "stages": {"planned": True, "in_lane": landed, "landed": landed, "ci": ci,
                                                 "looked": look == "seen" or (landed and not needs_look)}}


def plan_day():
    """Three plans: one in work (three PRs: tested and seen, landed with no screen change, being built now), one done with one PR, one
    with nothing landed; a green full run two merges back."""
    snap = copy.deepcopy({key: value for key, value in FIXTURE.items() if key != "glance"})
    snap["pipeline"]["plans"] = [
        {"name": "x", "key": "control-panel-plan-1203", "file": "/a/control-panel-plan-1203/cp-plan-final.json", "landed": 2, "total": 3,
         "prs": [plan_pr("cp-gamma", 3, "Gamma gets `tools/heavy.sh` words"),
                 plan_pr("cp-alpha", 1, "Alpha panel shows the lock", landed=True, ci=True, look="seen"),
                 plan_pr("cp-beta", 2, "Beta reads the queue", landed=True, look="n/a", needs_look=False)]},
        {"name": "y", "key": "tidy-plan-1201", "file": "/a/tidy-plan-1201/t-plan-final.json", "landed": 1, "total": 1,
         "prs": [plan_pr("tidy-one", 1, "Tidy the old notes", landed=True, ci=True, needs_look=False)]},
        {"name": "z", "key": "far-plan-1205", "file": "/a/far-plan-1205/f-plan-final.json", "landed": 0, "total": 2,
         "prs": [plan_pr("far-one", 1, "Far one"), plan_pr("far-two", 2, "Far two")]}]
    snap["pipeline"]["worktrees"] = [{"path": "/home/void/Projects/reclaimer-w5", "branch": "cp-gamma", "head": "1", "ahead": 1, "dirty_files": 2}]
    snap["pipeline"]["green"] = {"sha": "b8631bc598", "time": "2026-12-03T18:49:30-0600", "text": "passed", "waiting": {"count": 2}}
    snap["live_work"] = [{"tree": "reclaimer-w5", "branch": "cp-gamma", "slug": "cp-gamma", "live": True}]
    return with_glance(snap)


class PlanRoute(unittest.TestCase):
    """/api/plan?id=STEM: a plan's PRs with their evidence ticks, read on open."""

    def setUp(self):
        self.live = Live(self, token="s3cret-key-0123456", lan=True, collect_fn=plan_day)

    def test_it_answers_a_plan_by_its_folder_stem_with_the_key(self):
        status, headers, body = self.live.ask("GET", "/api/plan?id=control-panel-plan-1203&t=s3cret-key-0123456")
        self.assertEqual(status, 200)
        self.assertIn("application/json", headers["content-type"])
        data = json.loads(body)
        self.assertEqual((data["key"], data["name"]), ("control-panel-plan-1203", "Control panel plan"))
        self.assertEqual([pr["slug"] for pr in data["prs"]], ["cp-alpha", "cp-beta", "cp-gamma"], "in the plan's order")
        self.assertEqual(self.live.ask("HEAD", "/api/plan?id=control-panel-plan-1203&t=s3cret-key-0123456")[0], 200)

    def test_it_needs_the_key_under_lan(self):
        for path in ("/api/plan?id=control-panel-plan-1203", "/api/plan?id=control-panel-plan-1203&t=wrong", "/api/plan"):
            status, _, body = self.live.ask("GET", path)
            self.assertEqual(status, 403, path)
            self.assertNotIn(b"Alpha", body)
        cookie = {"Cookie": "mission_key_%d=s3cret-key-0123456" % self.live.port}
        self.assertEqual(self.live.ask("GET", "/api/plan?id=tidy-plan-1201", cookie)[0], 200)

    def test_an_unknown_id_is_404_json(self):
        for query in ("id=nope", "id=", "", "id=x", "id=../control-panel-plan-1203", "id=Control%20panel%20plan"):
            status, headers, body = self.live.ask("GET", "/api/plan?" + query + "&t=s3cret-key-0123456")
            self.assertEqual(status, 404, query)
            self.assertIn("application/json", headers["content-type"])
            self.assertEqual(json.loads(body), {"error": "no plan with that id"})

    def test_it_only_answers_get_and_head(self):
        for method in ("POST", "PUT", "DELETE"):
            self.assertEqual(self.live.ask(method, "/api/plan?id=tidy-plan-1201&t=s3cret-key-0123456")[0], 405, method)

    def test_the_route_is_known(self):
        self.assertEqual(server.route("/api/plan"), "plan")
        self.assertIsNone(server.route("/api/plan/x"))


class PlanDetail(unittest.TestCase):
    def setUp(self):
        self.prs = {pr["slug"]: pr for pr in server.plan_detail(plan_day(), "control-panel-plan-1203")["prs"]}

    def words(self, slug):
        return [(tick["word"], tick["done"]) for tick in self.prs[slug]["ticks"]]

    def test_each_pr_has_five_ticks_in_words(self):
        self.assertEqual(self.words("cp-alpha"), [("planned", True), ("being built", True), ("landed", True), ("tested", True), ("looked", True)])
        self.assertEqual(self.words("cp-gamma"), [("planned", True), ("being built", True), ("landed", False), ("tested", False), ("looked", False)])
        self.assertTrue(self.prs["cp-gamma"]["building_now"], "a live work folder holds it")

    def test_a_landed_pr_with_no_player_text_says_no_screen_change(self):
        self.assertEqual(self.words("cp-beta")[3:], [("tested", False), ("no screen change", True)])
        self.assertEqual(self.words("cp-gamma")[4][0], "looked", "not landed yet: whether it changes a screen is not known")

    def test_titles_are_plain_words_and_the_slug_and_merge_sit_behind(self):
        self.assertEqual(self.prs["cp-gamma"]["title"], "Gamma gets heavy words")
        self.assertEqual((self.prs["cp-alpha"]["slug"], self.prs["cp-alpha"]["sha"]), ("cp-alpha", "ab12cd34e"))

    def test_an_unknown_or_missing_key_is_none(self):
        for key in (None, "", "nope", "x", 3):
            self.assertIsNone(server.plan_detail(plan_day(), key))
        self.assertIsNone(server.plan_detail({}, "control-panel-plan-1203"))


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
                self.assertTrue(name in ("do_GET", "do_HEAD", "do_POST") or getattr(server.Handler, name) is server.Handler.refuse, name)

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
        live = Live(self, collect_fn=lambda: collect.snapshot(hours=1, projects=tmp, repo=tmp, audit=tmp, inbox=os.devnull, joblog=os.devnull))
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
const overnightFile = process.argv[8], wholeFile = process.argv[12], agentFile = process.argv[13], toolsMode = process.argv[14], planFile = process.argv[15];
const ids = JSON.parse(process.argv[2]), snapshot = JSON.parse(fs.readFileSync(process.argv[3], 'utf8')), code = fs.readFileSync(process.argv[4], 'utf8');
function Node(tag) { this.tagName = String(tag).toUpperCase(); this.children = []; this.className = ''; this.style = {}; this._text = ''; }
Node.prototype.appendChild = function (c) { this.children.push(c); return c; };
Node.prototype.replaceChildren = function () { this.children = Array.prototype.slice.call(arguments); };
let scrolled = [];
Node.prototype.scrollIntoView = function () { scrolled.push(this); };
Object.defineProperty(Node.prototype, 'textContent', {
  get() { return this._text + this.children.map(c => c.textContent).join(''); },
  set(v) { this._text = String(v); this.children = []; } });
const nodes = {};
ids.forEach(id => { nodes[id] = new Node('div'); });
let asked = [], replaced = [], timers = [], intervals = [];
const context = {
  console, URLSearchParams, Date, Math, String, Array, Error, isNaN, encodeURIComponent, Promise,
  document: { hidden: false, getElementById: id => nodes[id] || null, createElement: t => new Node(t), createTextNode: s => { const n = new Node('#text'); n._text = s; return n; },
              addEventListener() {} },
  location: { search: process.argv[5] || '', hash: process.argv[7] || '', pathname: '/' },
  history: { replaceState(state, title, url) { replaced.push(url); } },
  setInterval(fn) { intervals.push(fn); return 1; },
  setTimeout(fn) { timers.push(fn); return 1; },
  fetch: url => {
    asked.push(url);
    if (url.indexOf('/api/plan') === 0) {
      const plans = planFile ? JSON.parse(fs.readFileSync(planFile, 'utf8')) : {};
      const key = decodeURIComponent((url.match(/[?&]id=([^&]*)/) || [])[1] || '');
      return Promise.resolve({ ok: key in plans, status: key in plans ? 200 : 404, json: () => Promise.resolve(plans[key]) });
    }
    if (url.indexOf('/api/agent') === 0) {
      const gone = toolsMode === 'tools-404', bad = toolsMode === 'tools-fails';
      return Promise.resolve({ ok: !gone && !bad, status: gone ? 404 : bad ? 500 : 200, json: () => Promise.resolve(JSON.parse(fs.readFileSync(agentFile, 'utf8'))) });
    }
    const report = url.indexOf('/api/overnight') === 0 && overnightFile ? JSON.parse(fs.readFileSync(overnightFile, 'utf8')) : null;
    const whole = url.indexOf('/api/snapshot') === 0 && url.indexOf('slim=1') < 0 && wholeFile;
    const bad = process.argv[6] === 'fail' || (process.argv[6] === 'fail-overnight' && report) || (process.argv[11] === 'whole-fails' && whole);
    return Promise.resolve({ ok: !bad, status: bad ? 500 : 200, json: () => Promise.resolve(report || (whole ? JSON.parse(fs.readFileSync(wholeFile, 'utf8')) : snapshot)) });
  },
};
vm.runInNewContext(code, context);
setTimeout(async () => {
  const out = { asked, replaced };
  ids.forEach(id => { out[id] = nodes[id].textContent; });
  out.status_shown = nodes.status.style.display === 'block';
  out.cls = {};
  ids.forEach(id => { out.cls[id] = nodes[id].className; });
  out.sources = nodes.sources.children.map(c => ({cls: c.className, own: c._text,
    details: (c.children.find(d => d.tagName === 'DETAILS') || {textContent: null}).textContent}));
  out.views = { now: nodes['view-now'].style.display, overnight: nodes['view-overnight'].style.display };
  out.nav = { now: nodes['nav-now'].className, overnight: nodes['nav-overnight'].className };
  out.links = nodes['ov-links'].children.map(c => c.href);
  out.kinds = nodes['timeline-kinds'].children.map(c => c.className + '|' + c.textContent);
  const clickKind = process.argv[9];
  if (clickKind) {
    const chip = nodes['timeline-kinds'].children.find(c => c.textContent.indexOf(clickKind + ' ') === 0);
    chip.onclick();
    out.after_click = nodes.timeline.textContent;
    out.kinds_after = nodes['timeline-kinds'].children.map(c => c.className + '|' + c.textContent);
  }
  const walk = n => [n].concat(...n.children.map(walk));
  out.lanes = nodes.lanes.children.map(c => ({cls: c.className, open: !!c.open, text: c.textContent,
    ticks: walk(c).filter(n => /^tick /.test(n.className)).map(n => n.className.slice(5) + '|' + n.textContent)}));
  out.agent_blocks = walk(nodes.lanes).filter(n => n.className === 'agent').map(n => n.children.map(ch => ch.className + '|' + ch.textContent));
  out.needs_class = nodes['box-needs'].className;
  out.needs_display = nodes['box-needs'].style.display;
  const needIndex = process.argv[10];
  if (needIndex) {
    const item = nodes.needs.children[Number(needIndex)];
    const tag = item.children.find(c => /^chip how/.test(c.className));
    out.need = {cls: item.className, tab: item.tabIndex, chip: tag ? tag.className + '|' + tag.textContent : null};
    item.onclick();
    const spot = scrolled[scrolled.length - 1];
    const ids = Object.keys(nodes).filter(id => nodes[id] === spot);
    const details = spot && spot.children.find(c => c.tagName === 'DETAILS');
    out.jumped = spot ? {id: ids[0] || null, cls: spot.className, text: spot.textContent.slice(0, 80), details_open: details ? !!details.open : null,
                         open: walk(nodes.lanes).concat(walk(nodes['lanes-older'])).filter(n => n.tagName === 'DETAILS' && n.open).length,
                         older_open: !!nodes['older-lanes'].open, timeline_open: !!nodes['timeline-box'].open, branches_open: !!nodes['branches-box'].open,
                         sources_open: !!nodes['sources-box'].open} : null;
    timers.forEach(fn => fn());
    out.after_flash = spot ? spot.className : null;
  }
  const older = process.argv[11];
  if (older) {
    const button = nodes['problems-older'], pause = () => new Promise(done => setTimeout(done, 30));
    const read = () => ({button: button.textContent, shown: nodes['problems-more'].style.display, disabled: !!button.disabled,
                         worth: nodes.problems.textContent, routine: nodes['problems-routine'].textContent,
                         count: nodes['problems-count'].textContent, routine_count: nodes['routine-count'].textContent});
    out.older = {before: read()};
    button.onclick();
    out.older.loading = read();
    await pause();
    out.older.after = read();
    button.onclick();
    out.older.hidden = read();
    const askedBefore = asked.length;
    button.onclick();
    out.older.again = read();
    out.older.asked_again = asked.length - askedBefore;
  }
  if (planFile) {
    const pause = () => new Promise(done => setTimeout(done, 30));
    const plans = walk(nodes['health-plans']).filter(n => n.tagName === 'DETAILS' && /\bplan\b/.test(n.className));
    const fold = nodes['health-plans'].children.find(n => n.tagName === 'DETAILS' && !/\bplan\b/.test(n.className));
    out.plan_fold = fold ? {open: !!fold.open, summary: fold.children[0].textContent, inside: walk(fold).filter(n => /\bplan\b/.test(n.className)).length} : null;
    out.plan_summaries = plans.map(n => n.children[0].textContent);
    plans.forEach(n => { n.open = true; n.ontoggle(); });
    await pause();
    out.plan_bodies = plans.map(n => n.children[1].textContent);
    out.plan_ticks = plans.map(n => walk(n).filter(t => /^tick /.test(t.className)).map(t => t.className.slice(5) + '|' + t.textContent));
    out.plan_titles = plans.map(n => walk(n).filter(t => t.className === 'prtitle').map(t => t.textContent));
    out.plan_asked = asked.filter(u => u.indexOf('/api/plan') === 0);
    const waiting = nodes['health-waiting'];
    out.waiting = {text: waiting.textContent, shown: waiting.style.display};
    if (waiting.onclick) { waiting.onclick(); out.waiting.timeline_open = !!nodes['timeline-box'].open; }
  }
  if (toolsMode) {
    const pause = () => new Promise(done => setTimeout(done, 30));
    const lists = walk(nodes.lanes).filter(n => n.tagName === 'DETAILS' && n.children[0] && n.children[0].textContent === 'Last tool calls');
    out.tools_closed = lists.map(n => ({open: !!n.open, text: n.textContent}));
    lists.forEach(n => { n.open = true; n.ontoggle(); });
    out.tools_loading = lists.map(n => n.textContent);
    await pause();
    out.tools = lists.map(n => n.textContent);
    out.tools_asked = asked.filter(u => u.indexOf('/api/agent') === 0);
    lists.forEach(n => { n.open = false; n.ontoggle(); n.open = true; n.ontoggle(); });
    await pause();
    out.tools_asked_again = asked.filter(u => u.indexOf('/api/agent') === 0);
    if (toolsMode === 'tools-state') {
      // The running agents finish; the next refresh rebuilds the page with their new state, and one after it changes nothing.
      const refreshes = () => intervals.forEach(fn => fn());
      snapshot.agents.forEach(a => { if (a.state === 'started') a.state = 'finished'; });
      refreshes();
      await pause();
      out.tools_asked_state = asked.filter(u => u.indexOf('/api/agent') === 0);
      refreshes();
      await pause();
      out.tools_asked_settled = asked.filter(u => u.indexOf('/api/agent') === 0);
    }
  }
  console.log(JSON.stringify(out));
}, 100);
"""


@unittest.skipUnless(shutil.which("node"), "node is not installed")
def twin_day():
    """busy_day plus a newer run of old20: same lane name, same PR, and the same routine note as the old one."""
    base = busy_day()
    old = next(card for card in base["agents"] if card["label"] == "build:old20")
    twin = dict(old, id="build:old20:again", run="wf_old20_again", last_activity="2026-12-04T02:00:00Z", started="2026-12-04T02:00:00Z",
                result=dict(old["result"], problems=["The twin kept note", "Not shipped, as asked."]))
    return with_glance(dict(base, agents=base["agents"] + [twin]))


class PageRuns(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.tmp, True)
        for name, text in (("harness.js", HARNESS), ("page.js", page_script()), ("snapshot.json", json.dumps(FIXTURE))):
            with open(os.path.join(self.tmp, name), "w", encoding="utf-8") as handle:
                handle.write(text)

    def run_page(self, query="", snapshot=None, fail=False, view="", overnight=None, fail_mode="", click="", need="", older="", whole=None, tools="", agent=None,
                 plans=None):
        if plans is not None:
            with open(os.path.join(self.tmp, "plans.json"), "w", encoding="utf-8") as handle:
                json.dump(plans, handle)
        if whole is not None:
            with open(os.path.join(self.tmp, "whole.json"), "w", encoding="utf-8") as handle:
                json.dump(whole, handle)
        if agent is not None:
            with open(os.path.join(self.tmp, "agent.json"), "w", encoding="utf-8") as handle:
                json.dump(agent, handle)
        if snapshot is not None:
            with open(os.path.join(self.tmp, "snapshot.json"), "w", encoding="utf-8") as handle:
                json.dump(snapshot, handle)
        if overnight is not None:
            with open(os.path.join(self.tmp, "overnight.json"), "w", encoding="utf-8") as handle:
                json.dump(overnight, handle)
        ids = json.dumps(re.findall(r'id="([^"]+)"', page_text()))
        run = subprocess.run(["node", os.path.join(self.tmp, "harness.js"), ids, os.path.join(self.tmp, "snapshot.json"),
                              os.path.join(self.tmp, "page.js"), query, "fail" if fail else fail_mode, view,
                              os.path.join(self.tmp, "overnight.json") if overnight is not None else "", click, str(need), older,
                              os.path.join(self.tmp, "whole.json") if whole is not None else "",
                              os.path.join(self.tmp, "agent.json") if agent is not None else "", tools,
                              os.path.join(self.tmp, "plans.json") if plans is not None else ""],
                             capture_output=True, text=True, timeout=30)
        self.assertEqual(run.returncode, 0, run.stderr)
        return json.loads(run.stdout)

    def test_the_help_numbers_come_from_the_limits(self):
        out = self.run_page()
        self.assertEqual((out["limit-stuck-agent"], out["limit-stuck-lock"]), ("15", "75"))
        snap = dict(FIXTURE, glance=dict(FIXTURE["glance"], limits=dict(collect.glance.DEFAULTS, silent_agent_min=45, stuck_lock_min=90)))
        out = self.run_page(snapshot=snap)
        self.assertEqual((out["limit-stuck-agent"], out["limit-stuck-lock"]), ("45", "90"))
        bad = dict(FIXTURE, glance=dict(FIXTURE["glance"], limits={"silent_agent_min": "x"}))
        self.assertEqual(self.run_page(snapshot=bad)["limit-stuck-agent"], "", "a bad value leaves the page's own number (the harness starts empty)")

    def older_days(self):
        """The slim snapshot the page gets and the whole one a tap fetches (busy_day: two old lanes, one worth a look and one routine each)."""
        full = busy_day()
        return server.page_view(full), full

    def test_older_problems_are_one_tap_away(self):
        slim, whole = self.older_days()
        out = self.run_page(snapshot=slim, whole=whole, older="tap")["older"]
        self.assertEqual((out["before"]["count"], out["before"]["routine_count"]), ("8", "8"))
        self.assertEqual(out["before"]["shown"], "block")
        self.assertIn("Show 4 more from lanes that ended over 12 hours ago (2 worth a look, 2 routine)", out["before"]["button"])
        self.assertNotIn("old14", out["before"]["worth"])
        self.assertTrue(out["loading"]["disabled"])
        self.assertIn("Loading", out["loading"]["button"])
        after = out["after"]
        self.assertEqual((after["count"], after["routine_count"]), ("10", "10"))
        self.assertIn("The owner must pick for old14", after["worth"])
        self.assertIn("The owner must pick for old20", after["worth"])
        self.assertIn("The owner must pick for near1", after["worth"])
        self.assertIn("Not shipped, as asked.", after["routine"])
        self.assertEqual(after["worth"].count("The owner must pick for near1"), 1, "a problem the slim snapshot had is not listed twice")
        self.assertIn("Hide the problems", after["button"])
        self.assertEqual(out["hidden"]["count"], "8")
        self.assertNotIn("old14", out["hidden"]["worth"])
        self.assertIn("Show 4 more", out["hidden"]["button"])
        self.assertEqual(out["again"]["count"], "10")
        self.assertEqual(out["asked_again"], 0, "the whole snapshot is fetched once")

    def test_the_tap_keeps_a_left_out_twin_lanes_problems_apart_from_the_kept_ones(self):
        """Two lanes named alike with the same PR and note: the tap shows both notes, and adds exactly the count the button named."""
        whole = twin_day()
        slim = server.page_view(whole)
        left = slim["glance"]["problems"]["left_out"]
        out = self.run_page(snapshot=slim, whole=whole, older="tap")["older"]
        before, after = out["before"], out["after"]
        self.assertEqual(left["routine"], 2)  # old14's note and the old old20's, which reads like the kept twin's
        self.assertEqual(after["routine"].count("Not shipped, as asked."), before["routine"].count("Not shipped, as asked.") + 2,
                         "the old twin's note is its own problem, not a duplicate of the kept twin's")
        self.assertEqual(int(after["count"]) - int(before["count"]), left["worth"])
        self.assertEqual(int(after["routine_count"]) - int(before["routine_count"]), left["routine"])

    def test_the_tap_fetches_the_whole_snapshot_with_the_key_and_a_failure_can_be_retried(self):
        slim, whole = self.older_days()
        run = self.run_page(query="?t=abc", snapshot=slim, whole=whole, older="tap")
        self.assertEqual(run["asked"], ["/api/snapshot?slim=1&t=abc", "/api/snapshot?t=abc"])
        run = self.run_page(snapshot=slim, whole=whole, older="whole-fails")["older"]
        self.assertIn("Could not load them (HTTP 500)", run["after"]["button"])
        self.assertIn("Show 4 more", run["after"]["button"])
        self.assertEqual(run["after"]["count"], "8")
        self.assertFalse(run["after"]["disabled"])

    def test_without_problems_left_out_there_is_no_tap(self):
        out = self.run_page(snapshot=with_glance(FIXTURE))
        self.assertEqual(out["problems-count"], "0")
        out = self.run_page(snapshot=server.page_view(with_glance(FIXTURE)), whole=FIXTURE, older="tap")["older"]
        self.assertEqual(out["before"]["shown"], "none")

    def sourced(self, sources, generated_s=3, limits=None):
        """FIXTURE collected `generated_s` seconds ago with these sources, its glance recomputed and cut as the page gets it."""
        now = time.time()
        stamp = lambda seconds: datetime.datetime.fromtimestamp(now - seconds, datetime.timezone.utc).isoformat()
        snap = dict(FIXTURE, generated=stamp(generated_s),
                    sources={name: dict(source, as_of=stamp(source["as_of"]) if isinstance(source.get("as_of"), (int, float)) else None)
                             for name, source in sources.items()})
        snap = with_glance(snap)
        if limits:
            snap["glance"]["limits"] = dict(snap["glance"]["limits"], **limits)
        return server.page_view(snap)

    def test_the_header_says_when_the_snapshot_was_collected_and_turns_red_when_late(self):
        out = self.run_page(snapshot=self.sourced({}, generated_s=3))
        self.assertRegex(out["refreshed"], r"^Updated .+, (just now|\d seconds? ago)$")
        self.assertEqual(out["cls"]["refreshed"], "", "a fresh snapshot with every source read is not red")
        out = self.run_page(snapshot=self.sourced({}, generated_s=600))
        self.assertRegex(out["refreshed"], r"^Updated .+, 10 minutes ago$")
        self.assertEqual(out["cls"]["refreshed"], "red", "a snapshot collected 10 minutes ago is late")
        out = self.run_page(snapshot=self.sourced({}, generated_s=600, limits={"late_refresh_s": 900}))
        self.assertEqual(out["cls"]["refreshed"], "", "the late limit comes from the thresholds")

    def test_a_snapshot_a_slow_collect_left_old_on_arrival_is_not_red(self):
        # generated is stamped when a collect starts; a busy machine's 8 s collect and the cache's wait put a normal refresh at ~16 s
        out = self.run_page(snapshot=self.sourced({}, generated_s=16))
        self.assertRegex(out["refreshed"], r"^Updated .+, 1[67] seconds ago$")
        self.assertEqual(out["cls"]["refreshed"], "", "a just-fetched snapshot is not late")
        out = self.run_page(snapshot=self.sourced({}, generated_s=8, limits={"late_refresh_s": 5}))
        self.assertEqual(out["cls"]["refreshed"], "", "red counts from this tab's last fetch, not from the snapshot's stamp")
        out = self.run_page(snapshot=self.sourced({}, generated_s=16, limits={"late_refresh_s": 5}))
        self.assertEqual(out["cls"]["refreshed"], "red", "a snapshot three limits old on arrival means the server's cache is stuck")

    def test_a_failed_source_is_a_red_sentence_with_its_error_behind_details(self):
        sources = {"ci_due": {"ok": False, "as_of": None, "error": "exit 2: tools/ci_due.py: no such file", "detail": None,
                              "label": "the full-check schedule"},
                   "run_log": {"ok": True, "as_of": 7200, "error": None, "detail": None, "label": "the log of checks and runs"}}
        out = self.run_page(snapshot=self.sourced(sources))
        first = out["sources"][0]
        self.assertEqual((first["cls"], first["own"]), ("red", "The full-check schedule could not be read."))
        self.assertIn("exit 2: tools/ci_due.py: no such file", first["details"])
        self.assertNotIn("ci_due.py", out["sources"][0]["own"] + out["sources"][1]["own"], "the raw error stays behind the tap")
        self.assertEqual(out["sources"][1]["own"], "The log of checks and runs last changed 2 hours ago.")
        self.assertEqual(out["sources-count"], "Where the data comes from (2, 1 could not be read)")
        self.assertEqual(out["cls"]["sources-count"], "red")
        self.assertTrue(out["refreshed"].endswith(", 1 source could not be read"), out["refreshed"])
        self.assertEqual(out["cls"]["refreshed"], "red", "a failed source turns the header red even when the snapshot is fresh")

    def test_the_needs_item_for_a_failed_source_opens_the_sources_box(self):
        sources = {"heavy_queue": {"ok": False, "as_of": None, "error": "heavy.sh is missing", "detail": None, "label": "the heavy lock queue"}}
        snap = self.sourced(sources)
        index = [item["kind"] for item in snap["glance"]["needs_you"]].index("source")
        self.assertEqual(snap["glance"]["needs_you"][index]["target"], {"box": "sources"})
        out = self.run_page(snapshot=snap, need=index)
        self.assertEqual(out["jumped"]["id"], "sources-box")
        self.assertTrue(out["jumped"]["sources_open"])

    def test_an_old_fetch_of_main_is_amber_and_an_old_log_is_not(self):
        def source(label, hours, detail=None):
            return {"ok": True, "as_of": hours * 3600, "error": None, "detail": detail, "label": label}
        sources = {"origin_main": source("the list of merges on main", 7), "run_log": source("the log of checks and runs", 30),
                   "jobs_log": {"ok": True, "as_of": None, "error": None, "detail": "nothing written yet", "label": "the log of big jobs"}}
        out = self.run_page(snapshot=self.sourced(sources))
        by = {item["own"]: item["cls"] for item in out["sources"]}
        self.assertEqual(by["The list of merges on main last changed 7 hours ago."], "amber")
        self.assertEqual(by["The log of checks and runs last changed 1 day ago."], "", "a source with no limit is never amber")
        self.assertEqual(by["The log of big jobs: nothing written yet."], "")
        self.assertEqual(out["sources-count"], "Where the data comes from (3)")
        self.assertEqual(out["cls"]["refreshed"], "", "an old fetch alone does not turn the header red")
        out = self.run_page(snapshot=self.sourced(dict(sources, origin_main=source("the list of merges on main", 3))))
        self.assertEqual(out["sources"][1]["cls"], "", "a fetch inside the limit is not amber")
        out = self.run_page(snapshot=self.sourced(sources, limits={"stale_fetch_hours": 8}))
        self.assertEqual(out["sources"][1]["cls"], "", "the limit comes from the thresholds through the slim snapshot")

    def test_the_main_checkout_reads_as_a_sentence_and_is_amber_only_when_collect_says_so(self):
        def checkout(behind, amber, detail):
            return {"ok": True, "as_of": None, "error": None, "detail": detail, "label": "the main checkout", "behind": behind, "amber": amber}
        said = "12 changes behind main, so a session reading it sees older docs; Mission itself reads main"
        out = self.run_page(snapshot=self.sourced({"checkout": checkout(12, True, said)}))
        self.assertEqual((out["sources"][0]["own"], out["sources"][0]["cls"]),
                         ("The main checkout is 12 changes behind main, so a session reading it sees older docs; Mission itself reads main.", "amber"))
        out = self.run_page(snapshot=self.sourced({"checkout": checkout(12, False, said)}))
        self.assertEqual(out["sources"][0]["cls"], "", "behind but inside its grace: not amber")
        out = self.run_page(snapshot=self.sourced({"checkout": checkout(0, False, "level with main")}))
        self.assertEqual(out["sources"][0]["own"], "The main checkout is level with main.")
        self.assertEqual(out["sources-count"], "Where the data comes from (1)", "never counted as a failure")

    def test_the_script_is_valid(self):
        run = subprocess.run(["node", "--check", os.path.join(self.tmp, "page.js")], capture_output=True, text=True, timeout=30)
        self.assertEqual(run.returncode, 0, run.stderr)

    def test_it_renders_the_summary_the_lanes_and_the_folds(self):
        out = self.run_page()
        self.assertEqual(out["asked"], ["/api/snapshot?slim=1"])
        self.assertFalse(out["status_shown"], out["status"])
        self.assertIn("running one", out["now-lanes"])
        self.assertIn("busy: a ship in w11, for 30 s", out["now-lock"])
        self.assertIn("1 job is waiting", out["now-lock"])
        self.assertIn("failed: Boom", out["needs"])
        self.assertEqual(out["needs_display"], "block")
        self.assertEqual(out["needs-title"], "2 things need you")
        self.assertIn("One worktree holds work that is not on main: reclaimer-w11 (vkit-merchant", out["needs"])
        self.assertIn("Full CI passed", out["health-ci"])
        self.assertIn("(on b8631bc)", out["health-ci"])
        self.assertIn("next due after 5 more game-code merges", out["health-ci"])
        self.assertIn("15 of 64 changes have landed", out["health-plans"])
        self.assertIn("landed", out["last12"])
        self.assertIn("maybe stalled", out["last12"])
        self.assertNotIn("stuck", out["last12"])
        self.assertIn("7f7d47f", out["merges"])
        self.assertNotIn("7f7d47fc", out["merges"])  # hashes cut to 7
        self.assertIn("vkit-merchant", out["branches"])
        self.assertIn("tools/ship.sh x", out["queue"])
        self.assertIn("tools/verify.sh", out["queue"])
        self.assertIn("context 800k", out["sessions"])
        self.assertTrue(out["refreshed"].startswith("Updated "), out["refreshed"])

    def test_a_quiet_day_says_nothing_runs_and_nothing_needs_you(self):
        quiet = with_glance(dict(FIXTURE, agents=[], pipeline=dict(FIXTURE["pipeline"], worktrees=[]),
                                 queue={"held": False, "free": True, "holder": None, "waiters": [], "lines": []}))
        out = self.run_page(snapshot=quiet)
        self.assertEqual(out["now-lanes"], "Nothing is running.")
        self.assertIn("The heavy lock (one big job at a time) is free.", out["now-lock"])
        self.assertEqual(out["needs"], "")
        self.assertEqual(out["needs_display"], "none", "the attention strip is hidden when nothing waits")
        self.assertIn("The lock is free.", out["queue"])
        self.assertIn("No agent ran", out["lanes"][0]["text"])
        self.assertFalse(out["status_shown"], out["status"])

    def test_a_pr_line_shows_its_stages_its_merge_and_hides_the_technical_part(self):
        def agent(label, state="finished", **extra):
            parts = collect.parse_label(label)
            return card(label, state, 60, kind=parts["kind"], slug=parts["slug"], source="workflow", run="wf_1", workflow="vkit3-lane",
                        last_activity="2026-12-04T02:00:00Z", started="2026-12-04T01:00:00Z", **extra)
        agents = [agent("build[sonnet-high]:vkit-creative"), agent("check[opus-high]:vkit-creative", result={"merged": False, "problems": []}),
                  agent("land[opus-medium]:vkit-creative", result={"merged": True, "mergeHash": "ceebeca68"}),
                  agent("build[sonnet-high]:vkit-horse", "started")]
        merges = [{"sha": "ceebeca68", "time": "2026-12-04T02:00:00Z", "subject": "Merge vkit-creative: vkit-creative: the creative inventory"}]
        snap = with_glance(dict(FIXTURE, agents=agents, pipeline=dict(FIXTURE["pipeline"], merges=merges)))
        out = self.run_page(snapshot=snap)
        self.assertEqual(len(out["lanes"]), 1)
        lane = out["lanes"][0]
        self.assertEqual((lane["cls"], lane["open"]), ("lane running", True))
        self.assertIn("vkit3-lane", lane["text"])
        self.assertIn("running, 1 PR in hand, 1/2 landed so far", lane["text"])
        self.assertIn("the creative inventory", lane["text"])
        self.assertIn("landed ceebeca", lane["text"])
        # the PR in hand first, then the landed one with its three stages in order
        self.assertEqual(lane["ticks"], ["running|\u2026 build", "done|\u2713 build", "done|\u2713 check", "done|\u2713 land"])
        self.assertIn("Now running a command.", lane["text"])
        self.assertNotIn("not merged", lane["text"])  # a check never merges, and the PR line carries the merge
        self.assertIn("Details (3 agents)", lane["text"])
        self.assertIn("worktree reclaimer-w4", lane["text"])  # one tap away, inside the details
        self.assertIn("building vkit-horse, running a command", out["now-lanes"])

    def test_a_failed_agent_that_was_redone_reads_grey_and_one_that_was_not_reads_red(self):
        def agent(label, state, run, ended, **extra):
            parts = collect.parse_label(label)
            return card(label, state, 60, id=label + "@" + run, kind=parts["kind"], slug=parts["slug"], source="workflow", run=run, workflow="lane-" + run,
                        last_activity=ended, started="2026-12-04T01:00:00Z", **extra)
        agents = [agent("read[sonnet-high]:redone-one", "failed", "wf_a", "2026-12-04T01:10:00Z", error="context exhausted"),
                  agent("read[opus-medium]:redone-one", "finished", "wf_b", "2026-12-04T02:00:00Z"),
                  agent("build[sonnet-high]:alone", "failed", "wf_c", "2026-12-04T02:10:00Z", error="gave up"),
                  dict(agent("build[sonnet-high]:ended-one", "started", "wf_d", "2026-12-04T01:20:00Z", session_ended=True), idle_s=600),
                  agent("build[opus-high]:ended-one", "finished", "wf_e", "2026-12-04T02:20:00Z")]
        snap = with_glance(dict(FIXTURE, agents=agents))
        out = self.run_page(snapshot=snap)
        blocks = {lines[0].split("|", 1)[1]: lines for lines in out["agent_blocks"]}
        redone = blocks["read[sonnet-high]:redone-one"]
        self.assertTrue(redone[1].startswith("meta|failed, then redone and finished, "), redone[1])
        self.assertIn("meta|context exhausted", redone)
        alone = blocks["build[sonnet-high]:alone"]
        self.assertTrue(alone[1].startswith("|failed, "), alone[1])
        self.assertNotIn("then redone", alone[1])
        self.assertIn("red|gave up", alone)
        ended = blocks["build[sonnet-high]:ended-one"]
        self.assertTrue(ended[1].startswith("meta|ended, then redone and finished, "), ended[1])
        self.assertNotIn("quiet", ended[1])
        # Outside Details too: a redone lane has no red border, no "failed" count and a grey redo tick; the one not redone stays red.
        lanes = {re.match(r"lane-wf_.", lane["text"]).group(0): lane for lane in out["lanes"]}
        for name, tick in (("lane-wf_a", "redone|\u21bb read"), ("lane-wf_d", "redone|\u21bb build")):
            self.assertEqual((lanes[name]["cls"], lanes[name]["ticks"]), ("lane", [tick]), name)
            self.assertNotIn("failed", lanes[name]["text"].split("Details")[0], name)
        self.assertIn("not landed", lanes["lane-wf_d"]["text"])
        self.assertNotIn("failed, not landed", lanes["lane-wf_d"]["text"])
        self.assertEqual((lanes["lane-wf_c"]["cls"], lanes["lane-wf_c"]["ticks"]), ("lane badlane", ["failed|\u2717 build"]))
        self.assertIn("1 failed", lanes["lane-wf_c"]["text"])
        with open(PAGE, encoding="utf-8") as handle:
            page = handle.read()
        marks = re.search(r"var MARK = \{([^}]*)\}", page).group(1)
        for state in re.findall(r"(\w+):", marks):
            self.assertRegex(page, r"\.tick\.%s \{[^}]*color" % state, "every tick state has its own colour")
        self.assertEqual([item["kind"] for item in snap["glance"]["needs_you"] if item["kind"] == "failed"], ["failed"], "only the one not redone asks")
        slim = {card["label"]: card.get("redone_by") for card in server.page_view(snap)["agents"]}
        self.assertEqual(slim, {"read[sonnet-high]:redone-one": "read[opus-medium]:redone-one@wf_b", "read[opus-medium]:redone-one": None,
                                "build[sonnet-high]:alone": None, "build[sonnet-high]:ended-one": "build[opus-high]:ended-one@wf_e",
                                "build[opus-high]:ended-one": None}, "the slim snapshot the page asks for carries redone_by")

    def test_an_ended_agent_that_was_not_redone_draws_its_own_tick_and_its_lane_is_not_busy(self):
        # mission-ended-not-running: it said "... build" (running) and showed the lane busy while the strip said "ended without a result".
        def agent(label, state, run, ended, **extra):
            parts = collect.parse_label(label)
            return card(label, state, 600, id=label + "@" + run, kind=parts["kind"], slug=parts["slug"], source="workflow", run=run, workflow="lane-" + run,
                        last_activity=ended, started="2026-12-04T01:00:00Z", **extra)
        agents = [agent("build[sonnet-high]:half", "started", "wf_a", "2026-12-04T01:20:00Z", session_ended=True),
                  agent("build[sonnet-high]:lost", "started", "wf_b", "2026-12-04T01:20:00Z", session_ended=True),
                  agent("build[opus-high]:lost", "finished", "wf_c", "2026-12-04T02:20:00Z")]
        snap = with_glance(dict(FIXTURE, agents=agents))
        out = self.run_page(snapshot=snap)
        lanes = {re.match(r"lane-wf_.", lane["text"]).group(0): lane for lane in out["lanes"]}
        self.assertEqual((lanes["lane-wf_a"]["cls"], lanes["lane-wf_a"]["ticks"]), ("lane", ["ended|\u25a0 build"]))
        self.assertNotIn("running", lanes["lane-wf_a"]["text"].split("Details")[0])
        self.assertEqual(lanes["lane-wf_b"]["ticks"], ["redone|\u21bb build"], "a redone ended card keeps its redo tick")
        self.assertNotIn("building half", out["now-lanes"])
        # mission-ended-not-running-fix: its Details said "started, ..., quiet 10 min" under the grey tick; now they say it ended.
        blocks = {lines[0].split("|", 1)[1]: lines for lines in out["agent_blocks"]}
        half = blocks["build[sonnet-high]:half"][1]
        self.assertTrue(half.startswith("|ended without a result, "), half)
        self.assertRegex(half, r", ended [-0-9 ]*\d\d:\d\d$")
        self.assertNotIn("quiet", half)
        self.assertTrue(blocks["build[sonnet-high]:lost"][1].startswith("meta|ended, then redone and finished, "), "a redone one keeps its words")
        self.assertEqual({card["label"]: card.get("ended_no_result") for card in server.page_view(snap)["agents"]},
                         {"build[sonnet-high]:half": True, "build[sonnet-high]:lost": None, "build[opus-high]:lost": None},
                         "the slim snapshot carries ended_no_result")
        with open(PAGE, encoding="utf-8") as handle:
            page = handle.read()
        self.assertRegex(page, r"\.tick\.ended \{[^}]*color: var\(--dim\)", "the grey the Needs strip's heads-up chip uses")
        self.assertIn("ended without a result", re.search(r"What is this\?</summary>Only what waits.*?</details>", page, re.S).group(0))

    def test_problems_worth_a_look_leave_routine_notes_out_of_the_count(self):
        agents = [card("build:open", "finished", 60, kind="build", slug="open",
                       result={"merged": False, "problems": ["Not shipped, as asked: a check reads it first.", "The spec is wrong about X."]})]
        out = self.run_page(snapshot=with_glance(dict(FIXTURE, agents=agents)))
        self.assertEqual((out["problems-count"], out["routine-count"]), ("1", "1"))
        self.assertIn("The spec is wrong about X.", out["problems"])
        self.assertIn("Not shipped, as asked", out["problems-routine"])

    def test_a_first_failure_says_never_refreshed(self):
        out = self.run_page(fail=True)
        self.assertTrue(out["status_shown"])
        self.assertIn("HTTP 500", out["status"])
        self.assertIn("never refreshed", out["refreshed"])

    def test_a_label_with_markup_stays_text(self):
        out = self.run_page()
        self.assertIn("<img src=x onerror=alert(1)>", out["needs"])
        self.assertIn("<script>alert(2)</script>", out["needs"])

    REPORT = {"generated": "2026-12-04T03:00:00Z", "since": "2026-12-03T20:00:00Z", "since_source": "handoff",
              "since_label": "the newest handoff, night.md", "clamped": False,
              "counts": {"merges": 2, "agents_finished": 3, "agents_failed": 1, "agents_unshipped": 1, "ci_runs": 3, "ci_green": 1, "ci_red": 2,
                         "heavy_jobs": 5, "heavy_failed": 1, "verify_runs": 7, "verify_failed": 2, "problems": 2, "events": 9},
              "unshipped": [{"label": "built-not-shipped", "commit": "def5678", "branch": "mission-x"}],
              "failed": [{"label": "crashed <b>one</b>", "error": "agent crashed"}],
              "problems": [{"label": "built", "text": "owner must pick", "time": "2026-12-03T22:10:00Z"}],
              "events": [{"time": "2026-12-03T22:10:00Z", "ts": 1796335800, "kind": "merge", "tone": "ok", "text": "Merge x", "machine": None, "hash": "abc"}]}

    def test_the_timeline_lists_the_events_and_hides_heavy_jobs_until_asked(self):
        out = self.run_page()
        self.assertIn("Merge x: y", out["timeline"])
        self.assertIn("full CI RED", out["timeline"])
        self.assertIn("t14", out["timeline"])
        self.assertIn("[note] <b>hello</b>", out["timeline"])  # markup in an event stays text
        self.assertNotIn("heavy job", out["timeline"])
        self.assertEqual(out["timeline-count"], "3")
        self.assertIn("chip kind off|heavy 1", out["kinds"])
        self.assertIn("chip kind|merge 1", out["kinds"])
        self.assertLess(out["timeline"].index("Merge x: y"), out["timeline"].index("full CI RED"))

    def test_a_verify_is_a_timeline_kind_hidden_until_asked(self):
        verify = [{"time": "2026-12-04T02:55:00Z", "ts": collect.parse_time("2026-12-04T02:55:00Z"), "kind": "verify", "tone": "bad",
                   "text": "verify FAILED on mission-x (abc1234) in 1m10s", "machine": "omen-cachyos", "hash": "abc1234def"}]
        snap = dict(FIXTURE, timeline=FIXTURE["timeline"] + verify)
        out = self.run_page(snapshot=snap)
        self.assertIn("chip kind off|verify 1", out["kinds"])
        self.assertNotIn("verify FAILED", out["timeline"])
        shown = self.run_page(snapshot=snap, click="verify")
        self.assertIn("verify FAILED on mission-x (abc1234) in 1m10s", shown["after_click"])
        self.assertIn("omen-cachyos", shown["after_click"])
        self.assertIn("chip kind|verify 1", shown["kinds_after"])

    def test_a_kind_chip_shows_or_hides_its_events(self):
        shown = self.run_page(click="heavy")
        self.assertIn("heavy job exit 0 after 6m", shown["after_click"])
        self.assertIn("chip kind|heavy 1", shown["kinds_after"])
        hidden = self.run_page(click="merge")
        self.assertNotIn("Merge x: y", hidden["after_click"])
        self.assertIn("full CI RED", hidden["after_click"])
        self.assertIn("chip kind off|merge 1", hidden["kinds_after"])

    def test_an_empty_timeline_says_so(self):
        out = self.run_page(snapshot=dict(FIXTURE, timeline=[]))
        self.assertIn("no events in the window", out["timeline"])
        self.assertEqual(out["timeline-count"], "0")

    def test_a_snapshot_without_a_timeline_still_renders(self):
        quiet = {key: value for key, value in FIXTURE.items() if key != "timeline"}
        out = self.run_page(snapshot=quiet)
        self.assertFalse(out["status_shown"], out["status"])
        self.assertIn("running one", out["now-lanes"])

    def test_a_snapshot_without_a_glance_still_renders(self):
        old = {key: value for key, value in FIXTURE.items() if key != "glance"}
        out = self.run_page(snapshot=old)
        self.assertFalse(out["status_shown"], out["status"])
        self.assertEqual(out["now-lanes"], "Nothing is running.")
        self.assertIn("7f7d47f", out["merges"])

    def test_the_default_view_is_now_and_asks_only_for_the_snapshot(self):
        out = self.run_page()
        self.assertEqual(out["asked"], ["/api/snapshot?slim=1"])
        self.assertEqual(out["views"], {"now": "block", "overnight": "none"})
        self.assertEqual(out["nav"], {"now": "on", "overnight": ""})

    def test_the_overnight_report_says_how_many_verifies_it_counted_and_when_that_is_a_floor(self):
        report = dict(self.REPORT, verify_capped=True)
        out = self.run_page(view="#overnight", overnight=report)
        self.assertIn("verifies at least 7 (2 failed)", out["ov-counts"])

    def test_the_overnight_view_asks_for_the_report_and_shows_it(self):
        out = self.run_page(view="#overnight", overnight=self.REPORT)
        self.assertEqual(out["asked"], ["/api/snapshot?slim=1", "/api/overnight?"])
        self.assertEqual(out["views"], {"now": "none", "overnight": "block"})
        self.assertEqual(out["nav"], {"now": "", "overnight": "on"})
        self.assertIn("the newest handoff, night.md", out["ov-since"])
        counts = out["ov-counts"]
        for word in ("merges 2", "agents finished 3", "failed 1", "unshipped 1", "CI runs 3 (1 green, 2 red)", "heavy jobs 5 (1 failed)", "verifies 7 (2 failed)", "problems 2"):
            self.assertIn(word, counts)
        self.assertIn("built-not-shipped, commit def5678 on mission-x", out["ov-unshipped"])
        self.assertIn("crashed <b>one</b>: agent crashed", out["ov-failed"])
        self.assertIn("built: owner must pick", out["ov-problems"])
        self.assertIn("Merge x", out["ov-events"])
        self.assertEqual(out["ov-events-count"], "1")
        self.assertEqual(out["links"], ["?since=6h#overnight", "?since=12h#overnight", "?since=24h#overnight", "?since=handoff#overnight"])
        self.assertFalse(out["status_shown"], out["status"])

    def test_the_since_and_the_token_go_on_the_report_request_but_not_the_links(self):
        out = self.run_page("?since=21:30&t=a%2Bb", view="#overnight", overnight=self.REPORT)
        self.assertEqual(out["asked"], ["/api/snapshot?slim=1&t=a%2Bb", "/api/overnight?since=21%3A30&t=a%2Bb"])
        self.assertEqual(out["links"][1], "?since=12h#overnight")

    def test_the_key_leaves_the_address_after_the_first_visit(self):
        out = self.run_page("?since=21:30&t=a%2Bb", view="#overnight", overnight=self.REPORT)
        self.assertEqual(out["replaced"], ["/?since=21%3A30#overnight"])
        self.assertEqual(self.run_page("?t=k")["replaced"], ["/"])
        self.assertEqual(self.run_page("?since=6h")["replaced"], [], "an address without the key is left alone")
        self.assertEqual(self.run_page()["replaced"], [])

    def test_an_empty_report_says_none(self):
        empty = dict(self.REPORT, unshipped=[], failed=[], problems=[], events=[],
                     counts=dict(self.REPORT["counts"], agents_failed=0, agents_unshipped=0, ci_red=0, heavy_failed=0, problems=0))
        out = self.run_page(view="#overnight", overnight=empty)
        for part in ("ov-unshipped", "ov-failed", "ov-problems"):
            self.assertEqual(out[part], "none")
        self.assertIn("nothing happened", out["ov-events"])

    def test_a_failed_report_shows_the_error_and_the_snapshot_stays(self):
        out = self.run_page(view="#overnight", overnight=self.REPORT, fail_mode="fail-overnight")
        self.assertTrue(out["status_shown"])
        self.assertIn("HTTP 500", out["status"])
        self.assertIn("Merge x: y", out["timeline"])

    def trouble(self):
        """The fixture with a red CI and eight lanes ahead of the failed agent's, so its lane sits under "older lanes"."""
        extra = [card("build:fresh%d" % number, "finished", 60, slug="fresh%d" % number, last_activity="2026-12-04T02:%02d:00Z" % number)
                 for number in range(6)]
        pipeline = dict(FIXTURE["pipeline"], last_ci={"time": "2026-12-03T18:49:30-0600", "sha": "b8631bc598", "result": "failed",
                                                      "failing": ["RestartSuite"]})
        return server.page_view(with_glance(dict(FIXTURE, agents=FIXTURE["agents"] + extra, pipeline=pipeline)))

    def test_needs_you_items_are_taps(self):
        snap = self.trouble()
        self.assertEqual([item["kind"] for item in snap["glance"]["needs_you"]], ["ci", "failed", "worktree"])
        out = self.run_page(snapshot=snap, need=0)
        self.assertEqual(out["need"], {"cls": "red jump", "tab": 0, "chip": "chip how failed|failed"})

    def test_each_needs_item_wears_a_chip_saying_how_it_waits(self):
        snap = self.trouble()
        snap["glance"]["needs_you"] = [
            {"kind": "lock", "how": "stalled", "text": "The heavy lock is held.", "target": {"box": "now"}},
            {"kind": "source", "how": "unread", "text": "Mission Control could not read the queue.", "target": {"box": "sources"}},
            {"kind": "old", "text": "An item from an older snapshot.", "target": {"box": "now"}}]
        found = [self.run_page(snapshot=snap, need=index)["need"] for index in range(3)]
        self.assertEqual([(need["cls"], need["chip"]) for need in found],
                         [("amber jump", "chip how stalled|maybe stalled"), ("jump", "chip how unread|can't read"), ("jump", None)])
        self.assertIn("maybe stalledThe heavy lock is held.", self.run_page(snapshot=snap)["needs"])

    def test_a_tap_on_a_failed_agent_opens_its_lane_and_pr_details_and_flashes_it(self):
        out = self.run_page(snapshot=self.trouble(), need=1)
        jumped = out["jumped"]
        self.assertEqual(jumped["cls"], "pr flash")
        self.assertIn("<img src=x onerror=alert(1)>", jumped["text"])
        self.assertTrue(jumped["details_open"])
        self.assertTrue(jumped["older_open"], "its lane is under older lanes, which opens")
        self.assertGreaterEqual(jumped["open"], 2)
        self.assertEqual(out["after_flash"], "pr")

    def test_the_strip_counts_its_items_in_words(self):
        snap = self.trouble()
        snap["glance"]["needs_you"] = snap["glance"]["needs_you"][:1]
        out = self.run_page(snapshot=snap)
        self.assertEqual((out["needs-title"], out["needs_display"]), ("1 thing needs you", "block"))
        self.assertEqual(self.run_page(snapshot=self.trouble())["needs-title"], "3 things need you")

    def test_a_tap_on_the_worktree_item_opens_the_open_branches_fold(self):
        snap = self.trouble()
        self.assertEqual(snap["glance"]["needs_you"][2]["target"], {"box": "branches"})
        out = self.run_page(snapshot=snap, need=2)
        self.assertEqual((out["jumped"]["id"], out["jumped"]["cls"].strip()), ("branches-box", "flash"))
        self.assertEqual((out["need"]["cls"], out["need"]["chip"]), ("jump", "chip how heads_up|heads-up"))
        self.assertTrue(out["jumped"]["branches_open"])
        self.assertFalse(out["jumped"]["timeline_open"])

    def test_a_tap_on_a_red_ci_goes_to_the_health_box(self):
        out = self.run_page(snapshot=self.trouble(), need=0)
        self.assertEqual((out["jumped"]["id"], out["jumped"]["cls"].strip()), ("box-health", "flash"))
        self.assertFalse(out["jumped"]["older_open"])
        self.assertEqual(out["after_flash"].strip(), "")

    def test_a_tap_on_a_lane_the_page_lacks_goes_to_the_timeline(self):
        snap = self.trouble()
        snap["glance"]["needs_you"] = [{"kind": "unshipped", "text": "gone", "target": {"lane": "agent:gone", "slug": "gone"}},
                                       {"kind": "lock", "text": "stuck", "target": {"box": "now"}}, {"kind": "old", "text": "no target"}]
        out = self.run_page(snapshot=snap, need=0)
        self.assertEqual(out["jumped"]["id"], "timeline-box")
        self.assertTrue(out["jumped"]["timeline_open"])
        self.assertEqual(self.run_page(snapshot=snap, need=1)["jumped"]["id"], "box-now")
        self.assertEqual(self.run_page(snapshot=snap, need=2)["jumped"]["id"], "timeline-box")

    def test_the_older_lanes_count_says_how_many_the_slim_snapshot_left_out(self):
        out = self.run_page(snapshot=server.page_view(busy_day()))
        self.assertEqual(out["older-count"], "2 older lanes (2 more ended over 12 hours ago)")

    def costed(self):
        snap = copy.deepcopy(FIXTURE)
        snap["glance"]["lanes"][0]["cost"] = {"usd": 12.4, "output": 83000, "largest_context": 246000, "agents": 3, "unpriced": ["claude-haiku-9"],
                                              "by_family": {"opus": {"usd": 10.9, "output": 60000, "agents": 2},
                                                            "sonnet": {"usd": 1.5, "output": 23000, "agents": 1}}}
        snap["glance"]["cost_note"] = "An estimate from token counts at the list prices of 2026-12-03 (tools/mission/prices.json), not a bill."
        return snap

    def test_a_lane_says_what_it_probably_cost_and_that_it_is_an_estimate(self):
        out = self.run_page(snapshot=self.costed())
        first = out["lanes"][0]["text"]
        self.assertIn("1 PR in hand, about $12 + unpriced", first)  # the end of the summary line
        self.assertIn("Cost about $12 + unpriced (estimate), output 83k tokens, largest context 246k, opus $11 (2 agents), "
                      "sonnet $1.50 (1 agent), no price is known for Haiku 9", first)
        self.assertNotIn("claude-haiku-9", first)  # a family name, never the model id
        self.assertIn("An estimate from token counts", out["cost-note"])  # once, above the lanes
        self.assertIn("not a bill", out["cost-note"])
        self.assertNotIn("An estimate from token counts", first)

    def spent(self, agents, main):
        snap = copy.deepcopy(FIXTURE)
        snap["glance"]["spend"] = {"hours": 24, "agents": {"usd": agents, "agents": 137, "by_family": {"opus": {}}, "unpriced": []},
                                   "main": {"usd": main, "sessions": 8, "by_family": {"opus": {}}, "unpriced": []},
                                   "total": {"usd": round(agents + main, 2), "unpriced": [], "priced": True}}
        return self.run_page(snapshot=snap)["spend"]

    def test_the_spend_total_is_the_sum_of_the_parts_as_shown(self):
        # mission-main-cost-fix: 210.4 and 28.4 show as $210 and $28, so the total reads $238, not the $239 of 238.8 rounded alone.
        self.assertIn("Agents about $210 (137 agents)Main sessions about $28 (8 sessions)Total about $238", self.spent(210.4, 28.4))
        # a part shown in cents keeps the total in cents: $5.40 and $12 make $17.40, not $17
        self.assertIn("Total about $17.40", self.spent(5.4, 12.3))
        self.assertIn("Total about $3.75", self.spent(1.25, 2.5))

    def test_a_lane_whose_every_model_is_unpriced_reads_a_question_mark_not_nothing(self):
        snap = self.costed()
        snap["glance"]["lanes"][0]["cost"].update(usd=0.0, by_family={}, unpriced=["claude-haiku-9", "claude-sonnet-4-5-20250929"])
        first = self.run_page(snapshot=snap)["lanes"][0]["text"]
        self.assertIn("1 PR in hand, cost ?", first)
        self.assertIn("Cost ?, output 83k tokens", first)
        self.assertIn("no price is known for Haiku 9, Sonnet 4.5", first)
        self.assertNotIn("$0", first)
        self.assertNotIn("about", first)

    def test_a_lane_with_every_model_priced_has_no_unpriced_mark(self):
        snap = self.costed()
        snap["glance"]["lanes"][0]["cost"]["unpriced"] = []
        first = self.run_page(snapshot=snap)["lanes"][0]["text"]
        self.assertIn("1 PR in hand, about $12", first)
        self.assertNotIn("unpriced", first)
        self.assertNotIn("no price", first)

    def test_an_agent_with_an_unpriced_model_never_reads_zero_dollars(self):
        snap = self.costed()
        snap["agents"][0].update(cost_usd=2.5, cost_unpriced=["claude-haiku-9"])
        snap["agents"][1].update(cost_usd=0.0, cost_unpriced=["claude-haiku-9[1m]", "claude-haiku-9"])
        text = " ".join(lane["text"] for lane in self.run_page(snapshot=snap)["lanes"])
        self.assertIn("cost about $2.50 + unpriced", text)
        self.assertIn("cost ?,", text)
        self.assertNotIn("$0.00", text)
        self.assertEqual(text.count("No price is known for Haiku 9."), 2, "one line per agent, the family named once")

    def test_a_lane_without_a_cost_shows_no_cost_line(self):
        out = self.run_page()
        self.assertNotIn("Cost about", out["lanes"][0]["text"])
        self.assertNotIn("$", out["lanes"][0]["text"])
        self.assertEqual(out["cost-note"], "")

    def test_an_agents_details_name_its_cost_and_next_to_nothing_is_under_a_cent(self):
        snap = self.costed()
        snap["agents"][0]["cost_usd"] = 3.2
        snap["agents"][1]["cost_usd"] = 0.004
        text = " ".join(lane["text"] for lane in self.run_page(snapshot=snap)["lanes"])
        self.assertIn("cost about $3.20", text)
        self.assertIn("cost about under $0.01", text)

    def test_an_agents_last_tool_calls_are_fetched_on_open_and_drawn_as_text(self):
        agent = {"id": "x", "partial": False, "calls": [
            {"ts": 1, "time": "2026-12-04T02:00:11Z", "tool": "Bash", "arg": "echo <img src=x onerror=alert(1)>"},
            {"ts": 0, "time": "2026-12-04T02:00:05Z", "tool": "Read", "arg": ""}]}
        out = self.run_page("?t=abc", snapshot=with_glance(FIXTURE), tools="tools", agent=agent)
        self.assertTrue(out["tools_closed"], "each agent block has the list")
        self.assertTrue(all(not entry["open"] for entry in out["tools_closed"]))
        self.assertEqual(out["tools_asked"][0], "/api/agent?id=running%20one&t=abc")
        self.assertTrue(all("<img src=x onerror=alert(1)>" in text and "Bash: echo" in text and "Read" in text for text in out["tools"]))
        self.assertTrue(all("Loading" in text for text in out["tools_loading"]))
        self.assertTrue(all("Last tool calls" in text for text in out["tools"]))
        self.assertEqual(out["tools_asked_again"], out["tools_asked"], "a finished or fresh list is not fetched again on a second open")

    def test_an_open_list_is_fetched_once_more_when_its_agent_changes_state(self):
        # mission-r2-nits: a list opened while its agent ran was refetched only while the card was "started", so it kept missing the
        # agent's last calls once it finished. A change of state fetches it once more; the refresh after that does not.
        agent = {"id": "x", "partial": False, "calls": [{"ts": 1, "time": "2026-12-04T02:00:11Z", "tool": "Bash", "arg": "ls"}]}
        out = self.run_page(snapshot=with_glance(FIXTURE), tools="tools-state", agent=agent)
        before = out["tools_asked_again"]
        changed = sorted(out["tools_asked_state"][len(before):])
        self.assertEqual(changed, ["/api/agent?id=running%20one", "/api/agent?id=waiting%20one"])
        self.assertEqual(out["tools_asked_settled"], out["tools_asked_state"], "a list is fetched once per change of state, not at every refresh")

    def test_the_snapshot_request_stays_the_only_one_until_a_list_is_opened(self):
        out = self.run_page(snapshot=with_glance(FIXTURE))
        self.assertEqual(out["asked"], ["/api/snapshot?slim=1"])

    def test_a_list_that_cannot_be_loaded_says_so(self):
        agent = {"id": "x", "calls": []}
        out = self.run_page(snapshot=with_glance(FIXTURE), tools="tools-404", agent=agent)
        self.assertTrue(all("No transcript found" in text for text in out["tools"]))
        out = self.run_page(snapshot=with_glance(FIXTURE), tools="tools-fails", agent=agent)
        self.assertTrue(all("Could not load (HTTP 500)" in text for text in out["tools"]))

    def test_an_agent_without_calls_and_a_long_transcript_say_so(self):
        out = self.run_page(snapshot=with_glance(FIXTURE), tools="tools", agent={"id": "x", "calls": [], "partial": True})
        self.assertTrue(all("No tool calls found" in text and "only its end was read" in text for text in out["tools"]))

    def page_plans(self, snap=None):
        snap = snap or plan_day()
        details = {plan["key"]: server.plan_detail(snap, plan["key"]) for plan in snap["pipeline"]["plans"]}
        return self.run_page(snapshot=server.page_view(snap), plans=details)

    def test_each_plan_reads_as_a_sentence_with_one_none_and_many(self):
        out = self.page_plans()
        self.assertEqual(out["plan_summaries"][:2], [
            "Control panel plan: 2 of 3 changes have landed; 1 passed a full test run. 1 is being built now: Gamma gets heavy words.",
            "Far plan: 0 of 2 changes have landed."])
        self.assertEqual(out["plan_summaries"][2], "Tidy plan: 1 of 1 change has landed; 1 passed a full test run.")
        snap = plan_day()
        for pr in snap["pipeline"]["plans"][0]["prs"]:
            pr["stages"]["ci"] = False
            pr["look"] = "not seen" if pr["landed"] else None
            pr["needs_look"] = True
            pr["stages"]["looked"] = False
        snap = with_glance({key: value for key, value in snap.items() if key != "glance"})
        self.assertEqual(self.page_plans(snap)["plan_summaries"][0], "Control panel plan: 2 of 3 changes have landed; none has passed a full"
                         " test run yet; 2 still need a look in the game. 1 is being built now: Gamma gets heavy words.")

    def test_finished_plans_fold_into_done(self):
        out = self.page_plans()
        self.assertEqual(out["plan_fold"], {"open": False, "summary": "Done: Tidy plan.", "inside": 1})
        self.assertNotIn("Tidy", out["health-plans"].split("Done:")[0], "a finished plan is only in the fold")

    def test_a_plan_opened_lists_its_changes_by_title_with_the_tick_row(self):
        out = self.page_plans()
        self.assertEqual(out["plan_asked"], ["/api/plan?id=control-panel-plan-1203", "/api/plan?id=far-plan-1205", "/api/plan?id=tidy-plan-1201"])
        self.assertEqual(out["plan_titles"][0], ["Alpha panel shows the lock", "Beta reads the queue", "Gamma gets heavy words"])
        self.assertEqual(out["plan_ticks"][0][5:10], ["done|✓ planned", "done|✓ being built", "done|✓ landed", "todo|tested", "done|✓ no screen change"])
        self.assertEqual(out["plan_ticks"][0][10:], ["done|✓ planned", "done|✓ being built", "todo|landed", "todo|tested", "todo|looked"])
        for title in out["plan_titles"][0]:
            self.assertNotIn("cp-", title)
        self.assertIn("slug cp-alpha, merge ab12cd3", out["plan_bodies"][0], "the slug and merge sit behind the details tap")

    def test_the_changes_since_the_last_green_run_tap_to_the_timeline(self):
        out = self.page_plans()
        self.assertEqual(out["waiting"], {"text": "2 changes have landed since the last full test run that passed.", "shown": "block",
                                          "timeline_open": True})
        snap = plan_day()
        snap["pipeline"]["green"]["waiting"]["count"] = 1
        snap = with_glance({key: value for key, value in snap.items() if key != "glance"})
        self.assertEqual(self.page_plans(snap)["waiting"]["text"], "1 change has landed since the last full test run that passed.")

    def test_a_plan_that_cannot_be_loaded_says_so(self):
        snap = plan_day()
        out = self.run_page(snapshot=server.page_view(snap), plans={})
        self.assertTrue(all("no longer on the server" in body for body in out["plan_bodies"]), out["plan_bodies"])

    def test_the_token_goes_on_the_snapshot_request(self):
        out = self.run_page("?x=1&t=a%2Bb")
        self.assertEqual(out["asked"], ["/api/snapshot?slim=1&t=a%2Bb"])


SECTION_HARNESS = r"""
const vm = require('vm'), fs = require('fs');
const ids = JSON.parse(process.argv[2]), snapshot = JSON.parse(fs.readFileSync(process.argv[3], 'utf8')), code = fs.readFileSync(process.argv[4], 'utf8');
const panels = JSON.parse(fs.readFileSync(process.argv[5], 'utf8')), hash = process.argv[6];
function Node(tag) { this.tagName = String(tag).toUpperCase(); this.children = []; this.className = ''; this.style = {}; this._text = ''; }
Node.prototype.appendChild = function (c) { this.children.push(c); return c; };
Node.prototype.replaceChildren = function () { this.children = Array.prototype.slice.call(arguments); };
Node.prototype.scrollIntoView = function () {};
Object.defineProperty(Node.prototype, 'textContent', {
  get() { return this._text + this.children.map(c => c.textContent).join(''); },
  set(v) { this._text = String(v); this.children = []; } });
// As in a browser, setting a details element's open in code fires its toggle later, even on a new element; capped so a redraw loop ends.
let toggles_fired = 0;
Object.defineProperty(Node.prototype, 'open', {
  get() { return !!this._open; },
  set(v) {
    const changed = !!v !== !!this._open;
    this._open = !!v;
    if (changed && toggles_fired < 400) global.setTimeout(() => { toggles_fired += 1; if (this.ontoggle) this.ontoggle(); }, 0);
  } });
const nodes = {};
ids.forEach(id => { nodes[id] = new Node('div'); });
let asked = [], intervals = [], shift = 0, failing = 0, draws = 0, replaced = [];
const RealDate = Date;
class ShiftedDate extends RealDate {
  constructor(...args) { if (args.length) super(...args); else super(RealDate.now() + shift); }
  static now() { return RealDate.now() + shift; }
}
const location = { search: '', hash: hash, pathname: '/' };
const context = {
  console, URLSearchParams, Date: ShiftedDate, Math, String, Array, Error, isNaN, encodeURIComponent, decodeURIComponent, Promise,
  document: { hidden: false, getElementById: id => nodes[id] || null, createElement: t => new Node(t), createTextNode: s => { const n = new Node('#text'); n._text = s; return n; },
              addEventListener() {} },
  // replaceState puts the new address in the history entry the page is on (Back then skips the replaced one)
  location, history: { replaceState(state, title, address) { replaced.push(address); location.hash = address.indexOf('#') < 0 ? '' : address.slice(address.indexOf('#')); } },
  setInterval(fn) { intervals.push(fn); return 1; },
  setTimeout(fn) { return 1; },
  fetch: url => {
    asked.push(url);
    if (url.indexOf('/api/section') === 0 && failing > 0) {
      failing -= 1;
      return Promise.resolve({ ok: false, status: 500, json: () => Promise.resolve({}) });
    }
    const period = url.match(/[?&](week|month)=([^&]*)/);
    if (url.indexOf('/api/section') === 0 && period) {
      const key = 'period:' + period[1] + ':' + decodeURIComponent(period[2]);
      return Promise.resolve({ ok: key in panels, status: key in panels ? 200 : 404, json: () => Promise.resolve(panels[key]) });
    }
    if (url.indexOf('/api/section') === 0) {
      const key = decodeURIComponent((url.match(/[?&]id=([^&]*)/) || [])[1] || '');
      return Promise.resolve({ ok: key in panels, status: key in panels ? 200 : 404, json: () => Promise.resolve(panels[key]) });
    }
    return Promise.resolve({ ok: true, status: 200, json: () => Promise.resolve(JSON.parse(JSON.stringify(snapshot))) });
  },
};
vm.runInNewContext(code, context);
const pause = () => new Promise(done => RealDate && global.setTimeout(done, 40));
const walk = n => [n].concat(...n.children.map(walk));
const read = () => ({
  views: { now: nodes['view-now'].style.display, sections: nodes['view-sections'].style.display, overnight: nodes['view-overnight'].style.display },
  nav: nodes['nav-sections'].className,
  chips: nodes['sec-chips'].children.map(c => c.className + '|' + (c.href || '') + '|' + c.textContent),
  panel: nodes['sec-panel'].style.display === 'block' ? nodes['sec-panel'].children.filter(c => c.tagName !== 'DETAILS').map(c => c.textContent) : null,
  details: nodes['sec-panel'].children.filter(c => c.tagName === 'DETAILS').map(c => c.textContent).join(''),
  now_link: nodes['now-sections'].textContent,
  by: nodes['sec-by-area'].className + '|' + nodes['sec-by-world'].className,
  any: nodes['sec-any-box'].style.display === 'block' ? nodes['sec-any'].children.map(c => c.textContent) : null,
  next: nodes['sec-next-box'].style.display === 'block' ? nodes['sec-next'].children.map(c => c.textContent) : null,
  rows: nodes['sec-panel'].children.filter(c => c.className === 'row').length,
  section_asks: asked.filter(u => u.indexOf('/api/section') === 0).length,
  summary: (() => {  // the written summary's box: where it sits, its lines and each claim's fold
    const kids = nodes['sec-panel'].children, at = kids.findIndex(c => /^summary/.test(c.className));
    if (at < 0) return null;
    const box = kids[at], claims = box.children.filter(c => /^claim/.test(c.className));
    return { at, cls: box.className, before: kids.slice(0, at).map(c => c.textContent),
             lines: box.children.filter(c => c.tagName !== 'DETAILS').map(c => c.className + '|' + c.textContent),
             claims: claims.map(c => ({ cls: c.className, open: !!c.open, head: c.children[0].textContent,
                                        rows: c.children.filter(k => k.className === 'note').map(k => k.textContent),
                                        ids: c.children.filter(k => k.tagName === 'DETAILS').map(k => ({ open: !!k.open, text: k.textContent })) })),
             tech: box.children.filter(c => c.tagName === 'DETAILS' && c.className === 'tech').map(c => c.textContent) }; })() });
const refresh = async () => { intervals.forEach(fn => fn()); await pause(); };
const earlier = () => nodes['sec-panel'].children.find(c => c.className === 'earlier');
const periods = () => earlier().children.filter(c => c.className === 'period');
const toggle = (node, open) => { node._open = open; node.ontoggle(); };  // a tap: the event at once, none queued
const panelReplace = nodes['sec-panel'].replaceChildren;
nodes['sec-panel'].replaceChildren = function () { draws += 1; return panelReplace.apply(this, arguments); };
const fold = () => ({ fold: earlier() ? earlier().textContent : null, open: earlier() ? !!earlier().open : null,
                      periods: earlier() ? periods().map(c => c.textContent) : null,
                      period_asks: asked.filter(u => /[?&](week|month)=/.test(u)) });
if (process.argv[7] === 'words') {
  // each word typed as a link from the Now view: what it opens, then Back (the entry before it, as a browser keeps it)
  (async () => {
    await pause();
    const out = { start: read(), words: [] };
    for (const word of JSON.parse(process.argv[8])) {
      location.hash = word;
      await refresh();
      const opened = read();
      const shown = { hash: location.hash, view: opened.views.sections === 'block' ? 'sections' : opened.views.now === 'block' ? 'now' : 'other',
                      open: opened.chips.filter(c => c.indexOf('secchip on|') === 0).map(c => c.split('|')[1]),
                      unknown: nodes['sec-unknown'].style.display === 'block' ? nodes['sec-unknown'].textContent : null,
                      panel: opened.panel ? opened.panel[0] : null, replaced: replaced.length };
      location.hash = '#now';         // Back: the entry the word was typed over is the Now view
      await refresh();
      const back = read();
      shown.back = back.views.now === 'block' && back.views.sections === 'none' ? 'now' : 'other';
      shown.back_unknown = nodes['sec-unknown'].style.display;
      out.words.push(shown);
    }
    console.log(JSON.stringify(out));
  })();
} else if (process.argv[7] === 'worlds') {
  // a tap on "By showcase world", two refreshes (the choice is kept), then a tap back on "By area"
  (async () => {
    await pause();
    const out = { first: read() };
    nodes['sec-by-world'].onclick();
    out.tapped = read();
    await refresh();
    await refresh();
    out.refreshed = read();
    nodes['sec-by-area'].onclick();
    out.back = read();
    console.log(JSON.stringify(out));
  })();
} else if (process.argv[7] === 'summary') {
  (async () => {
    await pause();
    const out = { first: read() };
    const claim = () => nodes['sec-panel'].children.find(c => /^summary/.test(c.className)).children.find(c => /^claim/.test(c.className));
    if (claim()) toggle(claim(), true); // a tap on the first sentence (an empty summary has none)
    await refresh();                    // the next refresh rebuilds the panel: the fold stays open
    out.tapped = read();
    console.log(JSON.stringify(out));
  })();
} else if (process.argv[7] === 'history') {
  (async () => {
    await pause();
    const out = { first: fold() };
    toggle(earlier(), true);
    toggle(periods()[0], true);         // a tap on the first week
    out.loading = fold();
    await pause();
    out.loaded = fold();
    await refresh();                    // the next refresh rebuilds the panel: the titles stay, nothing is fetched again
    out.refreshed = fold();
    toggle(periods()[0], false);
    toggle(periods()[0], true);         // closed and opened again
    await pause();
    out.reopened = fold();
    toggle(periods()[5], true);         // a month whose fetch fails
    await pause();
    out.failed = fold();
    const before = { draws, asks: asked.length };
    for (let i = 0; i < 3; i++) await refresh();  // two periods left open over three refreshes
    out.settled = { draws: draws - before.draws, asks: asked.length - before.asks, toggles: toggles_fired };
    console.log(JSON.stringify(out));
  })();
} else
(async () => {
  await pause();
  const out = { first: read() };
  shift += 10 * 60 * 1000;          // ten minutes on: the next render ages the live lines
  await refresh();
  out.later = read();
  snapshot.glance.sections_rev = 'another-rev';
  await refresh();
  out.new_rev = read();
  failing = 1;                      // a newer rev whose fetch fails once
  snapshot.glance.sections_rev = 'third-rev';
  await refresh();
  out.failed = read();
  await refresh();
  out.failed_soon = read();
  shift += 31 * 1000;               // past the back-off: the same rev is asked for again
  await refresh();
  out.retried = read();
  await refresh();
  out.retried_later = read();
  location.hash = '#sections/nope';
  await refresh();
  out.unknown = read();
  location.hash = '#now';
  await refresh();
  out.now = read();
  console.log(JSON.stringify(out));
})();
"""


@unittest.skipUnless(shutil.which("node"), "node is not installed")
class SectionPage(unittest.TestCase):
    """The Sections tab in node (mission-section-page): the chips, the hash routes and the panel fetched once for each sections_rev."""

    def run_page(self, hash_, mode="", extra=None, words=(), aliases=None):
        tmp = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, tmp, True)
        day = busy_day_sections()
        if aliases is not None:
            day["glance"]["sections_aliases"] = aliases
        panels = {sid: json.loads(server.section_answer(day, sid, {})[1]) for sid in ("ships", "tooling")}
        panels.update(extra or {})
        for name, value in (("harness.js", SECTION_HARNESS), ("page.js", page_script()), ("snapshot.json", json.dumps(server.page_view(day))),
                            ("panels.json", json.dumps(panels))):
            with open(os.path.join(tmp, name), "w", encoding="utf-8") as handle:
                handle.write(value)
        ids = json.dumps(re.findall(r'id="([^"]+)"', page_text()))
        run = subprocess.run(["node", os.path.join(tmp, "harness.js"), ids, os.path.join(tmp, "snapshot.json"), os.path.join(tmp, "page.js"),
                              os.path.join(tmp, "panels.json"), hash_, mode, json.dumps(list(words))], capture_output=True, text=True, timeout=30)
        self.assertEqual(run.returncode, 0, run.stderr)
        return json.loads(run.stdout)

    def test_the_chips_are_game_first_then_a_divider_then_dev(self):
        import sections
        smap = sections.load_map()
        out = self.run_page("#sections")
        first = out["first"]
        self.assertEqual((first["views"]["sections"], first["views"]["now"], first["nav"]), ("block", "none", "on"))
        chips = first["chips"]
        game = [sid for sid in smap.order if smap.group_of(sid) == "game"]
        dev = [sid for sid in smap.order if smap.group_of(sid) == "dev"]
        self.assertEqual([chip.split("|")[1] for chip in chips], ["#sections/" + sid for sid in game] + [""] + ["#sections/" + sid for sid in dev])
        self.assertEqual(chips[len(game)], "divider||Building the mod")
        ships = chips[smap.order.index("ships")]
        self.assertEqual(ships, "secchip|#sections/ships|Ships40 this week ●, 2 open, 5 ideas", "label, this week, a live dot, exact problems and ideas")
        self.assertEqual(chips[smap.order.index("perf")], "secchip|#sections/perf|Perf40 this week, -, 20 ideas", "'-' where problems are not tracked")
        self.assertEqual(len(first["any"]), 11)
        self.assertEqual(first["any"][0], "Earth: A crash can lose a Spire's sector claim (Earth)")
        self.assertEqual(first["any"][-1], "and 3 more")
        self.assertEqual(first["next"], ["Levelling a held body waits on the owner's own flight", "The T14 runs only the full CI"])
        self.assertNotIn("●", chips[smap.order.index("world")])
        self.assertIsNone(first["panel"], "no section open")
        self.assertEqual(first["section_asks"], 0)
        self.assertEqual(first["now_link"], "Sections: 17 parts of the mod, 3 being worked on now")

    def test_the_switch_groups_the_chips_by_showcase_world_and_keeps_the_choice(self):
        # mission-section-worlds: each world's sections under its name, every chip once, the rest under 'Not in a world'
        import sections
        smap = sections.load_map()
        out = self.run_page("#sections/ships", "worlds")
        self.assertEqual(out["first"]["by"], "on|", "'By area' is the default")
        area = out["first"]["chips"]
        tapped = out["tapped"]
        self.assertEqual(tapped["by"], "|on")
        heads, groups = [], {}
        for chip in tapped["chips"]:
            kind, link, words = chip.split("|")
            if kind == "divider":
                heads.append(words)
            else:
                groups.setdefault(heads[-1], []).append(link.split("/")[1])
        self.assertEqual(heads, ["Blocks", "Bodies", "Earth", "Factory", "Ships", "Space", "Not in a world"])
        self.assertEqual(groups["Ships"], ["ships"])
        self.assertEqual(groups["Bodies"], ["held", "body", "control"], "held bodies stand with the bodies, in the map's order")
        self.assertEqual(groups["Space"], ["world", "blackholes"])
        self.assertEqual(groups["Not in a world"], [sid for sid in smap.order if smap.by_id[sid]["world"] == "none"])
        placed = [sid for found in groups.values() for sid in found]
        self.assertEqual(sorted(placed), sorted(smap.order), "every chip appears once")
        self.assertEqual(len(placed), len(set(placed)))
        self.assertIn("secchip on|#sections/ships|", "\n".join(tapped["chips"]), "the open section stays marked")
        self.assertEqual(out["refreshed"]["chips"], tapped["chips"], "the choice is kept across refreshes")
        self.assertEqual(out["refreshed"]["by"], "|on")
        self.assertEqual((out["back"]["chips"], out["back"]["by"]), (area, "on|"), "'By area' brings the first view back")

    def test_a_section_opens_its_panel_fetched_once_for_each_rev(self):
        out = self.run_page("#sections/ships")
        first = out["first"]
        self.assertIn("secchip on|#sections/ships|", "\n".join(first["chips"]))
        panel = first["panel"]
        self.assertEqual(panel[:3], ["Ships, stations & Sable", "40 changes in the last 7 days, 180 in 30 days.",
                                     "9 changes placed by a guess3 changes that only moved files left out"])
        titles = [line for line in panel if line in ("Now", "Verified", "Unverified", "Broken", "Active", "Planned", "Ideas")]
        self.assertEqual(titles, ["Now", "Verified", "Unverified", "Broken", "Active", "Planned", "Ideas"])
        self.assertIn("2 known problems are open. 1 more was matched by keyword and may be wrong.", panel)
        self.assertEqual(first["rows"], 3 + 8, "each problem and idea is a row")
        self.assertIn("In the 7 days before today 3 problems were found and 5 fixed.", panel)
        self.assertIn("Problems, week by week", first["details"], "the weeks sit in a fold of their own")
        self.assertIn("Week of 30 November: 3 problems found, 2 fixed.", first["details"])
        self.assertIn("Helm keeps its target", "\n".join(panel))
        self.assertNotIn("{age:", "\n".join(panel))
        self.assertIn("ships-long-title", first["details"], "the slug is behind Details")
        self.assertEqual(first["section_asks"], 1)
        self.assertEqual(out["later"]["section_asks"], 1, "the same rev is not fetched again")
        active = lambda view: [line for line in view["panel"] if line.startswith('A lane is working on "Helm')][0]
        self.assertNotEqual(active(first), active(out["later"]), "a live line's age moves between renders")
        self.assertEqual(out["new_rev"]["section_asks"], 2, "a new rev fetches the panel again")
        self.assertEqual(out["failed"]["section_asks"], 3)
        self.assertEqual(out["failed_soon"]["section_asks"], 3, "a failed fetch waits out its back-off")
        self.assertEqual(out["retried"]["section_asks"], 4, "then the same rev is asked for again, not kept as answered")
        self.assertEqual(out["retried_later"]["section_asks"], 4, "and once it is answered it is not asked again")
        self.assertIn("no section is called that", "\n".join(out["unknown"]["panel"]))
        self.assertEqual((out["now"]["views"]["now"], out["now"]["views"]["sections"], out["now"]["nav"]), ("block", "none", ""))

    def test_the_summary_sits_after_the_about_line_and_a_tap_lists_its_records(self):
        store = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, store, True)
        with open(os.path.join(store, "ships.json"), "w", encoding="utf-8") as handle:
            json.dump(stored_summary(), handle)
        fresh = json.loads(server.section_answer(summary_day(new=2), "ships", {}, store=store)[1])
        out = self.run_page("#sections/ships", "summary", {"ships": fresh})
        first = out["first"]["summary"]
        self.assertEqual(first["before"][3:], ["Now", fresh["groups"][0]["lines"][0]["text"]], "first in the panel, after the fixed 'about' line")
        self.assertEqual(first["cls"], "summary")
        self.assertTrue(first["lines"][0].startswith("meta|Written "), first["lines"])
        self.assertEqual(len(first["lines"]), 1, "no out-of-date line on a current paragraph")
        self.assertEqual([claim["head"] for claim in first["claims"]][1:],
                         ['The change "Old helm" of 3 December 2026 has not yet been through a full test run.',
                          'The work "Planned 3" is planned for Ships after the helm.'])
        self.assertTrue(first["claims"][0]["head"].endswith("(was 9 when written, now 11)"))
        self.assertEqual([claim["open"] for claim in first["claims"]], [False, False, False], "each sentence starts folded")
        self.assertEqual(first["claims"][0]["rows"], ["Known problems open: 11 (9 when it was written)", "Known problem: " + PROBLEM_TITLE])
        self.assertEqual(first["claims"][0]["ids"], [{"open": False, "text": "detailsn:open_issues ki:note-1"}], "the ids one fold further")
        self.assertIn("a-test-model", first["tech"][0])
        self.assertNotIn("eeeeeeee", "".join(first["lines"]) + "".join(claim["head"] for claim in first["claims"]))
        tapped = out["tapped"]["summary"]
        self.assertEqual([claim["open"] for claim in tapped["claims"]], [True, False, False], "a tap opens it and a refresh keeps it open")
        self.assertEqual(tapped["claims"][0]["rows"], first["claims"][0]["rows"])
        stale = json.loads(server.section_answer(summary_day(new=6, keys=["note-0"]), "ships", {}, store=store)[1])
        greyed = self.run_page("#sections/ships", "summary", {"ships": stale})["first"]["summary"]
        self.assertEqual(greyed["cls"], "summary stale")
        self.assertEqual(greyed["lines"][1], "amber|A problem it mentions has since been fixed. Out of date: 6 changes landed in Ships since it was written.")
        self.assertEqual(greyed["claims"][0]["cls"], "claim changed")
        self.assertIn("(changed since)", greyed["claims"][0]["head"])
        self.assertEqual(greyed["claims"][1]["cls"], "claim")
        empty = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, empty, True)
        none = json.loads(server.section_answer(summary_day(), "ships", {}, store=empty)[1])
        self.assertEqual(self.run_page("#sections/ships", "summary", {"ships": none})["first"]["summary"]["lines"],
                         ["empty|No summary written yet; one is written at the end of a work stretch."])

    def test_a_word_in_the_link_opens_its_section_and_back_returns(self):
        # mission-section-aliases: the owner's own word ('#cc', '#performance'), a retired id kept by the map, and a word no section has
        import copy
        import sections
        data = copy.deepcopy(sections.load_map().data)
        data["retired"] = {"old-ships": "ships"}
        retired = sections.SectionMap(data)
        self.assertEqual(retired.errors, [])
        aliases = retired.link_words()
        self.assertIn("old ship", aliases["ships"], "a retired id is kept whole, even of two words")
        out = self.run_page("#now", "words", words=["#cc", "#perf", "#performance", "#ComputerCraft", "#helm", "#old-ships", "#nonsense"],
                            aliases=aliases)
        self.assertEqual(out["start"]["views"]["now"], "block")
        shown = {item["hash"] if item["unknown"] is None else item["unknown"]: item for item in out["words"]}
        opened = [(item["hash"], item["view"], item["open"]) for item in out["words"] if item["unknown"] is None]
        self.assertEqual(opened, [("#sections/cc", "sections", ["#sections/cc"]), ("#sections/perf", "sections", ["#sections/perf"]),
                                  ("#sections/perf", "sections", ["#sections/perf"]), ("#sections/cc", "sections", ["#sections/cc"]),
                                  ("#sections/ships", "sections", ["#sections/ships"]), ("#sections/ships", "sections", ["#sections/ships"])])
        self.assertEqual(shown["#sections/ships"]["panel"], "Ships, stations & Sable", "the panel of the section opens too")
        self.assertEqual([item["replaced"] for item in out["words"]], [1, 2, 3, 4, 5, 6, 6], "each match replaces the link, so Back skips it")
        unknown = out["words"][-1]
        self.assertEqual(unknown["unknown"], 'No section called "nonsense". Tap one below.')
        self.assertEqual((unknown["hash"], unknown["view"], unknown["open"]), ("#nonsense", "sections", []))
        self.assertEqual([item["back"] for item in out["words"]], ["now"] * 7, "Back returns to the view before the link")
        self.assertEqual(unknown["back_unknown"], "none", "the message goes with the word")

    def test_the_worlds_ride_beside_the_list_and_stay_small(self):
        import sections
        glance = server.page_view(busy_day_sections())["glance"]
        worlds = glance["sections_worlds"]
        self.assertEqual(worlds, {sec["id"]: sec["world"] for sec in sections.load_map().sections if sec["world"] != "none"})
        self.assertNotIn("world", glance["sections"][0], "not in each entry: the list keeps its 4 KB")
        self.assertLess(len(json.dumps(worlds, separators=(",", ":"))), 512)

    def test_the_words_a_link_may_use_stay_small(self):
        glance = server.page_view(busy_day_sections())["glance"]
        words = glance["sections_aliases"]
        self.assertEqual((words["cc"], words["perf"]), (["computercraft"], ["bench", "framecost", "performance"]))
        self.assertNotIn("cc", words["cc"], "an id is matched as itself, not carried again")
        self.assertFalse(any(" " in word for found in words.values() for word in found), "a word of two words is left out")
        size = len(json.dumps(words, separators=(",", ":")))
        self.assertLess(size, 1024, "the words for a link are %d bytes" % size)

    def test_the_earlier_fold_fetches_a_period_once_on_its_first_tap(self):
        import words
        found = {"id": "ships", "kind": "week", "key": "2026-11-23", "count": 52, "more": 2,
                 "merges": [{"title": "Added the helm", "time": "2026-11-24T10:00:00Z", "ci": "green"},
                            {"title": "Added the keel", "time": "2026-11-25T10:00:00Z", "ci": "waiting"}]}
        out = self.run_page("#sections/ships", "history", {"period:week:2026-11-23": words.period_answer(found)})
        first = out["first"]
        self.assertFalse(first["open"], "the fold starts closed")
        self.assertEqual(first["periods"][0], "Week of 23 November: 30 changes.")
        self.assertEqual(first["periods"][-1], "December 2025: 2 changes.")
        self.assertEqual(first["period_asks"], [], "nothing is fetched before a tap")
        self.assertIn("Loading...", out["loading"]["periods"][0])
        loaded = out["loaded"]
        self.assertTrue(loaded["open"])
        self.assertEqual(len(loaded["period_asks"]), 1)
        self.assertIn("id=ships&week=2026-11-23", loaded["period_asks"][0])
        self.assertIn("Added the helm", loaded["periods"][0])
        self.assertIn("in a full test run that passed", loaded["periods"][0].split("Added the keel")[0])
        self.assertNotIn("in a full test run that passed", loaded["periods"][0].split("Added the keel")[1])
        self.assertIn("2 more changes are not listed.", loaded["periods"][0])
        self.assertEqual(out["refreshed"]["periods"][0], loaded["periods"][0], "a refresh keeps the titles")
        self.assertEqual(len(out["refreshed"]["period_asks"]), 1)
        self.assertEqual(len(out["reopened"]["period_asks"]), 1, "a second tap fetches nothing")
        self.assertIn("Could not load it", out["failed"]["periods"][5])
        self.assertIn("month=2026-09", out["failed"]["period_asks"][1])

    def test_an_open_period_does_not_redraw_the_panel_over_and_over(self):
        # A browser fires toggle when a rebuilt period is opened in code; redrawing on that event redrew forever and re-asked a failed period.
        out = self.run_page("#sections/ships", "history", {})
        settled = out["settled"]
        self.assertLess(settled["toggles"], 400, "the toggle events stop")
        self.assertLessEqual(settled["draws"], 3, settled)
        self.assertLessEqual(settled["asks"], 3, "no period is asked for again, only the snapshot on each refresh")


if __name__ == "__main__":
    unittest.main()
