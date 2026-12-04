#!/usr/bin/env python3
"""Mission Control, part 3 (2026-12-03): the timeline, the overnight report and the event inbox.

The timeline is built from fixture journals, transcripts, run logs and job logs in a temp folder (never the live ones): its kinds, its
order, the window, the cap on heavy jobs. The overnight report is counted from a fixed list of events. The inbox is tested as a module
(what it accepts, the cap of 2,000 lines) and through the server (the token, the size cap, a malformed body, the content type).

    python3 tools/test_mission_timeline.py
"""
import contextlib
import datetime
import http.client
import io
import json
import os
import shutil
import subprocess
import sys
import tempfile
import time
import unittest

sys.dont_write_bytecode = True
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "mission"))
sys.path.insert(0, HERE)
import collect  # noqa: E402
import inbox  # noqa: E402
import nettest  # noqa: E402
import server  # noqa: E402
from test_mission_server import FIXTURE, Live  # noqa: E402

NOW = collect.parse_time("2026-12-04T03:00:00Z")


def assistant(stamp, message_id, content=None):
    return {"type": "assistant", "timestamp": stamp, "message": {"id": message_id, "model": "claude-opus-5-5", "role": "assistant",
                                                                 "content": content or [{"type": "text", "text": "x"}],
                                                                 "usage": {"input_tokens": 1, "output_tokens": 1}}}


def write_lines(path, records):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as handle:
        for record in records:
            handle.write((record if isinstance(record, str) else json.dumps(record)) + "\n")


def event(ts_text, kind, tone="info", text="x", **extra):
    ts = collect.parse_time(ts_text)
    return collect.make_event(ts, kind, text, tone, **extra)


class Agents(unittest.TestCase):
    """A workflow run on disk: a merged agent with a problem, an unshipped one, a failed one and a running one."""

    def setUp(self):
        self.projects = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.projects, True)
        self.run = "wf_aaa-111"
        self.folder = os.path.join(self.projects, "sess-1", "subagents", "workflows", self.run)

    def agent(self, agent_id, label, start, end):
        path = os.path.join(self.folder, "agent-%s.jsonl" % agent_id)
        write_lines(path, [{"type": "user", "timestamp": start, "message": {"role": "user", "content": "Work in /home/void/Projects/reclaimer-w4 on branch b-%s." % agent_id}},
                           assistant(end, "m-" + agent_id)])
        os.utime(path, (NOW - 60, NOW - 60))
        with open(path[:-6] + ".meta.json", "w") as handle:
            json.dump({"description": label, "agentType": "builder", "workflowPhase": "Build"}, handle)

    def journal(self, *records):
        write_lines(os.path.join(self.folder, "journal.jsonl"), list(records))

    def cards(self):
        return collect.collect_agents(self.projects, NOW, 24)

    def build(self, running=True):
        self.agent("a1", "build[sonnet-high]:one", "2026-12-04T00:10:00Z", "2026-12-04T00:40:00Z")
        self.agent("a2", "build[sonnet-high]:two", "2026-12-04T00:11:00Z", "2026-12-04T00:50:00Z")
        self.agent("a3", "check[opus-high]:three", "2026-12-04T00:12:00Z", "2026-12-04T01:00:00Z")
        records = [
            {"type": "started", "agentId": "a1", "label": "build[sonnet-high]:one", "phase": "Build"},
            {"type": "started", "agentId": "a2", "label": "build[sonnet-high]:two", "phase": "Build"},
            {"type": "started", "agentId": "a3", "label": "check[opus-high]:three", "phase": "Build"},
            {"type": "result", "agentId": "a1", "result": {"merged": True, "mergeHash": "abc1234", "commit": "c1", "problems": ["needs a yes", "second"]}},
            {"type": "result", "agentId": "a2", "result": {"merged": False, "mergeHash": "", "commit": "def5678", "problems": []}},
            {"type": "result", "agentId": "a3", "result": {"error": "agent crashed"}}]
        if running:
            self.agent("a4", "build[sonnet-high]:four", "2026-12-04T02:00:00Z", "2026-12-04T02:55:00Z")
            records.append({"type": "started", "agentId": "a4", "label": "build[sonnet-high]:four", "phase": "Build"})
        self.journal(*records)

    def test_started_and_finished_events_of_each_card_with_their_tones(self):
        self.build()
        events = collect.build_timeline([collect.agent_events(self.cards())], NOW - 86400)
        by_text = {event["text"]: event for event in events}
        merged = by_text["build[sonnet-high]:one finished, merged abc1234, 2 problems"]
        self.assertEqual((merged["kind"], merged["tone"], merged["time"], merged["hash"]), ("agent-finished", "warn", "2026-12-04T00:40:00Z", "abc1234"))
        self.assertEqual(merged["agent"]["problems"], ["needs a yes", "second"])
        unshipped = by_text["build[sonnet-high]:two finished, not merged, commit def5678"]
        self.assertEqual((unshipped["tone"], unshipped["agent"]["unshipped"], unshipped["agent"]["branch"]), ("warn", True, "b-a2"))
        failed = by_text["check[opus-high]:three failed: agent crashed"]
        self.assertEqual((failed["kind"], failed["tone"], failed["agent"]["state"]), ("agent-finished", "bad", "failed"))
        started = by_text["build[sonnet-high]:one started in reclaimer-w4"]
        self.assertEqual((started["kind"], started["time"]), ("agent-started", "2026-12-04T00:10:00Z"))
        # The running agent has a start but no end.
        self.assertEqual([e["kind"] for e in events if "four" in e["text"]], ["agent-started"])
        self.assertEqual(len(events), 4 + 3)
        self.assertEqual([e["ts"] for e in events], sorted((e["ts"] for e in events), reverse=True))

    def test_the_tone_of_a_finished_agent_and_what_counts_as_unshipped(self):
        def card(**result):
            return {"label": "x", "state": "finished", "last_activity": "2026-12-04T01:00:00Z", "result": result, "branch": None, "error": None}
        merged = collect.agent_events([card(merged=True, mergeHash="abc1234", commit="c")])[0]
        self.assertEqual((merged["tone"], merged["text"]), ("ok", "x finished, merged abc1234"))
        self.assertEqual(collect.agent_events([card(merged=True, mergeHash="a", problems=["p"])])[0]["tone"], "warn")
        self.assertEqual(collect.agent_events([card(merged=False, commit="c")])[0]["tone"], "warn")
        self.assertEqual(collect.agent_events([card(merged=False, commit="")])[0]["tone"], "info")
        self.assertEqual(collect.agent_events([card(verdict="fine")])[0]["tone"], "info")
        for result, expected in (({"merged": False, "commit": "c1"}, True), ({"merged": False, "commit": ""}, False), ({"merged": False}, False),
                                 ({"merged": None, "commit": "c1"}, False), ({"merged": True, "commit": "c1"}, False), ("text", False), (None, False)):
            self.assertEqual(collect.is_unshipped(result), expected, result)

    def test_work_handed_back_that_landed_later_is_not_unshipped(self):
        def card(slug, label, commit="abc1234", merged=False, branch=None, branch_from=None, when="2026-12-04T01:00:00Z"):
            return {"label": label, "slug": slug, "state": "finished", "last_activity": when, "branch": branch, "branch_from": branch_from,
                    "error": None, "result": {"merged": merged, "commit": commit, "mergeHash": "m1" if merged else ""}}

        def unshipped(cards, landed=()):
            return [e["agent"]["label"] for e in collect.agent_events(cards, landed) if e["kind"] == "agent-finished" and e["agent"]["unshipped"]]

        built = card("slug-a", "build:slug-a")
        self.assertEqual(unshipped([built]), ["build:slug-a"])
        # main has "Merge slug-a: ...", the commit is on main, or the checker of the same slug merged it
        merges = [{"subject": "Merge slug-a: slug-a: Tools, a thing"}, {"subject": "Merge remote-tracking branch 'origin/main' into x"}]
        self.assertEqual(collect.landed_slugs(merges), {"slug-a"})
        self.assertEqual(unshipped([built], collect.landed_slugs(merges)), [])
        self.assertEqual(unshipped([built], {"abc1234"}), [])
        self.assertEqual(unshipped([built, card("slug-a", "check:slug-a", merged=True)]), [])
        landed = [e for e in collect.agent_events([built], {"slug-a"}) if e["kind"] == "agent-finished"][0]
        self.assertEqual((landed["tone"], landed["agent"]["landed_later"]), ("info", True))
        self.assertIn("landed later", landed["text"])
        # another slug landing changes nothing, nor does a branch only guessed from the worktree
        self.assertEqual(unshipped([built], {"slug-b", "def5678"}), ["build:slug-a"])
        guessed = card("slug-c", "build:slug-c", branch="slug-a", branch_from="worktree")
        self.assertEqual(unshipped([guessed], {"slug-a"}), ["build:slug-c"])
        self.assertEqual(unshipped([guessed, card("slug-x", "check:x", merged=True, branch="slug-c", branch_from="worktree")]), ["build:slug-c"])
        # a branch the prompt names is a key, and a guessed branch is not shown as the agent's
        self.assertEqual(unshipped([card("s", "build:s", branch="named", branch_from="prompt")], {"named"}), [])
        self.assertIsNone(collect.agent_events([guessed])[0]["agent"]["branch"])

    def test_a_workflow_starts_with_its_first_agent_and_finishes_when_none_is_running(self):
        self.build(running=True)
        running = collect.workflow_events(self.cards())
        self.assertEqual([e["kind"] for e in running], ["workflow-started"])
        self.assertEqual(running[0]["time"], "2026-12-04T00:10:00Z")
        os.remove(os.path.join(self.folder, "agent-a4.jsonl"))
        self.build(running=False)
        done = {e["kind"]: e for e in collect.workflow_events(self.cards())}
        self.assertEqual(set(done), {"workflow-started", "workflow-finished"})
        finished = done["workflow-finished"]
        self.assertEqual((finished["time"], finished["tone"]), ("2026-12-04T01:00:00Z", "bad"))
        self.assertIn("3 agents, 1 merged, 1 failed", finished["text"])

    def test_an_agent_with_no_result_that_ended_with_a_handback_is_finished(self):
        self.agent("s1", "check:x", "2026-12-04T00:10:00Z", "2026-12-04T00:20:00Z")
        events = collect.agent_events([dict(card, state="finished", result=None) for card in self.cards()])
        self.assertEqual([e["text"] for e in events if e["kind"] == "agent-finished"], ["check:x finished"])
        self.assertEqual([e for e in events if e["kind"] == "agent-finished"][0]["tone"], "info")


class Sources(unittest.TestCase):
    def test_merges_on_main(self):
        events = collect.merge_events(collect.parse_merges("abc1234\t2026-12-03T20:34:00-06:00\tMerge x: x: Tools\nbad line\n"))
        self.assertEqual([(e["kind"], e["tone"], e["hash"], e["text"], e["time"]) for e in events],
                         [("merge", "ok", "abc1234", "Merge x: x: Tools", "2026-12-04T02:34:00Z")])

    def test_ci_runs_green_and_red_and_only_the_full_ones(self):
        lines = [json.dumps({"tool": "ci", "suite": "all", "result": "ok", "time": "2026-12-03T18:49:30-0600", "sha": "b8631bc598", "seconds": 1353, "machine": "omen"}),
                 json.dumps({"tool": "ci", "suite": "all", "result": "fail", "time": "2026-12-03T19:49:30-0600", "sha": "c9", "seconds": 90, "failing": ["gametests-lane1", "aeronautics"]}),
                 json.dumps({"tool": "ci", "suite": "restart-x", "result": "ok", "time": "2026-12-03T19:50:00-0600", "sha": "c9"}),
                 json.dumps({"tool": "verify", "suite": "all", "result": "ok", "time": "2026-12-03T19:51:00-0600", "sha": "c9"}), "garbage"]
        events = collect.ci_events(lines)
        self.assertEqual([(e["kind"], e["tone"], e["time"], e["machine"]) for e in events],
                         [("ci", "ok", "2026-12-04T00:49:30Z", "omen"), ("ci", "bad", "2026-12-04T01:49:30Z", None)])
        self.assertIn("RED", events[1]["text"])
        self.assertIn("gametests-lane1, aeronautics", events[1]["text"])
        self.assertIn("green", events[0]["text"])

    def test_heavy_jobs_with_their_exit(self):
        lines = ["1796350000\t1796350010\t1796350400\t0\t/home/void/Projects/reclaimer-w4\ttools/ship.sh x",
                 "1796350000\t1796350010\t1796350100\t1\t/home/void/Projects/reclaimer-w11\t./gradlew build",
                 "1796350000\t1796350010\t1796350020\tkilled\t/home/void/Projects/reclaimer-w3\tpython3 tools/fault.py",
                 "too\tshort", "a\tb\tc\td\te\tf"]
        events = collect.heavy_events(lines)
        self.assertEqual([(e["tone"], e["status"]) for e in events], [("ok", "0"), ("bad", "1"), ("warn", "killed")])
        self.assertEqual(events[0]["text"], "heavy job exit 0 after 6m in reclaimer-w4: tools/ship.sh x")
        self.assertIn("killed after 10s in reclaimer-w3", events[2]["text"])
        self.assertEqual(events[0]["ts"], 1796350400.0)

    VERIFY = {"tool": "verify", "suite": "all", "result": "ok", "time": "2026-12-04T02:30:00-0600", "sha": "5c18b2c174f0", "branch": "mission-x",
              "machine": "omen-cachyos", "seconds": 86, "failing": []}

    def test_a_verify_run_is_one_event_with_its_branch_commit_and_time(self):
        lines = [json.dumps(self.VERIFY),
                 json.dumps(dict(self.VERIFY, result="fail", time="2026-12-04T02:40:00-0600", failing=["mission-look", "unit"])),
                 json.dumps(dict(self.VERIFY, suite="mission-look")),  # one suite of a run: the run's own line says it
                 json.dumps(dict(self.VERIFY, tool="ci")), json.dumps(dict(self.VERIFY, time="soon")), "garbage", "[1]"]
        events = collect.verify_events(lines)
        self.assertEqual([(e["kind"], e["tone"], e["machine"], e["hash"]) for e in events],
                         [("verify", "ok", "omen-cachyos", "5c18b2c174f0"), ("verify", "bad", "omen-cachyos", "5c18b2c174f0")])
        self.assertEqual(events[0]["text"], "verify passed on mission-x (5c18b2c) in 86s")
        self.assertEqual(events[1]["text"], "verify FAILED on mission-x (5c18b2c) in 86s, failing: mission-look, unit")
        self.assertEqual(events[0]["time"], "2026-12-04T08:30:00Z")

    def test_a_verify_line_missing_its_branch_commit_or_seconds_still_reads(self):
        events = collect.verify_events([json.dumps({"tool": "verify", "suite": "all", "result": "ok", "time": "2026-12-04T02:30:00-0600"})])
        self.assertEqual(events[0]["text"], "verify passed")
        odd = collect.verify_events([json.dumps({"tool": "verify", "suite": "all", "time": "2026-12-04T02:30:00-0600"})])
        self.assertEqual((odd[0]["tone"], odd[0]["text"]), ("bad", "verify FAILED"), "only a result of ok is a pass")

    def test_the_run_logs_ci_lines_are_not_verifies_and_the_other_way_round(self):
        lines = [json.dumps(self.VERIFY), json.dumps(dict(self.VERIFY, tool="ci"))]
        self.assertEqual(len(collect.verify_events(lines)), 1)
        self.assertEqual(len(collect.ci_events(lines)), 1)

    def test_the_snapshot_reads_verifies_and_full_cis_from_the_run_log_in_the_git_folder(self):
        with tempfile.TemporaryDirectory() as tmp:
            repo = os.path.join(tmp, "repo")
            os.makedirs(repo)
            subprocess.run(["git", "init", "-q", repo], check=True, capture_output=True)
            lines = [dict(self.VERIFY, time="2026-12-04T03:10:00Z"), dict(self.VERIFY, tool="ci", time="2026-12-04T03:20:00Z"),
                     dict(self.VERIFY, suite="mission-look", time="2026-12-04T03:30:00Z")]
            write_lines(os.path.join(repo, ".git", "void-reclaimer-runs.jsonl"), lines)
            snap = collect.snapshot(now=NOW, hours=24, projects=os.path.join(tmp, "none"), repo=repo, audit=repo,
                                    inbox=os.path.join(tmp, "events.jsonl"), joblog=os.path.join(tmp, "jobs.log"))
        self.assertEqual(sorted(e["kind"] for e in snap["timeline"]), ["ci", "verify"])

    def test_handoffs_written(self):
        events = collect.handoff_events([("2026-12-03-1235-x.md", NOW - 100)])
        self.assertEqual([(e["kind"], e["text"], e["file"]) for e in events], [("handoff", "handoff written: 2026-12-03-1235-x.md", "2026-12-03-1235-x.md")])

    def test_a_handoff_is_at_the_time_its_name_gives_else_its_modification_time(self):
        # A handoff is edited after it is written, so its name, not its modification time, says when (local time).
        named = datetime.datetime(2026, 12, 3, 12, 35).timestamp()
        self.assertEqual(collect.handoff_events([("2026-12-03-1235-x.md", NOW - 100)])[0]["ts"], named)
        self.assertEqual(collect.handoff_events([("notes.md", NOW - 100)])[0]["ts"], NOW - 100)
        self.assertEqual(collect.handoff_events([("2026-13-03-1235-x.md", NOW - 100)])[0]["ts"], NOW - 100)

    def test_a_bad_number_in_the_job_log_is_skipped(self):
        good = "%d\t%d\t%d\t0\t/p/reclaimer-w4\ttools/verify.sh" % (NOW - 900, NOW - 800, NOW - 300)
        bad = ["1\tnan\t5\t0\t/p\tx", "1\t2\tinf\t0\t/p\tx", "1\t2\t1e20\t0\t/p\tx", "1\t9\t2\t0\t/p\tx"]
        self.assertEqual(len(collect.heavy_events(bad + [good])), 1)

    def test_a_deeply_nested_json_line_is_skipped(self):
        deep = "[" * 100000 + "]" * 100000
        self.assertEqual(collect.ci_events([deep]), [])
        self.assertEqual(collect.inbox_events([deep]), [])
        self.assertIsNone(collect.json_stamp(deep))

    def test_inbox_events_carry_the_machine_and_a_tone_from_the_kind(self):
        lines = [json.dumps({"time": "2026-12-04T02:00:00-0600", "machine": "t14", "kind": "ci-green", "text": "full CI green", "hash": "abc1234"}),
                 json.dumps({"time": "2026-12-04T02:01:00-0600", "machine": "t14", "kind": "ci-red", "text": "full CI red", "hash": None}),
                 json.dumps({"time": "2026-12-04T02:02:00-0600", "machine": "t14", "kind": "note", "text": "hello"}),
                 json.dumps({"time": "2026-12-04T02:04:00-0600", "machine": "t14", "kind": "gametests-ok", "text": "lane ok"}),
                 json.dumps({"time": "2026-12-04T02:05:00-0600", "machine": "t14", "kind": "gametests-fail", "text": "lane fail"}),
                 "{not json", json.dumps(["list"]), json.dumps({"time": "bad", "machine": "t14", "kind": "x", "text": "y"}),
                 json.dumps({"time": "2026-12-04T02:03:00-0600", "machine": "t14", "kind": "x"})]
        events = collect.inbox_events(lines)
        self.assertEqual([(e["kind"], e["tone"], e["machine"], e["hash"], e["text"]) for e in events],
                         [("inbox", "ok", "t14", "abc1234", "[ci-green] full CI green"), ("inbox", "bad", "t14", None, "[ci-red] full CI red"),
                          ("inbox", "info", "t14", None, "[note] hello"), ("inbox", "ok", "t14", None, "[gametests-ok] lane ok"),
                          ("inbox", "bad", "t14", None, "[gametests-fail] lane fail")])


class Build(unittest.TestCase):
    def test_newest_first_inside_the_window_only(self):
        old = [event("2026-12-03T00:00:00Z", "merge")]
        new = [event("2026-12-04T02:00:00Z", "ci"), event("2026-12-04T02:30:00Z", "merge")]
        events = collect.build_timeline([old, new], NOW - 3600 * 24)
        self.assertEqual([e["kind"] for e in events], ["merge", "ci"])

    def test_only_the_newest_heavy_jobs_stay_up_to_the_cap(self):
        total = collect.HEAVY_CAP + 30
        heavy = [collect.make_event(NOW - 5000 + n, "heavy", "job %d" % n) for n in range(total)]
        events = collect.build_timeline([heavy, [collect.make_event(NOW - 10000, "merge", "old merge")]], NOW - 200000)
        self.assertEqual(sum(1 for e in events if e["kind"] == "heavy"), collect.HEAVY_CAP)
        self.assertEqual(events[0]["text"], "job %d" % (total - 1))
        self.assertIn("old merge", [e["text"] for e in events])
        self.assertNotIn("job 0", [e["text"] for e in events])

    def test_only_the_newest_verifies_stay_up_to_their_cap(self):
        total = collect.VERIFY_CAP + 30
        verify = [collect.make_event(NOW - 5000 + n, "verify", "run %d" % n) for n in range(total)]
        heavy = [collect.make_event(NOW - 5000 + n + 0.5, "heavy", "job %d" % n) for n in range(10)]
        events = collect.build_timeline([verify, heavy], NOW - 200000)
        self.assertEqual(sum(1 for e in events if e["kind"] == "verify"), collect.VERIFY_CAP)
        self.assertEqual(sum(1 for e in events if e["kind"] == "heavy"), 10, "the heavy cap is its own")
        self.assertNotIn("run 0", [e["text"] for e in events])
        self.assertIn("run %d" % (total - 1), [e["text"] for e in events])

    def test_the_text_table_lists_the_newest_events_with_their_machine(self):
        snap = {"generated": "2026-12-04T03:00:00Z", "hours": 24.0, "agents": [], "sessions": [], "timeline": [
                    collect.make_event(NOW, "inbox", "[note] hi", machine="t14"), collect.make_event(NOW - 60, "merge", "Merge x")],
                "pipeline": {"merges": [], "worktrees": [], "ci_due": "", "last_ci": None, "plans": [], "handoffs": []},
                "queue": {"holder": None, "free": True, "waiters": [], "held": False, "lines": []}}
        text = collect.render(snap)
        self.assertIn("TIMELINE (2 events", text)
        self.assertIn("inbox            [note] hi [t14]", text)
        self.assertLess(text.index("[note] hi"), text.index("Merge x"))

    def test_at_most_the_event_cap_stays_newest_first(self):
        keep = collect.EVENT_CAP
        collect.EVENT_CAP = 5
        try:
            events = collect.build_timeline([[collect.make_event(NOW - n, "merge", "m%d" % n) for n in range(8)]], NOW - 100)
        finally:
            collect.EVENT_CAP = keep
        self.assertEqual([e["text"] for e in events], ["m0", "m1", "m2", "m3", "m4"])

    def test_one_line_of_text(self):
        made = collect.make_event(NOW, "merge", "a\n  b\t" + "x" * 400)
        self.assertEqual(len(made["text"]), collect.CLIP)
        self.assertTrue(made["text"].startswith("a b x"))


class Reading(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.tmp, True)

    def log(self, count, start, step, pad=0):
        path = os.path.join(self.tmp, "log.jsonl")
        lines = []
        for n in range(count):
            stamp = datetime.datetime.fromtimestamp(start + n * step, datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
            lines.append(json.dumps({"time": stamp, "n": n, "pad": "p" * pad}))
        write_lines(path, lines)
        return path

    def test_a_short_window_reads_only_the_tail(self):
        path = self.log(4000, NOW - 4000 * 10, 10, pad=100)
        self.assertGreater(os.path.getsize(path), 400_000)
        found = collect.lines_since(path, NOW - 600, collect.json_stamp)
        self.assertLess(len(found), 4000)
        self.assertGreaterEqual(len([line for line in found if json.loads(line)["n"] >= 3940]), 60)

    def test_a_long_window_reads_more_of_the_file_until_the_cutoff(self):
        path = self.log(4000, NOW - 4000 * 10, 10, pad=100)
        found = collect.lines_since(path, NOW - 4000 * 10, collect.json_stamp)
        self.assertEqual(len(found), 4000)

    def test_a_missing_file_or_no_path_is_no_lines(self):
        self.assertEqual(collect.lines_since(os.path.join(self.tmp, "nope"), 0, collect.json_stamp), [])
        self.assertEqual(collect.lines_since(None, 0, collect.json_stamp), [])

    def test_the_job_log_path_follows_the_machines_lock(self):
        keep = {key: os.environ.pop(key, None) for key in ("VR_HEAVY_JOBLOG", "VR_HEAVY_LOCK")}
        try:
            self.assertEqual(collect.jobs_path(), "/tmp/void-reclaimer-heavy-jobs.log")
            os.environ["VR_HEAVY_LOCK"] = "/tmp/x/test.lock"
            self.assertEqual(collect.jobs_path(), "/tmp/x/test-jobs.log")
            os.environ["VR_HEAVY_JOBLOG"] = "/tmp/other.log"
            self.assertEqual(collect.jobs_path(), "/tmp/other.log")
            os.environ["VR_HEAVY_JOBLOG"] = ""
            self.assertIsNone(collect.jobs_path())
        finally:
            for key, value in keep.items():
                os.environ.pop(key, None)
                if value is not None:
                    os.environ[key] = value

    def test_the_snapshot_has_a_timeline_from_every_source(self):
        projects = os.path.join(self.tmp, "projects")
        folder = os.path.join(projects, "sess-1", "subagents", "workflows", "wf_x-1")
        write_lines(os.path.join(folder, "agent-a1.jsonl"), [{"type": "user", "timestamp": "2026-12-04T02:00:00Z", "message": {"role": "user", "content": "go"}},
                                                             assistant("2026-12-04T02:30:00Z", "m1")])
        write_lines(os.path.join(folder, "journal.jsonl"), [{"type": "started", "agentId": "a1", "label": "build:x", "phase": "Build"},
                                                            {"type": "result", "agentId": "a1", "result": {"merged": True, "mergeHash": "abc1234"}}])
        os.utime(os.path.join(folder, "agent-a1.jsonl"), (NOW - 60, NOW - 60))
        inbox_file = os.path.join(self.tmp, "events.jsonl")
        write_lines(inbox_file, [{"time": "2026-12-04T02:40:00Z", "machine": "t14", "kind": "ci-green", "text": "green", "hash": None}])
        joblog = os.path.join(self.tmp, "jobs.log")
        write_lines(joblog, ["%d\t%d\t%d\t0\t/p/reclaimer-w4\ttools/verify.sh" % (NOW - 900, NOW - 800, NOW - 300)])
        repo = os.path.join(self.tmp, "repo")
        os.makedirs(repo)
        snap = collect.snapshot(now=NOW, hours=24, projects=projects, repo=repo, audit=repo, inbox=inbox_file, joblog=joblog)
        kinds = [e["kind"] for e in snap["timeline"]]
        self.assertEqual(sorted(kinds), sorted(["agent-started", "agent-finished", "workflow-started", "workflow-finished", "inbox", "heavy"]))
        self.assertEqual(kinds[0], "heavy")  # the job log's end at NOW - 300 is the newest
        self.assertEqual([e["ts"] for e in snap["timeline"]], sorted((e["ts"] for e in snap["timeline"]), reverse=True))
        posted = [e for e in snap["timeline"] if e["kind"] == "inbox"][0]
        self.assertEqual((posted["machine"], posted["tone"]), ("t14", "ok"))


class Since(unittest.TestCase):
    def setUp(self):
        # 10:00 local time on 2026-12-04, whatever the machine's time zone.
        self.now = datetime.datetime(2026, 12, 4, 10, 0).timestamp()

    def at(self, hhmm, days=0):
        hour, minute = hhmm.split(":")
        return datetime.datetime(2026, 12, 4, int(hour), int(minute)).timestamp() - days * 86400

    def test_a_clock_time_is_the_latest_one_not_in_the_future(self):
        self.assertEqual(collect.resolve_since("09:30", self.now, 48, [])[:2], (self.at("09:30"), "time"))
        self.assertEqual(collect.resolve_since("22:00", self.now, 48, [])[0], self.at("22:00", 1))
        self.assertEqual(collect.resolve_since("9:05", self.now, 48, [])[0], self.at("09:05"))
        self.assertEqual(collect.resolve_since("10:00", self.now, 48, [])[0], self.at("10:00"))
        # The clock time is read in local time, and its label says so (mission-r2-nits): the report's other times are UTC.
        self.assertEqual(collect.resolve_since("9:05", self.now, 48, [])[2], "09:05 local time")

    def test_hours_ago(self):
        since, source, label, clamped = collect.resolve_since("6h", self.now, 24, [])
        self.assertEqual((since, source, clamped), (self.now - 6 * 3600, "hours", False))
        self.assertEqual(collect.resolve_since("1.5h", self.now, 24, [])[0], self.now - 5400)

    def test_default_is_twelve_hours_and_handoff_the_newest_handoff(self):
        handoffs = [collect.make_event(self.now - 7200, "handoff", "old", file="old.md"), collect.make_event(self.now - 3600, "handoff", "new", file="new.md")]
        # A stretch writes a handoff every hour or so: the default is the night, not the span since the last one.
        self.assertEqual(collect.resolve_since(None, self.now, 24, handoffs)[:2], (self.now - 12 * 3600, "hours"))
        self.assertEqual(collect.resolve_since("", self.now, 24, handoffs)[:2], (self.now - 12 * 3600, "hours"))
        since, source, label, _ = collect.resolve_since("handoff", self.now, 24, handoffs)
        self.assertEqual((since, source), (self.now - 3600, "handoff"))
        self.assertIn("new.md", label)
        self.assertEqual(collect.resolve_since("handoff", self.now, 24, [])[:2], (self.now - 12 * 3600, "hours"))
        self.assertEqual(collect.resolve_since("handoff", self.now, 24, [collect.make_event(self.now + 5, "handoff", "future", file="f.md")])[1], "hours")

    def test_never_earlier_than_the_window(self):
        since, _, _, clamped = collect.resolve_since("30h", self.now, 24, [])
        self.assertEqual((since, clamped), (self.now - 24 * 3600, True))
        self.assertEqual(collect.resolve_since("12h", self.now, 6, [])[0], self.now - 6 * 3600)

    def test_a_bad_value_is_refused(self):
        for bad in ("25:00", "10:61", "abc", "0h", "-3h", "12", "10:00:00", "h", "1e3h"):
            with self.assertRaises(ValueError, msg=bad):
                collect.resolve_since(bad, self.now, 24, [])


def snapshot_with(events, now="2026-12-04T03:00:00Z", hours=24.0):
    return {"generated": now, "hours": hours, "timeline": sorted(events, key=lambda e: -e["ts"])}


def finished(ts_text, label, state="finished", merged=None, commit=None, problems=(), error=None):
    agent = {"label": label, "state": state, "branch": "b-" + label, "merged": merged, "mergeHash": "h" if merged else "", "commit": commit,
             "problems": list(problems), "error": error, "unshipped": merged is False and bool(commit)}
    return event(ts_text, "agent-finished", "bad" if state == "failed" else "info", label, agent=agent)


class Overnight(unittest.TestCase):
    def snap(self):
        return snapshot_with([
            event("2026-12-03T10:00:00Z", "merge", text="before the handoff"),
            event("2026-12-03T20:00:00Z", "handoff", file="night.md"),
            event("2026-12-03T21:00:00Z", "merge", text="m1"),
            event("2026-12-03T22:00:00Z", "merge", text="m2"),
            finished("2026-12-03T22:10:00Z", "built-and-merged", merged=True, commit="c1", problems=["owner must pick", "another"]),
            finished("2026-12-03T22:20:00Z", "built-not-shipped", merged=False, commit="c2"),
            finished("2026-12-03T22:30:00Z", "reviewed"),
            finished("2026-12-03T22:40:00Z", "crashed", state="failed", error="agent crashed"),
            finished("2026-12-03T05:00:00Z", "too-old", merged=True, problems=["old problem"]),
            event("2026-12-03T23:00:00Z", "ci", "ok", "full CI green"),
            event("2026-12-03T23:10:00Z", "ci", "bad", "full CI RED"),
            event("2026-12-03T23:20:00Z", "inbox", "bad", "[ci-red] t14", machine="t14", posted_kind="ci-red"),
            event("2026-12-03T23:30:00Z", "inbox", "info", "[note] hi", machine="t14", posted_kind="note"),
            event("2026-12-03T23:40:00Z", "heavy", "ok", "job"),
            event("2026-12-03T23:41:00Z", "heavy", "bad", "failed job"),
            event("2026-12-03T23:50:00Z", "verify", "ok", "verify passed on a"),
            event("2026-12-03T23:51:00Z", "verify", "bad", "verify FAILED on b"),
            event("2026-12-03T23:52:00Z", "verify", "ok", "verify passed on c"),
            event("2026-12-03T05:00:00Z", "verify", "ok", "verify passed before the handoff"),
            event("2026-12-04T04:00:00Z", "merge", text="from the future"),
        ])

    def test_the_counts_since_the_newest_handoff(self):
        report = collect.overnight_report(self.snap(), "handoff")
        self.assertEqual((report["since_source"], report["since"]), ("handoff", "2026-12-03T20:00:00Z"))
        self.assertEqual(report["counts"], {"merges": 2, "agents_finished": 3, "agents_failed": 1, "agents_unshipped": 1, "ci_runs": 3, "ci_green": 1,
                                            "ci_red": 2, "heavy_jobs": 2, "heavy_failed": 1, "verify_runs": 3, "verify_failed": 1,
                                            "problems": 2, "events": report["counts"]["events"]})

    def test_the_lists(self):
        report = collect.overnight_report(self.snap(), "handoff")
        self.assertEqual(report["unshipped"], [{"label": "built-not-shipped", "commit": "c2", "branch": "b-built-not-shipped", "slug": None}])
        self.assertEqual(report["failed"], [{"label": "crashed", "error": "agent crashed"}])
        self.assertEqual([(p["label"], p["text"]) for p in report["problems"]], [("built-and-merged", "owner must pick"), ("built-and-merged", "another")])
        texts = [e["text"] for e in report["events"]]
        self.assertEqual(texts[0], "verify FAILED on b")  # newest first: a failed verify is listed, the ones that passed are counted
        self.assertIn("failed job", texts)
        self.assertNotIn("job", [text for text in texts if text != "failed job"])  # a heavy job that ended well is counted, not listed
        self.assertNotIn("verify passed on a", texts)
        self.assertNotIn("before the handoff", texts)
        self.assertNotIn("too-old", texts)

    def test_a_clock_time_and_hours_choose_the_start(self):
        snap = self.snap()
        six = collect.overnight_report(snap, "6h")
        self.assertEqual(six["since"], "2026-12-03T21:00:00Z")
        self.assertEqual(six["counts"]["merges"], 2)
        short = collect.overnight_report(snap, "1h")
        self.assertEqual((short["counts"]["merges"], short["counts"]["ci_runs"], short["counts"]["agents_finished"]), (0, 0, 0))

    def test_the_default_is_the_last_twelve_hours(self):
        report = collect.overnight_report(self.snap())
        self.assertEqual((report["since_source"], report["since"]), ("hours", "2026-12-03T15:00:00Z"))
        self.assertFalse(report["heavy_capped"])

    def test_verify_counts_at_the_cap_say_they_are_lower_bounds(self):
        events = [event("2026-12-04T02:00:00Z", "verify", "ok", "run %d" % n) for n in range(collect.VERIFY_CAP)]
        self.assertTrue(collect.overnight_report(snapshot_with(events), "12h")["verify_capped"])
        self.assertFalse(collect.overnight_report(snapshot_with(events[1:]), "12h")["verify_capped"])

    def test_heavy_counts_at_the_cap_say_they_are_lower_bounds(self):
        events = [event("2026-12-04T02:00:00Z", "heavy", "ok", "job %d" % n) for n in range(collect.HEAVY_CAP)]
        self.assertTrue(collect.overnight_report(snapshot_with(events), "12h")["heavy_capped"])
        self.assertFalse(collect.overnight_report(snapshot_with(events[1:]), "12h")["heavy_capped"])

    def test_the_other_machines_ci_counts_and_a_note_does_not(self):
        report = collect.overnight_report(self.snap(), "handoff")
        self.assertEqual(report["counts"]["ci_runs"], 3)  # two of ours and the inbox's ci-red; the note is not a CI run

    def test_a_bad_since_raises(self):
        with self.assertRaises(ValueError):
            collect.overnight_report(self.snap(), "nonsense")

    def test_an_empty_timeline(self):
        report = collect.overnight_report(snapshot_with([]), "12h")
        self.assertEqual(sum(report["counts"].values()), 0)
        self.assertEqual((report["events"], report["problems"], report["unshipped"], report["failed"]), ([], [], [], []))

    def test_a_since_older_than_the_window_is_clamped_and_says_so(self):
        report = collect.overnight_report(snapshot_with([], hours=6), "12h")
        self.assertTrue(report["clamped"])
        self.assertEqual(report["since"], "2026-12-03T21:00:00Z")


class OvernightText(unittest.TestCase):
    """collect.py --overnight: the report as plain text (mission-overnight, 2026-12-04), from the Overnight fixture and with no server."""

    def text(self, since="handoff"):
        return collect.render_overnight(collect.overnight_report(Overnight.snap(None), since))

    def test_the_text_has_the_counts_and_the_lists(self):
        text = self.text()
        self.assertIn("since 2026-12-03T20:00:00Z UTC (the newest handoff, night.md)", text)
        for line in ("merges 2", "agents finished 3, failed 1, handed back with work not shipped 1", "CI runs 3 (green 1, red 2)",
                     "verify runs 3 (failed 1)", "heavy jobs 2 (failed 1)", "problems listed by agents 2",
                     "NOT SHIPPED (1)", "built-not-shipped: commit c2 on b-built-not-shipped", "FAILED AGENTS (1)", "crashed: agent crashed",
                     "PROBLEMS (2)", "built-and-merged [12-03T22:10]: owner must pick", "built-and-merged [12-03T22:10]: another"):
            self.assertIn(line, text)
        events = text.split("EVENTS ")[1].splitlines()
        self.assertIn("verify FAILED on b", events[1])  # newest first
        self.assertNotIn("verify passed on a", text)
        self.assertIn("[t14]", text)  # the machine that posted an inbox event

    def test_each_time_names_its_zone(self):
        # mission-r2-nits: the header said "times UTC" next to a local clock label; each time now says which zone it is in.
        header = collect.render_overnight(collect.overnight_report(snapshot_with([]), "01:30")).splitlines()[0]
        self.assertIn(" UTC (01:30 local time) up to 2026-12-04T03:00:00Z UTC", header)
        self.assertIn("event times below are UTC", header)

    def test_an_unshipped_row_with_no_commit_or_branch_is_said_plainly(self):
        report = collect.overnight_report(snapshot_with([]), "12h")
        report["unshipped"] = [{"label": "bare", "commit": None, "branch": None}, {"label": "nobranch", "commit": "c9", "branch": None},
                               {"label": "nocommit", "commit": "", "branch": "b-x"}]
        text = collect.render_overnight(report)
        self.assertNotIn("None", text)
        for line in ("  bare: no commit or branch named", "  nobranch: commit c9, no branch named", "  nocommit: work on b-x, no commit named"):
            self.assertIn(line, text.splitlines())

    def test_an_empty_list_has_no_heading(self):
        text = collect.render_overnight(collect.overnight_report(snapshot_with([]), "12h"))
        for heading in ("NOT SHIPPED", "FAILED AGENTS", "PROBLEMS"):
            self.assertNotIn(heading, text)
        self.assertIn("EVENTS (0, newest first)", text)

    def test_a_long_error_is_one_short_line(self):
        snap = snapshot_with([finished("2026-12-04T02:00:00Z", "wordy", state="failed", error="first line\n\nsecond " + "x" * 400)])
        row = [line for line in collect.render_overnight(collect.overnight_report(snap, "12h")).splitlines() if line.startswith("  wordy")][0]
        self.assertIn("first line second", row)
        self.assertLess(len(row), 190)

    def test_each_count_is_its_own_number(self):
        snap = snapshot_with([finished("2026-12-04T02:00:%02d" % n + "Z", "u%d" % n, merged=False, commit="c%d" % n) for n in range(3)]
                             + [finished("2026-12-04T02:10:00Z", "ok", merged=True)])
        text = collect.render_overnight(collect.overnight_report(snap, "12h"))
        self.assertIn("agents finished 4, failed 0, handed back with work not shipped 3", text)

    def test_a_failed_agent_with_no_error_says_so(self):
        snap = snapshot_with([finished("2026-12-04T02:00:00Z", "silent", state="failed", error=None)])
        self.assertIn("silent: no error given", collect.render_overnight(collect.overnight_report(snap, "12h")))

    def test_the_events_are_cut_at_the_cap_and_a_capped_count_says_so(self):
        events = [event("2026-12-04T02:00:00Z", "merge", text="m%d" % n) for n in range(collect.OVERNIGHT_EVENTS + 5)]
        events += [event("2026-12-04T02:00:00Z", "verify", "ok", "v%d" % n) for n in range(collect.VERIFY_CAP)]
        text = collect.render_overnight(collect.overnight_report(snapshot_with(events), "12h"))
        self.assertIn("EVENTS (%d, newest first, the first %d)" % (collect.OVERNIGHT_EVENTS + 5, collect.OVERNIGHT_EVENTS), text)
        self.assertEqual(sum(1 for line in text.splitlines() if " merge " in line), collect.OVERNIGHT_EVENTS)
        self.assertIn("(at least: the list is capped)", text)

    def test_a_clamped_start_says_so(self):
        self.assertIn("shorter window", collect.render_overnight(collect.overnight_report(snapshot_with([], hours=6), "12h")))


class OvernightCommand(unittest.TestCase):
    """main(): --overnight prints the text or the JSON report from a snapshot, and a bad --since is refused before anything is read."""

    def run_main(self, argv):
        calls = []
        real = collect.snapshot
        collect.snapshot = lambda **kw: calls.append(kw) or Overnight.snap(None)
        out, err = io.StringIO(), io.StringIO()
        try:
            with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
                try:
                    code = collect.main(argv)
                except SystemExit as stop:
                    code = stop.code
        finally:
            collect.snapshot = real
        return code, out.getvalue(), err.getvalue(), calls

    def test_the_text_report(self):
        code, out, _, calls = self.run_main(["--overnight", "--since", "handoff"])
        self.assertEqual(code, 0)
        self.assertTrue(out.startswith("Overnight report, since 2026-12-03T20:00:00Z"))
        self.assertEqual(calls, [{"hours": 24.0}])

    def test_the_json_report(self):
        code, out, _, _ = self.run_main(["--overnight", "--since", "6h", "--json"])
        self.assertEqual(code, 0)
        self.assertEqual(json.loads(out)["since"], "2026-12-03T21:00:00Z")

    def test_a_bad_since_is_refused_before_the_snapshot_is_read(self):
        code, out, err, calls = self.run_main(["--overnight", "--since", "banana"])
        self.assertEqual((code, out, calls), (2, "", []))
        self.assertIn("since must be", err)

    def test_since_alone_is_refused(self):
        code, _, err, calls = self.run_main(["--since", "6h"])
        self.assertEqual((code, calls), (2, []))
        self.assertIn("--since goes with --overnight", err)

    def test_without_the_flag_the_snapshot_is_printed(self):
        calls = []
        real_snapshot, real_render = collect.snapshot, collect.render
        collect.snapshot = lambda **kw: calls.append(kw) or {"x": 1}
        collect.render = lambda snap: "the table"
        try:
            with contextlib.redirect_stdout(io.StringIO()) as out:
                self.assertEqual(collect.main([]), 0)
        finally:
            collect.snapshot, collect.render = real_snapshot, real_render
        self.assertEqual(out.getvalue().strip(), "the table")


class Parse(unittest.TestCase):
    def good(self, **change):
        body = {"machine": "t14", "kind": "ci-green", "text": "full CI green", "hash": "abc1234"}
        body.update(change)
        return json.dumps(body).encode()

    def test_a_good_event(self):
        event_, why = inbox.parse_event(self.good())
        self.assertIsNone(why)
        self.assertEqual(event_, {"machine": "t14", "kind": "ci-green", "text": "full CI green", "hash": "abc1234"})

    def test_the_hash_is_optional(self):
        body = json.dumps({"machine": "t14", "kind": "note", "text": "hi"}).encode()
        self.assertEqual(inbox.parse_event(body)[0]["hash"], None)
        self.assertIsNone(inbox.parse_event(self.good(hash=None))[1])

    def test_unknown_keys_are_dropped_and_the_senders_time_is_not_kept(self):
        event_, _ = inbox.parse_event(self.good(time="1999-01-01T00:00:00Z", extra="x"))
        self.assertEqual(set(event_), {"machine", "kind", "text", "hash"})

    def test_text_is_one_clean_line(self):
        event_, _ = inbox.parse_event(self.good(text="a\nb\t\x00c   d"))
        self.assertEqual(event_["text"], "a b c d")

    def test_refusals(self):
        bad = [b"{not json", b"", b"\xff\xfe", b"[1, 2]", b'"text"', b"null", b"[" * 5000]
        bad += [self.good(machine=None), self.good(machine=""), self.good(machine="has space"), self.good(machine="x" * 41), self.good(machine=5),
                self.good(kind="a/b"), self.good(kind=""), self.good(kind="k" * 41), self.good(kind=["a"]),
                self.good(text=""), self.good(text="   \n"), self.good(text="x" * 501), self.good(text=7),
                self.good(hash="no"), self.good(hash="abc"), self.good(hash="has space!"), self.good(hash=12345), self.good(hash="h" * 65)]
        for body in bad:
            event_, why = inbox.parse_event(body)
            self.assertIsNone(event_, body[:40])
            self.assertTrue(why, body[:40])

    def test_missing_keys_are_refused(self):
        for key in ("machine", "kind", "text"):
            data = {"machine": "t14", "kind": "note", "text": "hi"}
            del data[key]
            self.assertIsNone(inbox.parse_event(json.dumps(data).encode())[0], key)

    def test_the_limits(self):
        self.assertEqual((inbox.MAX_BODY, inbox.MAX_EVENTS, inbox.MAX_TEXT), (4096, 2000, 500))
        self.assertEqual(len(inbox.parse_event(self.good(text="x" * 500))[0]["text"]), 500)


class Store(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.tmp, True)
        self.path = os.path.join(self.tmp, "events.jsonl")

    def lines(self):
        with open(self.path, encoding="utf-8") as handle:
            return [json.loads(line) for line in handle.read().splitlines()]

    def test_a_line_per_event_with_the_servers_time(self):
        store = inbox.Inbox(self.path)
        store.add({"machine": "t14", "kind": "note", "text": "one", "hash": None}, now=NOW)
        store.add({"machine": "t14", "kind": "note", "text": "two", "hash": "abc1234"}, now=NOW + 60)
        lines = self.lines()
        self.assertEqual([line["text"] for line in lines], ["one", "two"])
        self.assertEqual(collect.parse_time(lines[0]["time"]), NOW)
        self.assertEqual(lines[1]["hash"], "abc1234")

    def test_only_the_newest_kept_at_the_cap(self):
        store = inbox.Inbox(self.path, max_events=5)
        for n in range(9):
            store.add({"machine": "t14", "kind": "note", "text": "event %d" % n, "hash": None}, now=NOW + n)
        self.assertEqual([line["text"] for line in self.lines()], ["event %d" % n for n in range(4, 9)])
        self.assertEqual(os.listdir(self.tmp), ["events.jsonl"])  # the temp file is gone

    def test_the_default_cap_is_two_thousand_lines(self):
        store = inbox.Inbox(self.path)
        self.assertEqual(store.max_events, 2000)
        with open(self.path, "w", encoding="utf-8") as handle:
            for n in range(2000):
                handle.write(json.dumps({"time": "2026-12-04T00:00:00Z", "machine": "m", "kind": "k", "text": "old %d" % n, "hash": None}) + "\n")
        store.add({"machine": "t14", "kind": "note", "text": "newest", "hash": None})
        lines = self.lines()
        self.assertEqual((len(lines), lines[0]["text"], lines[-1]["text"]), (2000, "old 1", "newest"))

    def test_the_collector_reads_what_the_inbox_wrote(self):
        inbox.Inbox(self.path).add({"machine": "t14", "kind": "ci-red", "text": "full CI red", "hash": "abc1234"}, now=NOW - 60)
        events = collect.inbox_events(collect.lines_since(self.path, NOW - 3600, collect.json_stamp))
        self.assertEqual([(e["machine"], e["tone"], e["hash"], e["ts"]) for e in events], [("t14", "bad", "abc1234", NOW - 60)])


class Post(unittest.TestCase):
    """POST /api/event through the server."""

    def setUp(self):
        self.tmp = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.tmp, True)
        self.file = os.path.join(self.tmp, "events.jsonl")

    def live(self, lan=True, **options):
        options.setdefault("inbox_file", self.file)
        if lan:
            options.update(token="s3cret", lan=True)
        return Live(self, **options)

    def post(self, live, body, path="/api/event?t=s3cret", headers=None, host=None):
        data = body if isinstance(body, bytes) else json.dumps(body).encode()
        send = {"Content-Type": "application/json"}
        send.update(headers or {})
        if host:
            send["Host"] = host
        connection = http.client.HTTPConnection("127.0.0.1", live.port, timeout=10)
        try:
            connection.request("POST", path, body=data, headers=send)
            response = connection.getresponse()
            return response.status, dict((k.lower(), v) for k, v in response.getheaders()), response.read()
        finally:
            connection.close()

    def stored(self):
        if not os.path.exists(self.file):
            return []
        with open(self.file, encoding="utf-8") as handle:
            return [json.loads(line) for line in handle.read().splitlines()]

    GOOD = {"machine": "t14", "kind": "ci-green", "text": "full CI green", "hash": "abc1234"}

    def test_a_good_event_is_stored_with_the_server_time(self):
        live = self.live()
        status, _, body = self.post(live, self.GOOD)
        self.assertEqual((status, json.loads(body)), (201, {"ok": True}))
        line = self.stored()[0]
        self.assertEqual({key: line[key] for key in ("machine", "kind", "text", "hash")}, self.GOOD)
        self.assertLess(abs(time.time() - collect.parse_time(line["time"])), 10)

    def test_the_token_is_required(self):
        live = self.live()
        for path in ("/api/event", "/api/event?t=", "/api/event?t=wrong", "/api/event?t=s3cre", "/api/event?x=s3cret"):
            self.assertEqual(self.post(live, self.GOOD, path)[0], 403, path)
        self.assertEqual(self.stored(), [])

    def test_a_refused_post_still_gets_its_answer_with_a_big_body_and_closes(self):
        live = self.live()
        status, headers, _ = self.post(live, b"x" * 60000, "/api/event?t=wrong")
        self.assertEqual(status, 403)
        self.assertEqual(self.stored(), [])

    def test_a_local_server_needs_a_local_host_and_no_token(self):
        live = self.live(lan=False)
        self.assertEqual(self.post(live, self.GOOD, "/api/event")[0], 201)
        self.assertEqual(self.post(live, self.GOOD, "/api/event", host="evil.example")[0], 403)
        self.assertEqual(len(self.stored()), 1)

    def test_json_content_type_is_required(self):
        live = self.live()
        for headers in ({"Content-Type": "text/plain"}, {"Content-Type": "application/x-www-form-urlencoded"}, {"Content-Type": ""}):
            self.assertEqual(self.post(live, self.GOOD, headers=headers)[0], 415, headers)
        self.assertEqual(self.post(live, self.GOOD, headers={"Content-Type": "application/json; charset=utf-8"})[0], 201)
        self.assertEqual(len(self.stored()), 1)

    def test_a_body_over_four_kilobytes_is_refused_unread(self):
        live = self.live()
        padded = json.dumps(self.GOOD).encode() + b" " * (inbox.MAX_BODY - len(json.dumps(self.GOOD)))
        self.assertEqual(len(padded), inbox.MAX_BODY)
        self.assertEqual(self.post(live, padded)[0], 201)
        for size in (inbox.MAX_BODY + 1, 5000, 60000):
            status, _, body = self.post(live, padded + b" " * (size - inbox.MAX_BODY))
            self.assertEqual(status, 413, size)
        self.assertEqual(len(self.stored()), 1)

    def test_a_malformed_body_is_a_400_with_the_reason(self):
        live = self.live()
        for body in (b"{not json", b"[]", b"", b'{"machine": "t14"}', json.dumps(dict(self.GOOD, text="x" * 501)).encode(),
                     json.dumps(dict(self.GOOD, machine="no spaces")).encode()):
            status, _, answer = self.post(live, body)
            self.assertEqual(status, 400, body[:30])
            self.assertTrue(json.loads(answer)["error"])
        self.assertEqual(self.stored(), [])

    def test_a_post_without_a_length_is_refused(self):
        live = self.live()
        data = nettest.exchange(live.port, b"POST /api/event?t=s3cret HTTP/1.1\r\nHost: localhost\r\nContent-Type: application/json\r\nConnection: close\r\n\r\n")
        self.assertTrue(data.startswith(b"HTTP/1.1 411"), data[:60])
        self.assertEqual(self.stored(), [])

    def test_a_refused_body_is_read_and_dropped_up_to_a_limit(self):
        for method, args in (("reject", (403, "no")), ("refuse", ())):
            handler = server.Handler.__new__(server.Handler)
            handler.rfile = io.BytesIO(b"x" * 100000)
            handler.headers = {"Content-Length": "100000"}
            handler.path = "/api/snapshot"
            sent = []
            handler.send = lambda status, *rest, **more: sent.append(status)
            getattr(handler, method)(*args)
            self.assertEqual(handler.rfile.tell(), server.DRAIN_MAX, method)
            self.assertEqual(sent, [403 if method == "reject" else 405], method)
            self.assertTrue(handler.close_connection, method)

    def test_only_the_event_path_takes_a_post(self):
        live = self.live()
        for path in ("/", "/api/snapshot?t=s3cret", "/api/overnight?t=s3cret", "/api/write?t=s3cret", "/api/event/x?t=s3cret"):
            status, headers, _ = self.post(live, self.GOOD, path)
            self.assertEqual((status, headers["allow"]), (405, "GET, HEAD"), path)
        self.assertEqual(self.stored(), [])

    def test_the_event_path_takes_nothing_else(self):
        live = self.live()
        for method in ("PUT", "DELETE", "PATCH", "OPTIONS"):
            status, headers, _ = live.ask(method, "/api/event?t=s3cret")
            self.assertEqual((status, headers["allow"]), (405, "POST"), method)
        for method in ("GET", "HEAD"):
            self.assertEqual(live.ask(method, "/api/event?t=s3cret")[0], 405)
        self.assertEqual(self.stored(), [])

    def test_a_post_makes_the_next_snapshot_collect_again(self):
        live = self.live()
        live.ask("GET", "/api/snapshot?t=s3cret")
        live.ask("GET", "/api/snapshot?t=s3cret")
        self.assertEqual(live.calls, 1)
        self.post(live, self.GOOD)
        live.ask("GET", "/api/snapshot?t=s3cret")
        self.assertEqual(live.calls, 2)

    def test_a_failed_post_does_not_empty_the_cache(self):
        live = self.live()
        live.ask("GET", "/api/snapshot?t=s3cret")
        self.post(live, b"{bad")
        live.ask("GET", "/api/snapshot?t=s3cret")
        self.assertEqual(live.calls, 1)

    def test_an_unwritable_inbox_is_a_500_and_the_server_lives(self):
        live = self.live(inbox_file=os.path.join(self.tmp, "no-such-folder", "events.jsonl"))
        status, _, body = self.post(live, self.GOOD)
        self.assertEqual(status, 500)
        self.assertNotIn(self.tmp, body.decode())
        self.assertEqual(live.ask("GET", "/?t=s3cret")[0], 200)

    def test_the_token_is_not_logged_on_a_post(self):
        live = self.live()
        live.server.RequestHandlerClass.log_message = server.Handler.log_message
        log = io.StringIO()
        with contextlib.redirect_stderr(log):
            self.post(live, self.GOOD)
            self.post(live, self.GOOD, "/api/event?t=wrong")
        self.assertIn("POST /api/event", log.getvalue())
        self.assertNotIn("s3cret", log.getvalue())
        self.assertNotIn("wrong", log.getvalue())

    def test_a_posted_event_reaches_the_timeline_through_the_real_collector(self):
        repo = os.path.join(self.tmp, "repo")
        os.makedirs(repo)
        projects = os.path.join(self.tmp, "projects")
        os.makedirs(projects)
        live = self.live(collect_fn=lambda: collect.snapshot(hours=1, projects=projects, audit=repo, repo=repo, inbox=self.file, joblog=os.devnull))
        self.assertEqual(self.post(live, self.GOOD)[0], 201)
        status, _, body = live.ask("GET", "/api/snapshot?t=s3cret")
        self.assertEqual(status, 200)
        posted = [e for e in json.loads(body)["timeline"] if e["kind"] == "inbox"]
        self.assertEqual([(e["machine"], e["tone"], e["hash"]) for e in posted], [("t14", "ok", "abc1234")])
        self.assertEqual(live.ask("GET", "/api/snapshot?t=s3cret")[0], 200)


class Routes(unittest.TestCase):
    def test_the_overnight_route_answers_a_report(self):
        live = Live(self)
        status, headers, body = live.ask("GET", "/api/overnight?since=12h")
        self.assertEqual(status, 200)
        self.assertTrue(headers["content-type"].startswith("application/json"))
        report = json.loads(body)
        self.assertEqual(report["since"], "2026-12-03T15:00:00Z")
        self.assertEqual((report["counts"]["merges"], report["counts"]["ci_red"], report["counts"]["ci_runs"]), (1, 1, 1))
        self.assertEqual(live.calls, 1)

    def test_a_bad_since_is_a_400_and_a_failing_collector_a_500(self):
        live = Live(self)
        status, _, body = live.ask("GET", "/api/overnight?since=banana")
        self.assertEqual(status, 400)
        self.assertIn("since", json.loads(body)["error"])
        live.fail = "disk gone"
        live.server.RequestHandlerClass.cache.stamp = None
        status, _, body = live.ask("GET", "/api/overnight")
        self.assertEqual(status, 500)
        self.assertIn("disk gone", json.loads(body)["error"])

    def test_the_overnight_route_needs_the_token_under_lan(self):
        live = Live(self, token="s3cret", lan=True)
        self.assertEqual(live.ask("GET", "/api/overnight")[0], 403)
        self.assertEqual(live.ask("GET", "/api/overnight?since=12h&t=wrong")[0], 403)
        self.assertEqual(live.ask("GET", "/api/overnight?since=12h&t=s3cret")[0], 200)
        self.assertEqual(live.calls, 1)

    def test_the_page_gets_a_short_timeline_and_the_report_the_whole_list(self):
        many = [collect.make_event(NOW - n, "merge", "m%d" % n) for n in range(400)] + [collect.make_event(NOW - n - 0.5, "heavy", "h%d" % n) for n in range(200)]
        many.sort(key=lambda e: -e["ts"])
        snap = dict(FIXTURE, timeline=many)
        live = Live(self, collect_fn=lambda: snap)
        shown = json.loads(live.ask("GET", "/api/snapshot")[2])["timeline"]
        self.assertEqual((sum(1 for e in shown if e["kind"] == "merge"), sum(1 for e in shown if e["kind"] == "heavy")),
                         (server.SHOWN_EVENTS, server.SHOWN_HEAVY))
        self.assertEqual([e["ts"] for e in shown], sorted((e["ts"] for e in shown), reverse=True))
        self.assertEqual(len(snap["timeline"]), 600)
        report = json.loads(live.ask("GET", "/api/overnight?since=24h")[2])
        self.assertEqual(report["counts"]["merges"], 400)

    def test_the_page_gets_the_newest_verifies_up_to_their_own_cut(self):
        many = [collect.make_event(NOW - n, "merge", "m%d" % n) for n in range(300)] + [collect.make_event(NOW - n - 0.5, "verify", "v%d" % n) for n in range(100)]
        many.sort(key=lambda e: -e["ts"])
        shown = server.slim(dict(FIXTURE, timeline=many))["timeline"]
        self.assertEqual((sum(1 for e in shown if e["kind"] == "merge"), sum(1 for e in shown if e["kind"] == "verify")),
                         (server.SHOWN_EVENTS, server.SHOWN_VERIFY))
        self.assertIn("v0", [e["text"] for e in shown])
        self.assertNotIn("v%d" % server.SHOWN_VERIFY, [e["text"] for e in shown])

    def test_a_snapshot_without_a_timeline_is_sent_as_it_is(self):
        self.assertEqual(server.slim({"agents": []}), {"agents": []})


if __name__ == "__main__":
    unittest.main()
