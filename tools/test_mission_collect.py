#!/usr/bin/env python3
"""tools/mission/collect.py (Mission Control, 2026-12-03) on small fixture journals and transcripts written into a temp folder, never
the live ones: cards, the tier tag of a label, idle time, context size, a finished agent's result, a failed one, the window, the
copies of a resumed run, the heavy queue's text and the git lists.

    python3 tools/test_mission_collect.py
"""
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import time
import unittest

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "mission"))
import collect  # noqa: E402
import glance  # noqa: E402
import sections  # noqa: E402
import words  # noqa: E402
from test_mission_sections import plain_problems  # noqa: E402

NOW = collect.parse_time("2026-12-04T03:00:00Z")


def assistant(stamp, message_id, usage=None, content=None, model="claude-opus-5-5", stop=None, **extra):
    message = {"id": message_id, "model": model, "role": "assistant", "content": content or [{"type": "text", "text": "x"}]}
    if usage is not None:
        message["usage"] = usage
    if stop:
        message["stop_reason"] = stop
    return dict({"type": "assistant", "timestamp": stamp, "message": message}, **extra)


def usage(inp=2, read=0, create=0, out=10):
    return {"input_tokens": inp, "cache_read_input_tokens": read, "cache_creation_input_tokens": create, "output_tokens": out}


def tool(name, arg):
    return [{"type": "tool_use", "name": name, "input": arg}]


def write_lines(path, records):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as handle:
        for record in records:
            handle.write((record if isinstance(record, str) else json.dumps(record)) + "\n")


def age(path, seconds):
    os.utime(path, (NOW - seconds, NOW - seconds))


class Label(unittest.TestCase):
    def test_tier_tag_is_parsed(self):
        parts = collect.parse_label("build[sonnet-high]:mission-collect")
        self.assertEqual((parts["kind"], parts["tier_tag"], parts["model_hint"], parts["effort"], parts["slug"]),
                         ("build", "sonnet-high", "sonnet", "high", "mission-collect"))

    def test_land_tag_with_medium(self):
        parts = collect.parse_label("land[opus-medium]:heavy-wait-warm")
        self.assertEqual((parts["model_hint"], parts["effort"]), ("opus", "medium"))

    def test_no_tag_keeps_the_label(self):
        parts = collect.parse_label("build:vkit-beacon")
        self.assertEqual((parts["kind"], parts["tier_tag"], parts["effort"], parts["slug"]), ("build", None, None, "vkit-beacon"))
        self.assertEqual(collect.parse_label("Fix L32 wedged Mech relief")["slug"], "Fix L32 wedged Mech relief")

    def test_a_tag_with_no_effort_word(self):
        parts = collect.parse_label("probe[haiku]:x")
        self.assertEqual((parts["model_hint"], parts["effort"]), ("haiku", None))


class Summary(unittest.TestCase):
    def test_context_is_input_plus_cache_read_plus_cache_creation_of_the_last_turn(self):
        records = [assistant("2026-12-04T02:00:00Z", "m1", usage(2, 100, 50, 7)),
                   assistant("2026-12-04T02:01:00Z", "m2", usage(3, 1000, 200, 9))]
        summary = collect.summarize_transcript(records)
        self.assertEqual(summary["context_tokens"], 3 + 1000 + 200)

    def test_output_tokens_count_a_split_message_once(self):
        # One message written over two lines (thinking, then the tool call) carries its usage on both.
        records = [assistant("2026-12-04T02:00:00Z", "m1", usage(out=5)), assistant("2026-12-04T02:00:01Z", "m1", usage(out=40)),
                   assistant("2026-12-04T02:00:09Z", "m2", usage(out=7))]
        self.assertEqual(collect.summarize_transcript(records)["output_tokens"], 47)

    def test_last_tool_and_its_first_80_characters(self):
        command = "x" * 120
        records = [assistant("2026-12-04T02:00:00Z", "m1", usage(), tool("Read", {"file_path": "/a/b"})),
                   assistant("2026-12-04T02:00:05Z", "m2", usage(), tool("Bash", {"command": command}))]
        summary = collect.summarize_transcript(records)
        self.assertEqual((summary["last_tool"], summary["last_tool_arg"]), ("Bash", "x" * 80))

    def test_model_is_the_real_one_of_the_last_turn(self):
        records = [assistant("2026-12-04T02:00:00Z", "m1", usage(), model="claude-opus-5-5"),
                   assistant("2026-12-04T02:00:05Z", "m2", usage(), model="claude-sonnet-5-5")]
        self.assertEqual(collect.summarize_transcript(records)["model"], "claude-sonnet-5-5")

    def test_a_structured_answer_ends_the_agent(self):
        records = [assistant("2026-12-04T02:00:00Z", "m1", usage(), tool("StructuredOutput", {"merged": True}))]
        self.assertEqual(collect.summarize_transcript(records)["structured"], {"merged": True})
        records.append(assistant("2026-12-04T02:00:05Z", "m2", usage(), tool("Bash", {"command": "ls"})))
        self.assertIsNone(collect.summarize_transcript(records)["structured"])


class Prompt(unittest.TestCase):
    def test_worktree_and_branch_from_the_prompt_head(self):
        text = "see branch other. START: git -C /home/void/Projects/reclaimer-w12 checkout -B real-one origin/main"
        self.assertEqual(collect.worktree_and_branch("build:x", text), ("reclaimer-w12", "real-one"))
        self.assertEqual(collect.worktree_and_branch("build:x", None), (None, None))
        self.assertEqual(collect.worktree_and_branch("build:x", "work on branch `my-b`."), (None, "my-b"))

    def test_a_quoted_placeholder_is_not_a_branch(self):
        text = 'The builder said: "checkout -B NAME first, else on branch BRANCH". START: you are on branch mission-collect.'
        self.assertEqual(collect.worktree_and_branch("build:x", text), (None, "mission-collect"))

    def test_a_working_card_with_no_named_branch_takes_its_worktrees(self):
        cards = [{"worktree": "reclaimer-w5", "branch": None, "state": "started"}, {"worktree": "reclaimer-w4", "branch": "own", "state": "started"},
                 {"worktree": None, "branch": None, "state": "started"}]
        collect.fill_branches(cards, {"reclaimer-w5": "vkit-merchant", "reclaimer-w4": "other"})
        self.assertEqual([(card["branch"], card["branch_from"]) for card in cards],
                         [("vkit-merchant", "worktree"), ("own", "prompt"), (None, None)])

    def test_a_finished_card_takes_its_slugs_merge_never_its_worktrees_branch_now(self):
        # The vanilla kit 3 lane's cards all read "control-back-to-tab": the branch reclaimer-w5 had checked out hours later.
        cards = [{"worktree": "reclaimer-w5", "branch": None, "state": "finished", "slug": "vkit-creative"},
                 {"worktree": "reclaimer-w5", "branch": None, "state": "failed", "slug": "vkit-gone"},
                 {"worktree": "reclaimer-w5", "branch": None, "state": "started", "slug": "vkit-live"}]
        collect.fill_branches(cards, {"reclaimer-w5": "control-back-to-tab"}, {"vkit-creative"})
        self.assertEqual([(card["branch"], card["branch_from"]) for card in cards],
                         [("vkit-creative", "merge"), (None, None), ("control-back-to-tab", "worktree")])

    def test_a_prompt_that_names_other_lanes_worktrees_finds_its_own(self):
        text = ("PARALLEL WORK: two workflows build in reclaimer-w5/-w6/-w9 and fix agents work in reclaimer-w4/-w8.\n"
                "WORKTREE: work only in /home/void/Projects/reclaimer-w11. Start with: cd /home/void/Projects/reclaimer-w11 && "
                "git checkout -q -B vkit-merchant origin/main.")
        self.assertEqual(collect.worktree_and_branch("build:vkit-merchant", text), ("reclaimer-w11", "vkit-merchant"))
        # Several named and none as its own: none rather than a wrong one.
        self.assertEqual(collect.worktree_and_branch("build:x", "lanes run in reclaimer-w5 and reclaimer-w6"), (None, None))
        self.assertEqual(collect.worktree_and_branch("build:x", "Work ONLY in /home/void/Projects/reclaimer-w4. Not reclaimer-w5."),
                         ("reclaimer-w4", None))


class Journal(unittest.TestCase):
    def lines(self, *records):
        return [json.dumps(record) for record in records]

    def test_started_finished_failed(self):
        parsed = collect.parse_journal(self.lines(
            {"type": "launched"},
            {"type": "started", "agentId": "a1", "label": "build[sonnet-high]:x", "phase": "Build"},
            {"type": "started", "agentId": "a2", "label": "check:x", "phase": "Check"},
            {"type": "started", "agentId": "a3", "label": "land:x", "phase": "Land"},
            {"type": "result", "agentId": "a1", "result": {"merged": False, "mergeHash": "", "problems": ["first", "second"]}},
            {"type": "result", "agentId": "a3", "result": {"error": "agent crashed"}}))
        self.assertEqual((parsed["a1"]["state"], parsed["a2"]["state"], parsed["a3"]["state"]), ("finished", "started", "failed"))
        self.assertEqual((parsed["a1"]["label"], parsed["a1"]["phase"]), ("build[sonnet-high]:x", "Build"))
        self.assertIn("agent crashed", parsed["a3"]["error"])

    def test_a_failed_line_fails_the_agent(self):
        parsed = collect.parse_journal(self.lines({"type": "started", "agentId": "a1", "label": "x", "phase": "P"},
                                                  {"type": "failed", "agentId": "a1", "error": "boom"}))
        self.assertEqual((parsed["a1"]["state"], parsed["a1"]["error"]), ("failed", "boom"))

    def test_an_agent_id_that_is_not_text_is_skipped(self):
        agents = collect.parse_journal([json.dumps({"type": "started", "agentId": ["a"], "label": "x"}),
                                        json.dumps({"type": "started", "agentId": "b", "label": "y"})])
        self.assertEqual(sorted(agents), ["b"])

    def test_garbage_lines_are_skipped(self):
        self.assertEqual(collect.parse_journal(["not json", "[1]", "{}"]), {})

    def test_result_summary(self):
        summary = collect.result_summary({"merged": True, "mergeHash": "abc123", "problems": ["one", "two"]})
        self.assertEqual((summary["merged"], summary["mergeHash"], summary["first_problem"]), (True, "abc123", "one"))
        self.assertIsNone(collect.result_summary({"problems": []})["first_problem"])
        self.assertEqual(collect.result_summary("  a plain\n answer ")["summary"], "a plain answer")
        self.assertIsNone(collect.result_summary("  "))
        self.assertIsNone(collect.result_summary(None))

    def test_a_plain_text_result_is_an_answer_and_an_empty_one_fails(self):
        parsed = collect.parse_journal(self.lines(
            {"type": "started", "agentId": "t1", "label": "read:x", "phase": "Read"},
            {"type": "started", "agentId": "t2", "label": "read:y", "phase": "Read"},
            {"type": "started", "agentId": "t3", "label": "read:z", "phase": "Read"},
            {"type": "result", "agentId": "t1", "result": "## Item 6, the per-section view"},
            {"type": "result", "agentId": "t2", "result": "   "},
            {"type": "result", "agentId": "t3", "result": None}))
        self.assertEqual((parsed["t1"]["state"], parsed["t1"]["error"]), ("finished", None))
        self.assertEqual((parsed["t2"]["state"], parsed["t3"]["state"]), ("failed", "failed"))


class Edges(unittest.TestCase):
    def setUp(self):
        self.projects = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.projects, True)
        self.session = "sess-1"
        self.run = "wf_aaa-111"
        self.folder = os.path.join(self.projects, self.session, "subagents", "workflows", self.run)

    def agent(self, agent_id, label, records, meta=True, mtime_age=60, head=None):
        path = os.path.join(self.folder, "agent-%s.jsonl" % agent_id)
        first = {"type": "user", "timestamp": "2026-12-04T01:00:00Z",
                 "message": {"role": "user", "content": head or "Work in /home/void/Projects/reclaimer-w4 on branch my-branch. Go."}}
        write_lines(path, [first] + records)
        if meta:
            with open(path[:-6] + ".meta.json", "w") as handle:
                json.dump({"description": label, "agentType": "builder", "workflowPhase": "Build"}, handle)
        age(path, mtime_age)
        return path

    def journal(self, *records):
        write_lines(os.path.join(self.folder, "journal.jsonl"), list(records))

    def script(self, name="my-flow"):
        write_lines(os.path.join(self.projects, self.session, "workflows", "scripts", "%s-%s.js" % (name, self.run)),
                    ["export const meta = {", "  name: 'the-flow',", "}"])

    def cards(self, hours=24):
        return {card["id"]: card for card in collect.collect_agents(self.projects, NOW, hours)}

    def test_a_running_agent_card(self):
        self.script()
        self.journal({"type": "started", "agentId": "r1", "label": "build[sonnet-high]:slug-a", "phase": "Build"})
        self.agent("r1", "build[sonnet-high]:slug-a", [
            assistant("2026-12-04T02:58:00Z", "m1", usage(2, 4000, 1000, 30), tool("Bash", {"command": "tools/heavy.sh tools/verify.sh"}),
                      model="claude-sonnet-5-5"),
            assistant("2026-12-04T02:59:30Z", "m2", usage(3, 9000, 500, 70), tool("Edit", {"file_path": "/home/void/Projects/reclaimer-w4/a.py"}),
                      model="claude-sonnet-5-5")])
        card = self.cards()["r1"]
        self.assertEqual((card["state"], card["run"], card["workflow"], card["phase"]), ("started", self.run, "the-flow", "Build"))
        self.assertEqual((card["tier_tag"], card["model"], card["effort"]), ("sonnet-high", "claude-sonnet-5-5", "high"))
        self.assertEqual((card["worktree"], card["branch"]), ("reclaimer-w4", "my-branch"))
        self.assertEqual((card["last_tool"], card["last_tool_arg"]), ("Edit", "/home/void/Projects/reclaimer-w4/a.py"))
        self.assertEqual(card["idle_s"], 30)
        self.assertEqual(card["context_tokens"], 3 + 9000 + 500)
        self.assertEqual(card["output_tokens"], 100)
        self.assertFalse(card["output_partial"])
        self.assertIsNone(card["result"])

    def test_a_finished_agent_carries_its_result(self):
        self.journal({"type": "started", "agentId": "f1", "label": "land[opus-medium]:slug-b", "phase": "Land"},
                     {"type": "result", "agentId": "f1", "result": {"merged": True, "mergeHash": "deadbeef1", "problems": ["p1", "p2"]}})
        self.agent("f1", "land[opus-medium]:slug-b", [assistant("2026-12-04T02:30:00Z", "m1", usage(), tool("StructuredOutput", {}))])
        card = self.cards()["f1"]
        self.assertEqual(card["state"], "finished")
        self.assertEqual((card["result"]["merged"], card["result"]["mergeHash"], card["result"]["first_problem"]), (True, "deadbeef1", "p1"))
        self.assertEqual(card["idle_s"], 1800)

    def test_a_plain_text_answer_finishes_the_card_and_is_not_a_failure_anywhere(self):
        # A workflow agent with no schema hands back text; the journal keeps it as the result (seen 2026-12-04 on merged builders).
        self.journal({"type": "started", "agentId": "p1", "label": "build[sonnet-high]:slug-p", "phase": "Build"},
                     {"type": "result", "agentId": "p1", "result": "slug-p merged as e1ac09f51 with two tests"})
        self.agent("p1", "build[sonnet-high]:slug-p", [assistant("2026-12-04T02:30:00Z", "m1", usage())])
        card = self.cards()["p1"]
        self.assertEqual((card["state"], card["error"]), ("finished", None))
        self.assertEqual(card["result"]["summary"], "slug-p merged as e1ac09f51 with two tests")
        glance = glance_of(gsnap([card]))
        self.assertEqual([item for item in glance["needs_you"] if item["kind"] == "failed"], [])
        self.assertEqual(glance["last_12h"]["failed"], 0)
        events = collect.agent_events([card])
        report = collect.overnight_report({"generated": "2026-12-04T03:00:00Z", "hours": 24.0,
                                           "timeline": sorted(events, key=lambda e: -e["ts"])}, "12h")
        self.assertEqual((report["counts"]["agents_failed"], report["failed"]), (0, []))

    def test_a_failed_agent(self):
        self.journal({"type": "started", "agentId": "x1", "label": "build:slug-c", "phase": "Build"},
                     {"type": "failed", "agentId": "x1", "error": "context exhausted"})
        self.agent("x1", "build:slug-c", [assistant("2026-12-04T02:00:00Z", "m1", usage())])
        card = self.cards()["x1"]
        self.assertEqual((card["state"], card["error"]), ("failed", "context exhausted"))

    def test_no_result_in_the_journal_but_a_structured_answer_is_finished(self):
        self.journal({"type": "started", "agentId": "s1", "label": "build:slug-d", "phase": "Build"})
        self.agent("s1", "build:slug-d", [assistant("2026-12-04T02:00:00Z", "m1", usage(), tool("StructuredOutput", {"merged": False, "mergeHash": ""}))])
        card = self.cards()["s1"]
        self.assertEqual((card["state"], card["result"]["merged"]), ("finished", False))

    def test_a_run_resumed_in_another_session_folder_finds_its_journal_and_newest_copy(self):
        other = os.path.join(self.projects, "sess-2", "subagents", "workflows", self.run)
        write_lines(os.path.join(other, "journal.jsonl"), [
            {"type": "started", "agentId": "c1", "label": "build:slug-e", "phase": "Build"},
            {"type": "result", "agentId": "c1", "result": {"merged": True, "mergeHash": "cafe"}}])
        old = self.agent("c1", "build:slug-e", [assistant("2026-12-04T01:10:00Z", "m1", usage())], mtime_age=7200)
        newer = os.path.join(other, "agent-c1.jsonl")
        write_lines(newer, [assistant("2026-12-04T02:50:00Z", "m1", usage(), tool("StructuredOutput", {}))])
        age(newer, 600)
        cards = collect.collect_agents(self.projects, NOW, 24)
        self.assertEqual([card["id"] for card in cards].count("c1"), 1)
        card = [c for c in cards if c["id"] == "c1"][0]
        self.assertEqual((card["state"], card["session"], card["idle_s"], card["label"]), ("finished", "sess-2", 600, "build:slug-e"))
        self.assertTrue(os.path.exists(old))

    def test_only_files_changed_in_the_window_are_read(self):
        self.journal({"type": "started", "agentId": "n1", "label": "build:new", "phase": "Build"},
                     {"type": "started", "agentId": "o1", "label": "build:old", "phase": "Build"})
        self.agent("n1", "build:new", [assistant("2026-12-04T02:59:00Z", "m1", usage())], mtime_age=3600)
        self.agent("o1", "build:old", [assistant("2026-12-03T01:00:00Z", "m1", usage())], mtime_age=30 * 3600)
        self.assertEqual(sorted(self.cards()), ["n1"])
        self.assertEqual(sorted(self.cards(hours=48)), ["n1", "o1"])

    def test_a_big_transcript_is_read_at_its_tail_and_marked_partial(self):
        self.journal({"type": "started", "agentId": "b1", "label": "build:big", "phase": "Build"})
        records = [assistant("2026-12-04T01:%02d:00Z" % (i % 60), "m%d" % i, usage(2, 5000 + i, 0, 50)) for i in range(40)]
        old_max, old_tail = collect.FULL_MAX, collect.TAIL_BYTES
        collect.FULL_MAX, collect.TAIL_BYTES = 2000, 3000
        self.addCleanup(lambda: (setattr(collect, "FULL_MAX", old_max), setattr(collect, "TAIL_BYTES", old_tail)))
        self.agent("b1", "build:big", records)
        card = self.cards()["b1"]
        self.assertTrue(card["output_partial"])
        self.assertEqual(card["context_tokens"], 2 + 5039)
        self.assertLess(card["output_tokens"], 40 * 50)
        self.assertGreater(card["output_tokens"], 0)

    def test_an_agent_tool_subagent_has_no_journal_and_ends_with_its_handback(self):
        path = os.path.join(self.projects, self.session, "subagents", "agent-sub1.jsonl")
        write_lines(path, [assistant("2026-12-04T02:40:00Z", "m1", usage(2, 300, 0, 11), tool("SubagentHandback", {"message": "Done: built it."}))])
        with open(path[:-6] + ".meta.json", "w") as handle:
            json.dump({"description": "Fix L32", "agentType": "general-purpose"}, handle)
        age(path, 100)
        card = self.cards()["sub1"]
        self.assertEqual((card["source"], card["label"], card["state"], card["run"]), ("subagent", "Fix L32", "finished", None))
        self.assertEqual(card["result"]["summary"], "Done: built it.")

    def test_a_main_session_line(self):
        write_lines(os.path.join(self.projects, "main-1.jsonl"), [
            assistant("2026-12-04T02:55:00Z", "m1", usage(1, 800000, 2000, 5), cwd="/home/void/Projects/reclaimer", gitBranch="main"),
            {"type": "user", "timestamp": "2026-12-04T02:58:00Z", "message": {"role": "user", "content": "hi"}}])
        age(os.path.join(self.projects, "main-1.jsonl"), 100)
        write_lines(os.path.join(self.projects, "old-1.jsonl"), [assistant("2026-12-01T02:55:00Z", "m1", usage())])
        age(os.path.join(self.projects, "old-1.jsonl"), 3 * 86400)
        lines = collect.collect_sessions(self.projects, NOW, 24)
        self.assertEqual([line["id"] for line in lines], ["main-1"])
        self.assertEqual((lines[0]["context_tokens"], lines[0]["git_branch"], lines[0]["idle_s"]), (802001, "main", 120))

    def tree(self, *roots):
        listing = []
        for root in roots:
            for folder, dirs, files in os.walk(root):
                for name in sorted(dirs + files):
                    stat = os.stat(os.path.join(folder, name))
                    listing.append((os.path.join(folder, name), stat.st_size, stat.st_mtime_ns))
        return sorted(listing)

    def test_snapshot_reads_nothing_but_writes_nothing(self):
        self.script()
        self.journal({"type": "started", "agentId": "w1", "label": "build:w", "phase": "Build"})
        self.agent("w1", "build:w", [assistant("2026-12-04T02:59:00Z", "m1", usage())])
        write_lines(os.path.join(self.projects, "main-1.jsonl"), [assistant("2026-12-04T02:55:00Z", "m1", usage())])
        age(os.path.join(self.projects, "main-1.jsonl"), 100)
        repo = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, repo, True)
        before = self.tree(self.projects, repo)
        snap = collect.snapshot(now=NOW, hours=24, projects=self.projects, repo=repo, audit=repo, inbox=os.devnull, joblog=os.devnull)
        self.assertEqual([card["id"] for card in snap["agents"]], ["w1"])
        self.assertEqual([lane["name"] for lane in snap["glance"]["lanes"]], ["the-flow"])
        self.assertEqual(self.tree(self.projects, repo), before)

    def test_an_odd_but_valid_line_does_not_stop_the_card(self):
        self.journal({"type": "started", "agentId": "q1", "label": "build:odd", "phase": "Build"})
        self.agent("q1", "build:odd", [
            {"type": "assistant", "timestamp": "2026-12-04T02:50:00Z", "message": "just a string"},
            assistant("2026-12-04T02:51:00Z", "m1", {"input_tokens": "x", "output_tokens": "x", "cache_read_input_tokens": [1]}),
            assistant("2026-12-04T02:52:00Z", "m2", usage(1, 10, 0, 7))])
        card = self.cards()["q1"]
        self.assertEqual((card["state"], card["context_tokens"], card["output_tokens"]), ("started", 11, 7))

    def test_one_file_that_breaks_the_reader_is_an_unreadable_card_and_the_rest_stand(self):
        self.journal({"type": "started", "agentId": "g1", "label": "build:good", "phase": "Build"},
                     {"type": "started", "agentId": "u1", "label": "build:bad", "phase": "Build"})
        self.agent("g1", "build:good", [assistant("2026-12-04T02:59:00Z", "m1", usage())])
        bad = self.agent("u1", "build:bad", [assistant("2026-12-04T02:59:00Z", "m1", usage())])
        real = collect.read_transcript

        def reader(path):
            if path == bad:
                raise TypeError("odd shape")
            return real(path)
        collect.read_transcript = reader
        self.addCleanup(setattr, collect, "read_transcript", real)
        cards = self.cards()
        self.assertEqual(cards["g1"]["state"], "started")
        self.assertEqual((cards["u1"]["state"], cards["u1"]["path"], cards["u1"]["error"]), ("unreadable", bad, "TypeError: odd shape"))
        self.assertIn("unreadable", collect.render({"generated": "t", "hours": 24, "agents": list(cards.values()), "sessions": [],
                                                    "pipeline": {"ci_due": "", "last_ci": None, "plans": [], "worktrees": [], "merges": []},
                                                    "queue": {"holder": None, "free": True, "waiters": []}}))

    def test_a_copy_with_no_meta_takes_the_meta_of_another_copy(self):
        older = self.agent("m9", "build[opus-high]:from-meta", [assistant("2026-12-04T01:10:00Z", "m1", usage())], mtime_age=7200)
        newer = os.path.join(self.projects, "sess-2", "subagents", "workflows", self.run, "agent-m9.jsonl")
        write_lines(newer, [assistant("2026-12-04T02:50:00Z", "m1", usage())])
        age(newer, 600)
        card = self.cards()["m9"]
        self.assertEqual((card["session"], card["label"], card["phase"], card["tier_tag"]), ("sess-2", "build[opus-high]:from-meta", "Build", "opus-high"))
        self.assertTrue(os.path.exists(older))


class LandSubject(unittest.TestCase):
    """tools/land.sh writes the merge subject "Merge BRANCH: TITLE" that parse_merges and landed_slugs read back (mission-test-hygiene)."""

    LAND = os.path.join(os.path.dirname(os.path.abspath(__file__)), "land.sh")

    def subject_line(self):
        with open(self.LAND, encoding="utf-8") as handle:
            lines = [line.strip() for line in handle if line.strip().startswith("message=")]
        self.assertEqual(len(lines), 1, "land.sh must set the merge message in exactly one line: %r" % lines)
        return lines[0]

    def merged_log(self, branch, title):
        """land.sh's own message line, run on a branch and title, as a merge commit's `git log` line on a throwaway repo."""
        line = self.subject_line()
        message = subprocess.run(["bash", "-c", 'branch=$1; title=$2; %s; printf %%s "$message"' % line, "bash", branch, title],
                                 check=True, capture_output=True, text=True).stdout
        repo = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, repo, True)
        env = dict(os.environ, GIT_AUTHOR_NAME="t", GIT_AUTHOR_EMAIL="t@t", GIT_COMMITTER_NAME="t", GIT_COMMITTER_EMAIL="t@t")

        def git(*args, stdin=None):
            return subprocess.run(["git", "-C", repo, *args], check=True, capture_output=True, text=True, env=env, input=stdin).stdout.strip()
        git("init", "-q")
        git("commit", "-q", "--allow-empty", "-m", "base")
        tree = git("rev-parse", "HEAD^{tree}")
        merge = git("commit-tree", tree, "-p", "HEAD", "-p", "HEAD", "-F", "-", stdin=message + "\n\nbody line\n")
        git("update-ref", "HEAD", merge)
        return git("log", "--first-parent", "-1", "--format=%h%x09%cI%x09%s")

    def test_the_message_is_merge_branch_colon_title(self):
        self.assertEqual(self.subject_line(), 'message="Merge $branch: $title"')

    def test_a_merge_as_land_sh_writes_it_is_read_back(self):
        merges = collect.parse_merges(self.merged_log("mission-test-hygiene", "mission-test-hygiene: Tools, a: b"))
        self.assertEqual([m["subject"] for m in merges], ["Merge mission-test-hygiene: mission-test-hygiene: Tools, a: b"])
        self.assertEqual(collect.landed_slugs(merges), {"mission-test-hygiene"})

    def test_a_branch_with_a_slash_is_read_back_whole(self):
        merges = collect.parse_merges(self.merged_log("art/staging", "art: Art, x"))
        self.assertEqual(collect.landed_slugs(merges), {"art/staging"})


class Pipeline(unittest.TestCase):
    def test_merges(self):
        merges = collect.parse_merges("abc\t2026-12-03T20:34:00-06:00\tMerge x: x: Tools, a\tb\nbad line\n")
        self.assertEqual(merges, [{"sha": "abc", "time": "2026-12-03T20:34:00-06:00", "subject": "Merge x: x: Tools, a\tb"}])

    def test_worktrees(self):
        text = ("worktree /p/reclaimer\nHEAD abcdef1234567890\nbranch refs/heads/main\n\n"
                "worktree /p/reclaimer-w4\nHEAD 1234567890abcdef\nbranch refs/heads/mission-collect\n\n"
                "worktree /p/reclaimer-w9\nHEAD fedcba0987654321\ndetached\n")
        trees = collect.parse_worktrees(text)
        self.assertEqual([(t["path"], t["branch"], t["head"]) for t in trees],
                         [("/p/reclaimer", "main", "abcdef12"), ("/p/reclaimer-w4", "mission-collect", "12345678"),
                          ("/p/reclaimer-w9", None, "fedcba09")])

    def test_queue_free_held_and_waiting(self):
        free = collect.parse_queue("lock:   free (/tmp/void-reclaimer-heavy.lock)\nqueue:  no jobs waiting\n")
        self.assertEqual((free["free"], free["held"], free["waiters"]), (True, False, []))
        text = ("lock:   HELD (/tmp/x.lock) by pid 12 for 3m05s, in ~/Projects/reclaimer-w3: tools/verify.sh\n"
                "        guess: ends about 20:50\nqueue:  oldest first (/tmp/x.lock.queue)\n"
                "  1. pid 77 waiting, asked 2m10s ago, at the lock: next, in ~/Projects/reclaimer-w4: tools/ship.sh\n"
                "      guess: starts about 20:55\ntotal:  1 job waiting\n")
        queue = collect.parse_queue(text)
        self.assertEqual((queue["holder"]["pid"], queue["holder"]["held_for"], queue["holder"]["command"]), (12, "3m05s", "tools/verify.sh"))
        self.assertEqual([(w["pid"], w["command"]) for w in queue["waiters"]], [(77, "tools/ship.sh")])

    def test_last_ci_is_the_newest_full_run(self):
        lines = [json.dumps({"tool": "ci", "suite": "all", "result": "fail", "time": "t1", "sha": "a", "seconds": 5}),
                 json.dumps({"tool": "ci", "suite": "all", "result": "ok", "time": "t2", "sha": "b", "seconds": 9}),
                 json.dumps({"tool": "ci", "suite": "restart-x", "result": "ok", "time": "t3", "sha": "c"}),
                 json.dumps({"tool": "verify", "suite": "all", "result": "ok", "time": "t4", "sha": "d"}), "garbage"]
        self.assertEqual((collect.last_ci(lines)["sha"], collect.last_ci(lines)["result"]), ("b", "ok"))
        self.assertIsNone(collect.last_ci([]))

    def test_text_table_names_the_parts(self):
        snap = {"generated": "2026-12-04T03:00:00Z", "hours": 24.0, "agents": [], "sessions": [],
                "pipeline": {"merges": [], "worktrees": [], "ci_due": "Full CI: not due", "last_ci": None, "plans": [], "handoffs": []},
                "queue": {"holder": None, "free": True, "waiters": [], "held": False, "lines": []}}
        text = collect.render(snap)
        for word in ("AGENTS (0)", "SESSIONS (0)", "PIPELINE", "QUEUE", "lock free", "Full CI: not due"):
            self.assertIn(word, text)


def gcard(label, state="finished", run="wf_a", workflow="lane-a", ended="2026-12-04T02:00:00Z", source="workflow", **result):
    """A card as the collector makes it, for the glance."""
    parts = collect.parse_label(label)
    return {"id": label + "@" + str(run), "label": label, "kind": parts["kind"], "slug": parts["slug"], "source": source, "run": run,
            "workflow": workflow, "state": state, "started": "2026-12-04T01:00:00Z", "last_activity": ended,
            "idle_s": result.pop("idle_s", 60), "last_tool": "Bash", "error": result.pop("error", None),
            "result": collect.result_summary(result) if result else None}


def gsnap(agents, merges=(), timeline=(), last_ci=None, ci_due="Full CI: not due: 2 of 10 game-code merges, no saved-data change.",
          holder=None, lines=(), worktrees=()):
    return {"generated": "2026-12-04T03:00:00Z", "hours": 24.0, "agents": list(agents), "timeline": list(timeline),
            "pipeline": {"merges": list(merges), "last_ci": last_ci or {"time": "2026-12-03T21:00:00Z", "sha": "b17d6417bc", "result": "ok"},
                         "ci_due": ci_due, "plans": [], "worktrees": list(worktrees)},
            "queue": {"holder": holder, "free": holder is None, "waiters": [], "lines": list(lines)}}


def merge(slug, title, sha="5331cb82f", when="2026-12-04T02:30:00Z"):
    return {"sha": sha, "time": when, "subject": "Merge %s: %s: %s" % (slug, slug, title)}


def glance_of(snap):
    return collect.glance.glance(snap, collect.parse_time)


class Glance(unittest.TestCase):
    """The page's summary: agents grouped into PR lines by slug and into lanes by workflow run, what needs the owner, the routine notes."""

    def test_the_agents_of_one_slug_are_one_pr_line_with_its_stages_and_its_merge_title(self):
        agents = [gcard("land[opus-medium]:vkit-creative", merged=True, mergeHash="ceebeca68"), gcard("build[sonnet-high]:vkit-creative"),
                  gcard("check[opus-high]:vkit-creative"), gcard("build:vkit-lectern", merged=False, commit="abc1234")]
        lanes = glance_of(gsnap(agents, [merge("vkit-creative", "UI redo, step 20: the creative inventory", "ceebeca68")]))["lanes"]
        self.assertEqual(len(lanes), 1)
        lines = {line["slug"]: line for line in lanes[0]["prs"]}
        self.assertEqual(set(lines), {"vkit-creative", "vkit-lectern"})
        creative = lines["vkit-creative"]
        self.assertEqual(creative["title"], "UI redo, step 20: the creative inventory")
        self.assertEqual([stage["stage"] for stage in creative["stages"]], ["build", "check", "land"])
        self.assertEqual((creative["landed"], creative["hash"]), (True, "ceebeca"))
        self.assertEqual(len(creative["agents"]), 3)
        self.assertEqual((lines["vkit-lectern"]["title"], lines["vkit-lectern"]["landed"]), ("vkit-lectern", False))
        self.assertEqual((lanes[0]["name"], lanes[0]["landed"], lanes[0]["total"]), ("lane-a", 1, 2))

    def test_lanes_are_workflow_runs_newest_first_and_a_lone_agent_is_its_own(self):
        agents = [gcard("build:a", run="wf_1", workflow="older", ended="2026-12-04T01:00:00Z"),
                  gcard("build:b", run="wf_2", workflow="newer", ended="2026-12-04T02:00:00Z"),
                  gcard("build:c", run="wf_2", workflow="newer", ended="2026-12-04T02:10:00Z"),
                  gcard("land[opus-medium]:solo", run=None, workflow=None, source="subagent", ended="2026-12-04T02:20:00Z"),
                  gcard("Review L32 diff", run=None, workflow=None, source="subagent", ended="2026-12-04T00:20:00Z")]
        lanes = glance_of(gsnap(agents))["lanes"]
        self.assertEqual([lane["name"] for lane in lanes], ["Helper agent: solo", "newer", "older", "Helper agent: Review L32 diff"])
        self.assertEqual([len(lane["prs"]) for lane in lanes], [1, 2, 1, 1])

    def test_a_running_lane_comes_first_and_says_what_it_does(self):
        agents = [gcard("build:done", ended="2026-12-04T02:59:00Z", run="wf_1", workflow="finished-lane"),
                  gcard("check:live", state="started", run="wf_2", workflow="busy-lane", ended="2026-12-04T02:00:00Z", idle_s=300)]
        glance = glance_of(gsnap(agents))
        self.assertEqual([lane["name"] for lane in glance["lanes"]], ["busy-lane", "finished-lane"])
        self.assertEqual(glance["right_now"]["lanes"], [{"lane": "busy-lane", "text": "checking live, running a command, quiet for 5 min"}])
        self.assertIn("is free", glance["right_now"]["lock"])

    def test_only_agents_that_merge_say_landed_or_not(self):
        agents = [gcard("check:read-only", merged=False), gcard("probe:look", merged=False), gcard("build:made", merged=False, commit="abc1234")]
        lines = {line["slug"]: line for line in glance_of(gsnap(agents))["lanes"][0]["prs"]}
        self.assertEqual((lines["read-only"]["landed"], lines["look"]["landed"], lines["made"]["landed"]), (None, None, False))
        self.assertFalse(collect.glance.is_shipper(agents[0]))
        self.assertTrue(collect.glance.is_shipper(agents[2]))
        snap = dict(gsnap(agents), sessions=[], hours=24.0, queue={"holder": None, "free": True, "waiters": []})
        snap["pipeline"].update(worktrees=[], handoffs=[], last_ci=None)
        for card in snap["agents"]:
            card.update(model="m", context_tokens=1, output_tokens=1, output_partial=False, worktree=None, last_tool=None)
        text = collect.render(snap)
        self.assertEqual(text.count("merged="), 1)

    def test_needs_you_names_failures_unshipped_work_a_red_or_overdue_ci_and_a_stuck_lock(self):
        failed = gcard("build[sonnet-high]:broke", state="failed", error="agent crashed")
        made = gcard("build:made", merged=False, commit="abc1234567")
        timeline = [{"kind": "agent-finished", "ts": collect.parse_time("2026-12-04T02:00:00Z"),
                     "agent": {"label": "build:made", "slug": "made", "unshipped": True, "commit": "abc1234567"}}]
        holder = {"pid": 1, "held_for": "1h40m", "folder": "~/Projects/reclaimer-w4", "command": 'tools/ship.sh "x: y" "x: y" body.md'}
        glance = glance_of(gsnap([failed, made], timeline=timeline, holder=holder,
                                 last_ci={"time": "2026-12-03T21:00:00Z", "sha": "b17d6417bc", "result": "failed", "failing": ["RestartSuite"]},
                                 ci_due="Full CI: overdue: 12 of 10 game-code merges. Due since 17:47"))
        kinds = [item["kind"] for item in glance["needs_you"]]
        self.assertEqual(kinds, ["ci", "ci_due", "lock", "failed", "unshipped"])
        texts = " | ".join(item["text"] for item in glance["needs_you"])
        for words in ("failed: RestartSuite", "overdue", "shipping x for 1.7 h", "The build agent of broke failed: agent crashed",
                      "The build agent of made handed back commit abc1234"):
            self.assertIn(words, texts)
        self.assertEqual(glance["last_12h"]["failed"], 1)
        self.assertEqual(glance["last_12h"]["stalled"], 1)

    def test_every_needs_you_item_says_how_it_waits_from_one_closed_set(self):
        # One snapshot that raises every kind: a red and an overdue CI, a stuck lock, a silent, a failed and an unreadable agent,
        # unshipped work, a worktree holding work and a source that failed to read.
        agents = [gcard("build:broke", state="failed", error="crashed"), gcard("build:odd", state="unreadable", error="TypeError: odd"),
                  gcard("build:made", merged=False, commit="abc1234567"), gcard("build:slow", state="started", idle_s=3600, run="wf_b"),
                  dict(gcard("build:gone", state="started", idle_s=600, run="wf_c"), session_ended=True)]
        timeline = [{"kind": "agent-finished", "ts": collect.parse_time("2026-12-04T02:00:00Z"),
                     "agent": {"label": "build:made", "slug": "made", "unshipped": True, "commit": "abc1234567"}}]
        trees = [{"path": "/x/reclaimer-w9", "branch": "parked", "ahead": 0, "dirty_files": 2}]
        for number in (1, 2):  # two lanes at work on the same file: the overlap
            agents.append(dict(gcard("build:two%d" % number, state="started", idle_s=10, run="wf_%d" % (20 + number)), worktree="reclaimer-w%d" % number,
                               reader=False, branch="two%d" % number))
            trees.append({"path": "/x/reclaimer-w%d" % number, "branch": "two%d" % number, "ahead": 1, "dirty_files": 1, "files": ["x/A.java"]})
        snap = gsnap(agents, timeline=timeline, worktrees=trees, holder={"pid": 1, "held_for": "2h", "folder": "~/x", "command": "tools/verify.sh"},
                     last_ci={"time": "2026-12-03T21:00:00Z", "sha": "b17d6417bc", "result": "failed", "failing": ["X"]},
                     ci_due="Full CI: overdue: 12 of 10 game-code merges.")
        snap["sources"] = {"queue": {"ok": False, "label": "the heavy queue", "error": "boom"}}
        snap["pipeline"]["plans"] = [{"name": "p", "landed": 0, "total": 1, "prs": [{"slug": "next-one", "title": "Next one", "depends_on": [],
                                     "files": ["x/A.java"], "stages": {"landed": False}}]}]
        glance = glance_of(snap)
        hows = [(item["kind"], item["how"]) for item in glance["needs_you"]]
        self.assertEqual(hows, [("ci", "failed"), ("ci_due", "heads_up"), ("lock", "stalled"), ("silent", "stalled"), ("ended", "heads_up"),
                                ("failed", "failed"), ("unreadable", "unread"), ("unshipped", "heads_up"), ("worktree", "heads_up"), ("overlap", "heads_up"),
                                ("plan_overlap", "heads_up"), ("source", "unread")])
        self.assertEqual(set(collect.glance.HOW), {kind for kind, _ in hows}, "every kind in HOW is one the snapshot can raise")
        self.assertTrue(set(collect.glance.HOW.values()) <= set(collect.glance.HOWS))
        texts = {item["kind"]: item["text"] for item in glance["needs_you"]}
        self.assertEqual(texts["silent"], "The build agent of slow has been quiet for 60 min while still marked working; it may be stalled.")
        self.assertEqual(texts["unreadable"], "The build agent of odd left a record Mission Control could not read: TypeError: odd")
        self.assertEqual([item["target"] for item in glance["needs_you"] if item["kind"] == "silent"], [{"lane": "run:wf_b", "slug": "slow"}])
        with self.assertRaises(KeyError):
            collect.glance.need_item("mystery", "a kind with no how", {"box": "now"})

    def test_the_12h_maybe_stalled_count_is_the_stalled_items(self):
        idle_lock = {"pid": 7, "held_for": "5m", "folder": "~/x", "command": ""}
        for agents, holder in (([], None), ([gcard("build:slow", state="started", idle_s=3600)], None),
                               ([gcard("build:a", state="started", idle_s=3600), gcard("build:b", state="started", idle_s=1900)], idle_lock),
                               ([gcard("build:busy", state="started", idle_s=60)], {"pid": 1, "held_for": "2h", "folder": "~/x", "command": "tools/verify.sh"})):
            glance = glance_of(gsnap(agents, holder=holder))
            stalled = [item for item in glance["needs_you"] if item["how"] == "stalled"]
            self.assertEqual(glance["last_12h"]["stalled"], len(stalled), [item["text"] for item in stalled])
        self.assertEqual(glance_of(gsnap([gcard("build:a", state="started", idle_s=3600)], holder=idle_lock))["last_12h"]["stalled"], 2,
                         "an idle lock counts as maybe stalled too")

    GUESS = "        guess: ends about 10:42 (in 3m10s), runs about 6m00s (guess from 12 runs of 'verify.sh')"

    def lock_items(self, held_for, lines=(), command="tools/verify.sh"):
        holder = {"pid": 5, "held_for": held_for, "folder": "~/x", "command": command}
        return [item for item in glance_of(gsnap([], holder=holder, lines=lines))["needs_you"] if item["kind"] == "lock"]

    def test_the_usual_run_is_read_from_heavy_shs_guess_line(self):
        self.assertEqual(collect.glance.usual_run({"lines": [self.GUESS]}), {"seconds": 360, "runs": 12, "kind": "verify.sh"})
        self.assertEqual(collect.glance.usual_run({"lines": ["        guess: ends about 10:42, runs about 1h02m (guess from 1 run of 'ci-local.sh')"]}),
                         {"seconds": 3720, "runs": 1, "kind": "ci-local.sh"})
        self.assertIsNone(collect.glance.usual_run({"lines": ["        guess: no past runs of 'x', so no guess when it ends"]}))
        self.assertIsNone(collect.glance.usual_run({}))

    def test_a_job_far_past_its_usual_time_is_stuck_before_the_fixed_limit(self):
        lines = [self.GUESS]
        self.assertEqual(self.lock_items("12m00s", lines), [], "twice the usual is not far past it")
        self.assertEqual(self.lock_items("20m00s", lines), [], "3 times is 18 minutes, and the slack makes it 21")
        found = self.lock_items("25m00s", lines)
        self.assertEqual(len(found), 1)
        self.assertIn("a verify for 25 min; that kind of job usually takes about 6 min; it may be stuck", found[0]["text"])
        self.assertEqual(found[0]["target"], {"box": "now"})
        self.assertEqual(glance_of(gsnap([], holder={"pid": 5, "held_for": "25m00s", "folder": "~/x", "command": "tools/verify.sh"},
                                         lines=lines))["last_12h"]["stalled"], 1)

    def test_a_usual_run_from_fewer_than_three_runs_is_not_trusted(self):
        thin = ["        guess: ends about 10:42, runs about 1m00s (guess from 2 runs of 'verify.sh')"]
        self.assertEqual(self.lock_items("40m00s", thin), [])
        self.assertEqual(len(self.lock_items("1h20m", thin)), 1, "the fixed 75-minute limit still holds")
        self.assertEqual(self.lock_items("40m00s"), [], "no guess line, no usual time")

    def test_a_lock_held_with_nothing_running_needs_a_look(self):
        for lines in ([], ["lock:   HELD (/tmp/x.lock) by pid 12, a process this shell cannot see"]):
            queue = collect.parse_queue("\n".join(lines))
            queue["lines"] = lines
            snap = gsnap([], lines=lines)
            snap["queue"] = dict(queue, holder={"pid": 12, "held_for": None, "folder": None, "command": None})
            found = [item for item in glance_of(snap)["needs_you"] if item["kind"] == "lock"]
            self.assertEqual(len(found), 1)
            self.assertIn("held (pid 12) but no job it can name is running", found[0]["text"])
            self.assertEqual(found[0]["target"], {"box": "now"})
        self.assertEqual(self.lock_items("3m00s"), [], "a lock held by a job it can name is not idle")

    NOW = collect.parse_time("2026-12-04T03:00:00Z")

    def tree(self, name, branch="b", ahead=2, dirty=0, hours=1.0):
        return {"path": "/p/" + name, "branch": branch, "head": "abc", "ahead": ahead, "dirty_files": dirty,
                "last_commit_ts": int(self.NOW - hours * 3600)}

    def tree_items(self, trees, agents=()):
        found = glance_of(gsnap(list(agents), worktrees=trees))["needs_you"]
        return [item for item in found if item["kind"] == "worktree"]

    def test_a_worktree_with_recent_commits_not_on_main_needs_a_look(self):
        found = self.tree_items([self.tree("reclaimer-w3", "mission-x", ahead=1)])
        self.assertEqual(len(found), 1)
        self.assertEqual(found[0]["text"], "One worktree holds work that is not on main: reclaimer-w3 (mission-x, 1 commit ahead).")
        self.assertEqual(found[0]["target"], {"box": "branches"})

    def test_changed_files_count_whatever_the_age_and_an_old_parked_branch_does_not(self):
        self.assertEqual(self.tree_items([self.tree("reclaimer-w65", ahead=6, hours=24 * 5)]), [])
        found = self.tree_items([self.tree("reclaimer-w8", ahead=0, dirty=3, hours=24 * 5)])
        self.assertIn("reclaimer-w8 (b, 3 changed files)", found[0]["text"])
        self.assertEqual(self.tree_items([self.tree("reclaimer-w9", ahead=0, dirty=0)]), [])

    def test_a_worktree_an_agent_works_in_is_not_news(self):
        working = gcard("build:x", state="started")
        working["worktree"] = "reclaimer-w3"
        self.assertEqual(self.tree_items([self.tree("reclaimer-w3")], [working]), [])
        on_branch = gcard("build:y", state="started")
        on_branch["branch"] = "mission-y"
        self.assertEqual(self.tree_items([self.tree("reclaimer-w4", "mission-y")], [on_branch]), [])
        done = gcard("build:z")
        done["worktree"] = "reclaimer-w5"
        self.assertEqual(len(self.tree_items([self.tree("reclaimer-w5")], [done])), 1, "a finished agent's worktree still holds the work")

    def test_many_worktrees_are_one_item_naming_three(self):
        found = self.tree_items([self.tree("reclaimer-w%d" % n, "b%d" % n) for n in range(1, 6)])
        self.assertEqual(len(found), 1)
        self.assertTrue(found[0]["text"].startswith("5 worktrees hold work that is not on main: reclaimer-w1 (b1"))
        self.assertTrue(found[0]["text"].endswith("and 2 more."))
        self.assertNotIn("reclaimer-w4", found[0]["text"])

    def test_the_worktree_list_carries_the_time_of_its_newest_commit(self):
        with tempfile.TemporaryDirectory() as tmp:
            repo = os.path.join(tmp, "r")
            env = dict(os.environ, GIT_AUTHOR_NAME="t", GIT_AUTHOR_EMAIL="t@t", GIT_COMMITTER_NAME="t", GIT_COMMITTER_EMAIL="t@t",
                       GIT_AUTHOR_DATE="2026-12-04T01:00:00Z", GIT_COMMITTER_DATE="2026-12-04T01:00:00Z")
            def run(*args, **kw):
                subprocess.run(["git", "-C", repo, *args], check=True, capture_output=True, env=dict(env, **kw))
            os.makedirs(repo)
            run("init", "-q", "-b", "main")
            run("commit", "-q", "--allow-empty", "-m", "base")
            run("update-ref", "refs/remotes/origin/main", "HEAD")
            run("checkout", "-q", "-b", "work")
            run("commit", "-q", "--allow-empty", "-m", "ahead", GIT_COMMITTER_DATE="2026-12-04T02:00:00Z")
            trees = collect.collect_worktrees(repo)
        self.assertEqual([(t["branch"], t["ahead"]) for t in trees], [("work", 1)])
        self.assertEqual(trees[0]["last_commit_ts"], collect.parse_time("2026-12-04T02:00:00Z"))

    def test_each_needs_you_item_carries_a_target_the_page_can_jump_to(self):
        failed = gcard("build[sonnet-high]:broke", state="failed", error="agent crashed", run="wf_9", workflow="lane-9")
        made = gcard("build:made", merged=False, commit="abc1234567", run="wf_8", workflow="lane-8")
        timeline = [{"kind": "agent-finished", "ts": collect.parse_time("2026-12-04T02:00:00Z"),
                     "agent": {"label": "build:made", "slug": "made", "unshipped": True, "commit": "abc1234567"}},
                    {"kind": "agent-finished", "ts": collect.parse_time("2026-12-04T02:00:00Z"),
                     "agent": {"label": "build:gone", "slug": "gone", "unshipped": True, "commit": "def1234567"}}]
        holder = {"pid": 1, "held_for": "1h40m", "folder": "~/x", "command": "tools/verify.sh"}
        glance = glance_of(gsnap([failed, made], timeline=timeline, holder=holder,
                                 last_ci={"time": "2026-12-03T21:00:00Z", "sha": "b17d6417bc", "result": "failed", "failing": ["X"]},
                                 ci_due="Full CI: overdue: 12 of 10 game-code merges."))
        targets = [(item["kind"], item["target"]) for item in glance["needs_you"]]
        self.assertEqual(targets, [("ci", {"box": "health"}), ("ci_due", {"box": "health"}), ("lock", {"box": "now"}),
                                   ("failed", {"lane": "run:wf_9", "slug": "broke"}), ("unshipped", {"lane": "run:wf_8", "slug": "made"}),
                                   ("unshipped", {"box": "timeline"})])
        keys = {lane["key"]: [line["slug"] for line in lane["prs"]] for lane in glance["lanes"]}
        for _, target in targets:
            if "lane" in target:
                self.assertIn(target["slug"], keys[target["lane"]], "the target names a lane and a PR line the page draws")

    def redone_case(self, failed, later, state="failed", **options):
        """The glance of a failed card and a card that ended 30 minutes after it (or `options["ended"]`)."""
        first = gcard(failed, state=state, error="context exhausted", run="wf_old")
        second = gcard(later, run="wf_new", workflow="lane-b", ended=options.get("ended", "2026-12-04T02:30:00Z"),
                       state=options.get("later_state", "finished"))
        snap = gsnap([first, second], timeline=[])
        return first, second, snap, glance_of(snap)

    def failed_needs(self, glance):
        return [item for item in glance["needs_you"] if item["kind"] == "failed"]

    def test_a_failed_agent_whose_step_was_redone_and_finished_stops_asking_but_stays_in_history(self):
        # The same step is the label's kind and slug, the tier tag ignored, in another run (mission-failed-redone, owner 2026-12-04).
        first, second, snap, glance = self.redone_case("read[sonnet-high]:r3-items", "read[opus-medium]:r3-items")
        self.assertEqual(self.failed_needs(glance), [])
        self.assertEqual(snap["agents"][0]["redone_by"], second["id"])
        self.assertNotIn("redone_by", snap["agents"][1])
        self.assertEqual(glance["last_12h"]["failed"], 1, "the failure is still counted")
        events = collect.agent_events(snap["agents"])
        report = collect.overnight_report({"generated": "2026-12-04T03:00:00Z", "hours": 24.0, "timeline": sorted(events, key=lambda e: -e["ts"])}, "12h")
        self.assertEqual([row["label"] for row in report["failed"]], ["read[sonnet-high]:r3-items"], "the overnight report keeps it")

    def test_a_finish_that_ended_before_the_failure_does_not_clear_it(self):
        first, second, snap, glance = self.redone_case("build[sonnet-high]:x", "build[opus-high]:x", ended="2026-12-04T01:30:00Z")
        self.assertEqual(len(self.failed_needs(glance)), 1)
        self.assertNotIn("redone_by", snap["agents"][0])

    def test_another_kind_or_slug_or_a_card_still_running_does_not_clear_a_failure(self):
        for later, state in (("check:x", "finished"), ("build:y", "finished"), ("build[opus-high]:x", "started")):
            with self.subTest(later=later, state=state):
                first, second, snap, glance = self.redone_case("build[sonnet-high]:x", later, later_state=state)
                self.assertEqual(len(self.failed_needs(glance)), 1)
                self.assertNotIn("redone_by", snap["agents"][0])

    def test_a_second_failure_does_not_clear_the_first(self):
        first, second, snap, glance = self.redone_case("build:x", "build[opus-high]:x", later_state="failed")
        self.assertEqual(len(self.failed_needs(glance)), 2)

    def test_a_redone_unreadable_card_still_asks(self):
        first, second, snap, glance = self.redone_case("build[sonnet-high]:x", "build[opus-high]:x", state="unreadable")
        self.assertEqual([item["kind"] for item in glance["needs_you"]], ["unreadable"])
        self.assertNotIn("redone_by", snap["agents"][0])

    def test_an_ended_agent_whose_step_was_redone_and_finished_stops_asking(self):
        # An agent whose session ended without a result is redone like a failed one (mission-failed-redone-fix, review of 2026-12-04).
        gone = dict(gcard("build[sonnet-high]:sections", state="started", idle_s=600, run="wf_old", ended="2026-12-04T01:30:00Z"), session_ended=True)
        later = gcard("build[opus-high]:sections", run="wf_new", workflow="lane-b", ended="2026-12-04T02:30:00Z")
        snap = gsnap([gone, later], timeline=[])
        glance = glance_of(snap)
        self.assertEqual([item["kind"] for item in glance["needs_you"]], [])
        self.assertEqual(snap["agents"][0]["redone_by"], later["id"])
        old = next(lane for lane in glance["lanes"] if lane["key"] == "run:wf_old")
        self.assertFalse(old["running"], "an ended agent that was redone is not still at work")
        self.assertEqual([stage["state"] for stage in old["prs"][0]["stages"]], ["redone"])
        alone = dict(gcard("build[sonnet-high]:other", state="started", idle_s=600, run="wf_old"), session_ended=True)
        self.assertEqual([item["kind"] for item in glance_of(gsnap([alone, later], timeline=[]))["needs_you"]], ["ended"], "no redo, still asks")

    def ended_card(self, label, run="wf_old", **more):
        """A started card whose session ended without a result, quiet for 10 minutes."""
        return dict(gcard(label, state="started", idle_s=600, run=run, ended="2026-12-04T01:30:00Z"), session_ended=True, **more)

    def test_an_ended_agent_that_was_not_redone_is_neither_running_on_its_pr_line_nor_busy_in_its_lane(self):
        # mission-ended-not-running: the strip said "ended without a result" while the PR line said "... build" and the lane was busy.
        gone = self.ended_card("build[sonnet-high]:half")
        glance = glance_of(gsnap([gone], timeline=[]))
        lane = glance["lanes"][0]
        self.assertEqual([stage["state"] for stage in lane["prs"][0]["stages"]], ["ended"], "its own stage state, not running and not redone")
        self.assertEqual((lane["running"], lane["prs"][0]["running"], lane["prs"][0]["now"]), (False, False, None))
        self.assertEqual(glance["right_now"]["lanes"], [], "nothing is at work")
        self.assertEqual([item["kind"] for item in glance["needs_you"]], ["ended"], "the strip still asks")
        live = dict(gcard("build[sonnet-high]:other", state="started", run="wf_old"))
        busy = glance_of(gsnap([gone, live], timeline=[]))["lanes"][0]
        self.assertEqual((busy["running"], [line["running"] for line in sorted(busy["prs"], key=lambda l: l["slug"])]), (True, [False, True]),
                         "a live agent in the same lane still makes it busy, and only its own line")

    def test_an_agent_flagged_ended_but_quiet_for_less_than_quiet_s_stays_running_everywhere(self):
        # mission-ended-not-running-fix: is_working dropped a session_ended card at once while the Needs strip waited quiet_s, so a wrongly
        # flagged live agent (or one in its first seconds after a real end) was a grey tick that nothing asked about. One gate now: has_ended.
        tree = {"path": "/p/reclaimer-w4", "branch": "half", "head": "a", "ahead": 1, "dirty_files": 2, "last_commit_ts": int(NOW - 600),
                "files": ["tools/x.py"], "files_more": 0}
        fresh = dict(self.ended_card("build[sonnet-high]:half"), idle_s=30, worktree="reclaimer-w4", reader=False, branch="half")
        snap = gsnap([fresh], timeline=[], worktrees=[tree])
        glance = glance_of(snap)
        lane = glance["lanes"][0]
        self.assertEqual([stage["state"] for stage in lane["prs"][0]["stages"]], ["running"])
        self.assertEqual((lane["running"], lane["prs"][0]["running"]), (True, True))
        self.assertEqual([item["kind"] for item in glance["needs_you"]], [], "no ended item and no unshipped-worktree alert yet")
        self.assertEqual(len(collect.glance.tree_agents(tree, [fresh])), 1)
        self.assertNotIn("ended_no_result", snap["agents"][0])
        redo = gcard("build[opus-high]:half", run="wf_new", workflow="lane-b", ended="2026-12-04T02:30:00Z")
        redo_snap = gsnap([fresh, redo], timeline=[])
        glance_of(redo_snap)
        self.assertNotIn("redone_by", redo_snap["agents"][0], "not yet ended, so not redone either: its tick stays running")
        later = dict(fresh, idle_s=collect.glance.DEFAULTS["quiet_s"])
        snap = gsnap([later], timeline=[], worktrees=[tree])
        glance = glance_of(snap)
        self.assertEqual([stage["state"] for stage in glance["lanes"][0]["prs"][0]["stages"]], ["ended"], "once quiet for quiet_s it ends")
        self.assertIn("ended", [item["kind"] for item in glance["needs_you"]])
        self.assertTrue(snap["agents"][0]["ended_no_result"], "the page's Details read this")

    def test_an_agent_in_a_known_wait_never_counts_as_ended_unless_its_call_is_overdue(self):
        # mission-ended-known-wait: has_ended ignored card["wait"], so a live agent polling tools/heavy.sh --wait for longer than quiet_s,
        # with a wrong session_ended flag, got an "ended without a result" item and an "ended" tick, as silent_reason already exempts waits.
        tree = {"path": "/p/reclaimer-w4", "branch": "half", "head": "a", "ahead": 1, "dirty_files": 2, "last_commit_ts": int(NOW - 600),
                "files": ["tools/x.py"], "files_more": 0}
        waiting = dict(self.ended_card("build[sonnet-high]:half"), idle_s=600, worktree="reclaimer-w4", reader=False, branch="half",
                       wait="the heavy queue", pending_tool={"tool": "Bash", "arg": "tools/heavy.sh --wait LOG 240", "timeout_s": 300, "age_s": 200})
        snap = gsnap([waiting], timeline=[], worktrees=[tree])
        glance = glance_of(snap)
        lane = glance["lanes"][0]
        self.assertEqual([stage["state"] for stage in lane["prs"][0]["stages"]], ["running"], "not an ended tick")
        self.assertEqual((lane["running"], lane["prs"][0]["running"]), (True, True), "still running on its lane")
        self.assertNotIn("ended", [item["kind"] for item in glance["needs_you"]], "no false ended item")
        self.assertNotIn("ended_no_result", snap["agents"][0])
        self.assertEqual(len(collect.glance.tree_agents(tree, [waiting])), 1)
        overdue = dict(waiting, pending_tool=dict(waiting["pending_tool"], age_s=300 + collect.glance.SILENT_GRACE_S + 1))
        snap = gsnap([overdue], timeline=[], worktrees=[tree])
        glance = glance_of(snap)
        self.assertEqual([stage["state"] for stage in glance["lanes"][0]["prs"][0]["stages"]], ["ended"], "a call out past its timeout is over")
        self.assertIn("ended", [item["kind"] for item in glance["needs_you"]])

    def test_a_dead_session_in_a_wait_whose_call_names_no_timeout_still_ends(self):
        # mission-ended-known-wait-fix: a pending call with no timeout was never overdue, so a card whose session really died mid-wait
        # stayed running for the whole transcript window. A Bash call is held to BASH_CEILING_S; a helper call that names none cannot vouch.
        quiet = 5 * 3600
        bash = dict(self.ended_card("build[sonnet-high]:half"), idle_s=quiet, wait="a command that waits its turn",
                    pending_tool={"tool": "Bash", "arg": "tools/light.sh python3 tools/test_x.py", "timeout_s": None, "age_s": quiet,
                                  "wait": "a command that waits its turn"})
        helper = dict(bash, wait="a helper", pending_tool={"tool": "Agent", "arg": "a helper", "timeout_s": None, "age_s": quiet, "wait": "a helper"})
        for card in (bash, helper):
            snap = gsnap([card], timeline=[])
            glance = glance_of(snap)
            self.assertEqual([stage["state"] for stage in glance["lanes"][0]["prs"][0]["stages"]], ["ended"], card["pending_tool"]["tool"])
            self.assertFalse(glance["lanes"][0]["running"])
            self.assertIn("ended", [item["kind"] for item in glance["needs_you"]])
            self.assertTrue(snap["agents"][0]["ended_no_result"])
        young = dict(bash, idle_s=300, pending_tool=dict(bash["pending_tool"], age_s=300))
        self.assertFalse(collect.glance.has_ended(young), "a Bash wait inside the tool's ceiling still holds")

    def test_a_dead_card_with_no_call_of_its_own_ends_though_its_worktree_holds_the_queue(self):
        # mission-ended-known-wait-fix: fill_waits stamps "the heavy queue" on any started card in the queue's worktree, so a dead agent
        # came back as running whenever a newer job in the same worktree held or waited for the heavy lock.
        dead = dict(self.ended_card("build[sonnet-high]:half"), idle_s=5 * 3600, worktree="reclaimer-w4", pending_tool=None, wait=None)
        collect.fill_waits([dead], {"holder": {"folder": "/home/void/Projects/reclaimer-w4"}, "waiters": []})
        self.assertEqual(dead["wait"], "the heavy queue", "the folder-level wait is still stamped (silent_reason reads it)")
        snap = gsnap([dead], timeline=[])
        glance = glance_of(snap)
        self.assertEqual([stage["state"] for stage in glance["lanes"][0]["prs"][0]["stages"]], ["ended"])
        self.assertIn("ended", [item["kind"] for item in glance["needs_you"]])
        self.assertTrue(snap["agents"][0]["ended_no_result"])

    def test_a_dead_attempt_in_a_timeoutless_wait_is_redone_by_a_finished_redo(self):
        # mission-ended-known-wait-fix: redone_map counts only failed or ended cards, so a dead attempt held "not ended" by a wait with no
        # timeout stayed running beside its finished redo.
        gone = dict(self.ended_card("build[sonnet-high]:half"), idle_s=6 * 3600, wait="a command that waits its turn",
                    pending_tool={"tool": "Bash", "arg": "tools/heavy.sh --wait LOG", "timeout_s": None, "age_s": 6 * 3600,
                                  "wait": "a command that waits its turn"})
        redo = gcard("build[opus-high]:half", run="wf_new", workflow="lane-b", ended="2026-12-04T02:30:00Z")
        snap = gsnap([gone, redo], timeline=[])
        glance = glance_of(snap)
        self.assertEqual(snap["agents"][0].get("redone_by"), redo["id"])
        old = next(lane for lane in glance["lanes"] if lane["key"] == "run:wf_old")
        self.assertEqual([stage["state"] for stage in old["prs"][0]["stages"]], ["redone"])

    def test_an_ended_agent_does_not_make_a_worktree_look_worked_in(self):
        tree = {"path": "/p/reclaimer-w4", "branch": "half", "head": "a", "ahead": 1, "dirty_files": 2, "last_commit_ts": int(NOW - 600),
                "files": ["tools/x.py"], "files_more": 0}
        gone = dict(self.ended_card("build[sonnet-high]:half"), worktree="reclaimer-w4", reader=False, branch="half")
        self.assertEqual(collect.glance.tree_agents(tree, [gone]), [])
        self.assertEqual([item["name"] for item in collect.glance.unshipped_worktrees([tree], [gone], NOW)], ["reclaimer-w4"],
                         "the unshipped-worktree alert is not hidden by a dead agent")
        found = [item for item in glance_of(gsnap([gone], worktrees=[tree]))["needs_you"] if item["kind"] == "worktree"]
        self.assertEqual(len(found), 1)
        self.assertEqual(collect.glance.live_work([tree], [gone], [], {}, NOW)[0]["agents"], [])
        live = dict(gone, session_ended=False, state="started")
        self.assertEqual(len(collect.glance.tree_agents(tree, [live])), 1, "a live agent in the tree still counts")

    def test_the_ended_and_failed_items_read_redone_by_from_the_card_and_do_not_work_it_out_again(self):
        # glance() sets redone_by on every card copy (the one home of the rule); the two items only read it.
        gone = dict(self.ended_card("build[sonnet-high]:half"), redone_by="build[opus-high]:half@wf_new")
        lanes = collect.glance.build_lanes([gone], {})
        self.assertEqual(collect.glance.ended_items(lanes, [gone]), [], "marked redone: asks nothing, with no later card to find")
        unmarked = dict(gone)
        del unmarked["redone_by"]
        later = gcard("build[opus-high]:half", run="wf_new", ended="2026-12-04T02:30:00Z")
        self.assertEqual(len(collect.glance.ended_items(lanes, [unmarked, later])), 1, "the card's own mark decides, not a second search")
        failed = dict(gcard("build[sonnet-high]:half", state="failed", error="crashed", ended="2026-12-04T01:30:00Z"),
                      _ended_ts=collect.parse_time("2026-12-04T01:30:00Z"), redone_by="x")
        lanes = collect.glance.build_lanes([failed], {})
        ci = {"passed": True, "due": None, "failing": []}
        lock = collect.glance.lock_state(None, collect.glance.DEFAULTS)
        asked = lambda card: [item["kind"] for item in collect.glance.needs_you(lanes, [card], [], ci, lock, NOW)]
        self.assertEqual(asked(failed), [], "marked redone: no ask")
        self.assertEqual(asked(dict(failed, redone_by=None)), ["failed"])

    def test_two_plain_labels_in_unrelated_workflows_are_not_one_step(self):
        # "critic" with no colon is a generic name: a later finished "critic" elsewhere did not redo it.
        first, second, snap, glance = self.redone_case("critic", "critic")
        self.assertEqual(len(self.failed_needs(glance)), 1)
        self.assertNotIn("redone_by", snap["agents"][0])

    def test_a_redone_failure_draws_no_red_on_its_pr_line_or_lane(self):
        first, second, snap, glance = self.redone_case("read[sonnet-high]:r3-items", "read[opus-medium]:r3-items")
        old = next(lane for lane in glance["lanes"] if lane["key"] == "run:wf_old")
        self.assertEqual([stage["state"] for stage in old["prs"][0]["stages"]], ["redone"])
        self.assertEqual((old["failed"], old["prs"][0]["failed"]), (0, False))
        first, second, snap, glance = self.redone_case("read[sonnet-high]:r3-items", "check:r3-items")
        old = next(lane for lane in glance["lanes"] if lane["key"] == "run:wf_old")
        self.assertEqual(([stage["state"] for stage in old["prs"][0]["stages"]], old["failed"]), (["failed"], 1), "not redone: still red")

    def test_needs_you_leaves_out_what_landed_what_its_lane_still_works_on_and_routine_states(self):
        landed_later = gcard("build:fixed", state="failed", error="x")
        relanded = gcard("land:fixed", merged=True, mergeHash="abc")
        handed = gcard("build:handed", merged=False, commit="abc1234567", run="wf_live")
        checker = gcard("check:handed", state="started", run="wf_live")
        old = gcard("build:ancient", state="failed", error="x", ended="2026-12-03T10:00:00Z")
        timeline = [{"kind": "agent-finished", "ts": collect.parse_time("2026-12-04T02:00:00Z"),
                     "agent": {"label": "build:handed", "slug": "handed", "unshipped": True, "commit": "abc1234567"}}]
        holder = {"pid": 1, "held_for": "20m05s", "folder": "~/x", "command": "tools/verify.sh"}
        glance = glance_of(gsnap([landed_later, relanded, handed, checker, old], timeline=timeline, holder=holder,
                                 ci_due="Full CI: due now: 10 of 10 game-code merges."))
        self.assertEqual(glance["needs_you"], [])
        self.assertIn("busy: a verify", glance["right_now"]["lock"])
        self.assertEqual(glance["health"]["ci"]["text_due"], "due now")

    def test_routine_notes_are_out_of_the_problem_count(self):
        agents = [gcard("build:open", merged=False, commit="abc1234", problems=[
            "Not shipped, as asked: an Opus check reads it first.", "The page was not seen in a real browser.",
            "ship.sh reports that the full CI is due now (10 of 10 game-code merges).",
            "ship.sh warned that folding the 56 notes would leave Decisions pending 50,860 characters over its 45,000 cap.",
            "The spec named VanillaKit.kitted, which does not exist."]),
            gcard("build:shipped", merged=True, mergeHash="abc", problems=["The spec was wrong about Create's tabs.",
                                                                            "The main session should run tools/install-mods.sh now."])]
        problems = glance_of(gsnap(agents))["problems"]
        worth = [item["text"] for item in problems["items"] if not item["routine"]]
        self.assertEqual(worth, ["The spec named VanillaKit.kitted, which does not exist.",
                                 "The main session should run tools/install-mods.sh now."])
        self.assertEqual((problems["worth"], problems["routine"]), (2, 5))

    def test_a_reviewers_issue_reads_as_its_text(self):
        summary = collect.result_summary({"problems": [{"issue": "The base is too large.", "severity": "high"}]})
        self.assertEqual(summary["problems"], ["The base is too large."])
        self.assertEqual(summary["first_problem"], "The base is too large.")

    def test_health_in_words(self):
        ci = collect.glance.ci_health
        self.assertEqual(ci(None, "Full CI: not due: 2 of 10 game-code merges, no saved-data change.")["text_due"],
                         "next due after 8 more game-code merges")
        self.assertEqual(ci(None, "Full CI: due soon: a saved-data change: a run is due in 3 more game-code merges")["more"], 3)
        self.assertEqual(ci(None, "Full CI: overdue: 12 of 10")["due"], "overdue")
        self.assertEqual(ci({"result": "ok", "sha": "b17d6417bc", "time": "t"}, "")["sha"], "b17d641")
        self.assertEqual([collect.glance.held_seconds(text) for text in ("45s", "12m30s", "1h02m", "2d03h", "", None, "soon")],
                         [45, 750, 3720, 183600, None, None, None])
        self.assertEqual(collect.glance.plan_name({"file": "/a/control-panel-plan-1203/cp-plan-final.json"}), "Control panel plan")


# A Claude model id as transcripts carry it (claude-opus-5-5, claude-haiku-9); and the ones a test names to show they are not priced.
MODEL_ID = re.compile(r"\bclaude-(?:opus|sonnet|haiku|fable|mythos)-\d+(?:-\d+)?\b")
UNPRICED_ON_PURPOSE = {"claude-haiku-9", "claude-haiku-4-5", "claude-fable-5-1"}


class Limits(unittest.TestCase):
    """The alert limits from tools/mission/thresholds.json (mission-thresholds): today's numbers are the defaults, a bad key falls back."""

    def quiet_agent(self, **limits):
        agents = [gcard("build:slow", state="started", idle_s=120)]
        return collect.glance.glance(gsnap(agents), collect.parse_time, limits=limits or None)

    def test_the_file_holds_todays_numbers_and_reads_clean(self):
        raw, errors = collect.load_limits()
        self.assertEqual(errors, [])
        limits, problems = collect.glance.read_limits(raw)
        self.assertEqual((limits, problems), (collect.glance.DEFAULTS, []))
        self.assertEqual((limits["silent_agent_min"], limits["stuck_lock_min"], limits["look_hours"], limits["late_refresh_s"]), (15, 75, 12, 20))
        self.assertIn("as_of", raw)

    def test_a_lower_stuck_agent_limit_marks_an_agent_quiet_for_two_minutes(self):
        self.assertEqual(self.quiet_agent()["last_12h"]["stalled"], 0, "the default is 15 minutes")
        glance = self.quiet_agent(**dict(collect.glance.DEFAULTS, silent_agent_min=1))
        self.assertEqual(glance["last_12h"]["stalled"], 1)
        self.assertEqual((glance["limits"]["silent_agent_min"], glance["limits_errors"]), (1, []))

    def test_the_quiet_line_and_the_lock_and_the_worktree_follow_their_limits(self):
        quiet = self.quiet_agent(**dict(collect.glance.DEFAULTS, quiet_s=300))
        self.assertNotIn("quiet for", quiet["right_now"]["lanes"][0]["text"])
        self.assertIn("quiet for 2 min", self.quiet_agent()["right_now"]["lanes"][0]["text"])
        holder = {"pid": 5, "held_for": "20m00s", "folder": "~/x", "command": "tools/verify.sh"}
        stuck = lambda limits: [item["kind"] for item in collect.glance.glance(gsnap([], holder=holder), collect.parse_time, limits=limits)["needs_you"]]
        self.assertEqual(stuck(None), [])
        self.assertEqual(stuck(dict(collect.glance.DEFAULTS, stuck_lock_min=10)), ["lock"])
        tree = {"path": "/x/w3", "branch": "b", "ahead": 1, "dirty_files": 0, "last_commit_ts": collect.parse_time("2026-12-03T00:00:00Z")}
        trees = lambda limits: [item["kind"] for item in collect.glance.glance(gsnap([], worktrees=[tree]), collect.parse_time, limits=limits)["needs_you"]]
        self.assertEqual(trees(None), [], "its newest commit is 27 hours old, past the default 24")
        self.assertEqual(trees(dict(collect.glance.DEFAULTS, worktree_hours=48)), ["worktree"])

    def test_a_broken_file_gives_the_defaults_and_says_what_was_wrong(self):
        tmp = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, tmp, True)
        path = os.path.join(tmp, "thresholds.json")
        with open(path, "w", encoding="utf-8") as handle:
            handle.write("{not json")
        raw, errors = collect.load_limits(path)
        self.assertIsNone(raw)
        self.assertIn("could not be read", errors[0])
        glance = collect.glance.glance(gsnap([]), collect.parse_time, limits=raw, limits_errors=errors)
        self.assertEqual((glance["limits"], glance["limits_errors"]), (collect.glance.DEFAULTS, errors))
        self.assertEqual(collect.load_limits(os.path.join(tmp, "gone.json"))[0], None)
        odd = dict(collect.glance.DEFAULTS, silent_agent_min="ten", quiet_s=-1, usual_runs=2.5, stuck_lock_min=True, typo_key=3)
        del odd["look_hours"]
        limits, problems = collect.glance.read_limits(odd)
        self.assertEqual(limits, collect.glance.DEFAULTS)
        self.assertEqual(len(problems), 6, problems)
        for words in ("look_hours is missing", "silent_agent_min is 'ten'", "quiet_s is -1", "usual_runs is 2.5, not a positive whole number",
                      "stuck_lock_min is True", "typo_key is not a limit"):
            self.assertTrue(any(words in line for line in problems), (words, problems))
        self.assertEqual(collect.glance.read_limits([1, 2])[0], collect.glance.DEFAULTS)
        self.assertEqual(len(collect.glance.read_limits("x")[1]), 1)
        self.assertEqual(collect.glance.glance(gsnap([]), collect.parse_time, limits=[1])["limits"], collect.glance.DEFAULTS)


def call(stamp, message_id, call_id, name, arg):
    """An assistant record with one tool call that has an id (so a later result can answer it)."""
    return assistant(stamp, message_id, usage(), [{"type": "tool_use", "id": call_id, "name": name, "input": arg}])


def result(stamp, call_id):
    return {"type": "user", "timestamp": stamp, "message": {"role": "user", "content": [{"type": "tool_result", "tool_use_id": call_id, "content": "ok"}]}}


class PendingCall(unittest.TestCase):
    """The call an agent is still in: the last tool_use with no tool_result after it (mission-silent-agent)."""

    def test_a_call_with_no_result_is_pending_and_one_with_a_result_is_not(self):
        records = [call("2026-12-04T02:00:00Z", "m1", "t1", "Bash", {"command": "ls"})]
        pending = collect.summarize_transcript(records)["pending_tool"]
        self.assertEqual((pending["tool"], pending["arg"], pending["since"], pending["timeout_s"], pending["wait"]),
                         ("Bash", "ls", collect.parse_time("2026-12-04T02:00:00Z"), None, None))
        self.assertIsNone(collect.summarize_transcript(records + [result("2026-12-04T02:00:05Z", "t1")])["pending_tool"])

    def test_the_pending_call_is_the_last_one_whose_result_has_not_come(self):
        records = [call("2026-12-04T02:00:00Z", "m1", "t1", "Read", {"file_path": "/a"}), call("2026-12-04T02:00:01Z", "m2", "t2", "Bash", {"command": "ls"}),
                   result("2026-12-04T02:00:02Z", "t2")]
        self.assertEqual(collect.summarize_transcript(records)["pending_tool"]["tool"], "Read", "t1 is still out, t2 came back")

    def test_a_calls_own_timeout_is_read_in_seconds_and_a_call_that_names_none_has_none(self):
        records = [call("2026-12-04T02:00:00Z", "m1", "t1", "Bash", {"command": "sleep 1", "timeout": 300000})]
        self.assertEqual(collect.summarize_transcript(records)["pending_tool"]["timeout_s"], 300)
        records = [call("2026-12-04T02:00:00Z", "m1", "t1", "Monitor", {"command": "tail -f x"})]
        self.assertEqual(collect.summarize_transcript(records)["pending_tool"]["timeout_s"], None)

    def test_the_known_waits(self):
        wait = lambda name, arg: collect.summarize_transcript([call("2026-12-04T02:00:00Z", "m1", "t1", name, arg)])["pending_tool"]["wait"]
        for command in ("cd /x/reclaimer-w4 && tools/heavy.sh --wait /tmp/log 240", "tools/light.sh python3 tools/test_fault.py",
                        "CLAUDE_SESSION_URL=u " + "x " * 30 + "tools/ship.sh a b c", "tools/verify.sh", "python3 tools/fault.py unit x y z", "./gradlew build"):
            self.assertEqual(wait("Bash", {"command": command}), "a command that waits its turn", command)
        self.assertIsNone(wait("Bash", {"command": "git status"}))
        self.assertEqual(wait("Monitor", {"command": "tail -f x"}), "a monitor")
        self.assertEqual(wait("Agent", {"prompt": "go"}), "a helper")
        self.assertIsNone(wait("Edit", {"file_path": "/a"}))

    def test_a_structured_answer_is_never_pending(self):
        records = [call("2026-12-04T02:00:00Z", "m1", "t1", "StructuredOutput", {"merged": True})]
        self.assertIsNone(collect.summarize_transcript(records)["pending_tool"])


class SilentAgent(unittest.TestCase):
    """A working agent that has written nothing for silent_agent_min and is in no known wait is raised as silent (mission-silent-agent)."""
    setUp, agent = Edges.setUp, Edges.agent
    cards, journal = Edges.cards, Edges.journal

    def silent(self, command, minutes, timeout=None, queue=None, name="Bash"):
        """The needs_you items of one working agent whose last act, `minutes` before NOW, was a call with no result."""
        stamp = collect.iso(NOW - minutes * 60)
        arg = {"command": command}
        if timeout:
            arg["timeout"] = timeout
        self.journal({"type": "started", "agentId": "r1", "label": "build[sonnet-high]:mission-x", "phase": "Build"})
        self.agent("r1", "build[sonnet-high]:mission-x", [call(stamp, "m1", "t1", name, arg)], mtime_age=minutes * 60)
        cards = list(self.cards().values())
        collect.fill_waits(cards, queue)
        glance = collect.glance.glance(gsnap(cards), collect.parse_time)
        self.assertEqual(glance["last_12h"]["stalled"], len([item for item in glance["needs_you"] if item["kind"] == "silent"]))
        return [item for item in glance["needs_you"] if item["kind"] == "silent"]

    def test_a_command_17_minutes_old_is_silent_in_plain_words_with_the_command_behind_the_tap(self):
        items = self.silent("sleep 9999 && echo done", 17)
        self.assertEqual(len(items), 1)
        self.assertEqual(items[0]["text"], "The build agent of mission x has been quiet for 17 min while running a command; it may be stalled.")
        self.assertEqual((items[0]["how"], items[0]["detail"]), ("stalled", "sleep 9999 && echo done"))
        self.assertEqual(plain_problems(items[0]["text"], (), {"mission-x"}), [])

    def test_five_minutes_of_quiet_is_not_silent(self):
        self.assertEqual(self.silent("sleep 9999", 5), [])

    def test_the_same_wait_on_a_lock_or_a_check_is_not_silent(self):
        self.assertEqual(self.silent("tools/light.sh python3 tools/test_mission_collect.py", 17), [])
        self.assertEqual(self.silent("tools/heavy.sh --wait /tmp/ship.log 240", 17), [])
        self.assertEqual(self.silent("tail -f x", 17, name="Monitor"), [])

    def test_a_call_three_minutes_past_its_timeout_is_silent_even_in_a_wait(self):
        items = self.silent("tools/heavy.sh --wait /tmp/ship.log 240", 8, timeout=300000 - 120000)  # 3 min allowed, 8 min gone
        self.assertEqual(len(items), 1)
        self.assertEqual(items[0]["text"], "The build agent of mission x has waited 8 min on a command that should have ended after 3 min; it may be stalled.")
        self.assertEqual(plain_problems(items[0]["text"], (), {"mission-x"}), [])
        self.assertEqual(self.silent("tools/heavy.sh --wait /tmp/ship.log 240", 4, timeout=120000), [], "2 min past its 2 min allowance is not 2 min more")

    def test_a_worktree_holding_or_waiting_on_the_queue_is_not_silent(self):
        queue = {"holder": {"pid": 1, "held_for": "20m", "folder": "~/Projects/reclaimer-w4", "command": "tools/verify.sh"}, "waiters": []}
        self.assertEqual(self.silent("sleep 9999", 40, queue=queue), [])
        queue = {"holder": None, "waiters": [{"pid": 2, "asked_ago": "3m", "folder": "~/Projects/reclaimer-w4", "command": "tools/ship.sh"}]}
        self.assertEqual(self.silent("sleep 9999", 40, queue=queue), [])
        queue = {"holder": {"pid": 1, "held_for": "20m", "folder": "~/Projects/reclaimer-w9", "command": "tools/verify.sh"}, "waiters": []}
        self.assertEqual(len(self.silent("sleep 9999", 40, queue=queue)), 1, "another worktree's job is no wait of this one's")

    def test_the_limit_is_silent_agent_min(self):
        self.assertEqual(collect.glance.DEFAULTS["silent_agent_min"], 15)
        self.assertNotIn("stuck_agent_min", collect.glance.DEFAULTS)
        raw, errors = collect.load_limits()
        self.assertEqual((errors, raw["silent_agent_min"]), ([], 15))


class EndedWithoutResult(unittest.TestCase):
    """A subagent with no journal whose conversation is over reads "ended without a result" (a heads-up), never silent (mission-silent-agent)."""

    def setUp(self):
        base = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, base, True)
        self.projects = os.path.join(base, "projects", "-proj")
        self.sessions = os.path.join(base, "sessions")
        os.makedirs(self.sessions)

    def session_file(self, session_id, pid):
        with open(os.path.join(self.sessions, "%d.json" % pid), "w") as handle:
            json.dump({"pid": pid, "sessionId": session_id}, handle)

    def subagent(self, session_id, minutes=10):
        path = os.path.join(self.projects, session_id, "subagents", "agent-s1.jsonl")
        write_lines(path, [{"type": "user", "timestamp": "2026-12-04T01:00:00Z", "message": {"role": "user", "content": "Work in /home/void/Projects/reclaimer-w4. Go."}},
                           call(collect.iso(NOW - minutes * 60), "m1", "t1", "Read", {"file_path": "/a"})])
        age(path, minutes * 60)
        with open(path[:-6] + ".meta.json", "w") as handle:
            json.dump({"description": "build[sonnet-high]:mission-x", "agentType": "builder"}, handle)

    def glance_items(self):
        cards = collect.collect_agents(self.projects, NOW, 24)
        return cards, collect.glance.glance(gsnap(cards), collect.parse_time)["needs_you"]

    def test_a_subagent_of_a_dead_session_ended_without_a_result(self):
        self.session_file("alive-1", os.getpid())
        self.session_file("dead-1", 2 ** 22 + 12345)
        self.subagent("dead-1")
        cards, items = self.glance_items()
        self.assertTrue(cards[0]["session_ended"])
        self.assertEqual([(item["kind"], item["how"], item["text"]) for item in items],
                         [("ended", "heads_up", "The build agent of mission x ended without a result: the conversation that started it is over.")])
        self.assertEqual(plain_problems(items[0]["text"], (), {"mission-x"}), [])

    def test_a_subagent_of_a_running_session_is_still_working(self):
        self.session_file("alive-1", os.getpid())
        self.subagent("alive-1")
        cards, items = self.glance_items()
        self.assertFalse(cards[0]["session_ended"])
        self.assertEqual(items, [])

    def test_with_no_session_files_to_read_no_one_is_called_ended(self):
        shutil.rmtree(self.sessions)
        self.subagent("dead-1")
        self.assertIsNone(collect.read_live_sessions(self.projects))
        cards, items = self.glance_items()
        self.assertFalse(cards[0]["session_ended"])

    def workflow_agent(self, session_id, minutes=200, run="wf_r-1"):
        folder = os.path.join(self.projects, session_id, "subagents", "workflows", run)
        write_lines(os.path.join(folder, "journal.jsonl"), [{"type": "started", "agentId": "w1", "label": "build[sonnet-high]:mission-y", "phase": "x"}])
        path = os.path.join(folder, "agent-w1.jsonl")
        write_lines(path, [{"type": "user", "timestamp": "2026-12-04T00:00:00Z", "message": {"role": "user", "content": "Work in /home/void/Projects/reclaimer-w5. Go."}},
                           call(collect.iso(NOW - minutes * 60), "m1", "t1", "Read", {"file_path": "/a"})])
        age(path, minutes * 60)

    def test_a_workflow_agent_still_started_in_its_journal_but_of_a_dead_session_ended_and_is_not_silent(self):
        self.session_file("alive-1", os.getpid())
        self.session_file("dead-1", 2 ** 22 + 12345)
        self.workflow_agent("dead-1")
        cards, items = self.glance_items()
        self.assertEqual((cards[0]["state"], cards[0]["session_ended"]), ("started", True))
        self.assertEqual([(item["kind"], item["how"], item["text"]) for item in items],
                         [("ended", "heads_up", "The build agent of mission y ended without a result: the conversation that started it is over.")])

    def test_a_workflow_resumed_in_a_live_session_is_read_from_its_newest_copy_there(self):
        self.session_file("alive-1", os.getpid())
        self.session_file("dead-1", 2 ** 22 + 12345)
        self.workflow_agent("dead-1", minutes=200)
        self.workflow_agent("alive-1", minutes=5)
        cards, items = self.glance_items()
        self.assertEqual([(card["session"], card["session_ended"]) for card in cards], [("alive-1", False)])
        self.assertEqual(items, [])


class Cost(unittest.TestCase):
    """What an agent probably cost (mission-cost, 2026-12-04): token counts from the transcript times the prices in prices.json."""

    def setUp(self):
        self.cost = collect.cost
        self.prices = self.cost.load_prices()
        self.dir = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.dir, True)

    def cost_of(self, records):
        return self.cost.cost_of(self.cost.usage_of(records), self.prices)

    def test_the_prices_file_holds_the_audits_numbers_and_its_source(self):
        opus, sonnet = self.prices["models"]["opus"], self.prices["models"]["sonnet"]
        self.assertEqual([opus[key] for key in self.cost.RATES], [4, 20, 0.2, 5, 8])
        self.assertEqual([sonnet[key] for key in self.cost.RATES], [2, 10, 0.1, 2.5, 4])
        self.assertIn("token-audit-1203/proposal.md", self.prices["source"])
        self.assertEqual(self.prices["as_of"], "2026-12-03")

    def test_one_million_of_each_part_costs_the_listed_price(self):
        record = assistant("2026-12-04T02:00:00Z", "m1", {"input_tokens": 1_000_000, "output_tokens": 1_000_000,
                                                          "cache_read_input_tokens": 1_000_000, "cache_creation_input_tokens": 2_000_000,
                                                          "cache_creation": {"ephemeral_5m_input_tokens": 1_000_000,
                                                                             "ephemeral_1h_input_tokens": 1_000_000}})
        self.assertEqual(self.cost_of([record])["usd"], 4 + 20 + 0.2 + 5 + 8)
        sonnet = dict(record, message=dict(record["message"], model="claude-sonnet-5-5"))
        self.assertEqual(self.cost_of([sonnet])["usd"], (4 + 20 + 0.2 + 5 + 8) / 2)
        for model, usd in (("claude-opus-5-6", 4 + 20 + 0.2 + 5 + 8), ("claude-sonnet-5-6", (4 + 20 + 0.2 + 5 + 8) / 2)):  # same prices as 5.5
            out = self.cost_of([dict(record, message=dict(record["message"], model=model))])
            self.assertEqual((out["usd"], out["unpriced"]), (usd, []), model)

    def test_haiku_5_5_and_fable_5_2_have_their_list_prices_and_older_ones_are_not_guessed(self):
        haiku, fable = self.prices["models"]["haiku"], self.prices["models"]["fable"]
        self.assertEqual([haiku[key] for key in self.cost.RATES], [0.1, 0.5, 0.01, 0.125, 0.2])
        self.assertEqual([fable[key] for key in self.cost.RATES], [8, 40, 0.2, 10, 16])
        for rates in (haiku, fable):
            self.assertIn("claude-api skill", rates["source"])
        self.assertIn("100K", haiku["note"])
        self.assertIn("usage.speed", self.prices["note"])
        record = assistant("2026-12-04T02:00:00Z", "m1", {"input_tokens": 1_000_000, "output_tokens": 1_000_000,
                                                          "cache_read_input_tokens": 1_000_000, "cache_creation_input_tokens": 2_000_000,
                                                          "cache_creation": {"ephemeral_5m_input_tokens": 1_000_000,
                                                                             "ephemeral_1h_input_tokens": 1_000_000}})
        for model, usd in (("claude-haiku-5-5", 0.1 + 0.5 + 0.01 + 0.125 + 0.2), ("claude-fable-5-2", 8 + 40 + 0.2 + 10 + 16)):
            out = self.cost_of([dict(record, message=dict(record["message"], model=model))])
            self.assertAlmostEqual(out["usd"], usd, places=9, msg=model)
            self.assertEqual(out["unpriced"], [], model)
        for model in sorted(UNPRICED_ON_PURPOSE - {"claude-haiku-9"}):  # an older model at another price stays unpriced, not guessed
            self.assertIsNone(self.cost.family(model, self.prices), model)

    def test_every_model_id_in_the_tools_fixtures_has_a_price(self):
        tools = os.path.dirname(os.path.abspath(__file__))
        seen = {}
        for folder, dirs, files in os.walk(tools):
            dirs[:] = [d for d in dirs if d not in ("__pycache__", "node_modules", "claude-mods")]
            for name in files:
                if not name.endswith((".py", ".json", ".jsonl", ".js", ".sh", ".md")):
                    continue
                path = os.path.join(folder, name)
                with open(path, encoding="utf-8", errors="replace") as handle:
                    for model in MODEL_ID.findall(handle.read()):
                        seen.setdefault(model, os.path.relpath(path, tools))
        self.assertIn("claude-opus-5-5", seen, "the scan finds the fixtures' models")
        missing = {model: where for model, where in seen.items() if model not in UNPRICED_ON_PURPOSE and self.cost.family(model, self.prices) is None}
        self.assertEqual(missing, {}, "a model a fixture names has no price in tools/mission/prices.json")

    def test_a_write_with_no_split_is_a_five_minute_write(self):
        record = assistant("2026-12-04T02:00:00Z", "m1", usage(0, 0, 1_000_000, 0))
        self.assertEqual(self.cost_of([record])["usd"], 5)

    def test_a_split_that_falls_short_counts_the_rest_as_five_minute(self):
        record = assistant("2026-12-04T02:00:00Z", "m1", dict(usage(0, 0, 1_000_000, 0), cache_creation={
            "ephemeral_5m_input_tokens": 0, "ephemeral_1h_input_tokens": 500_000}))
        self.assertEqual(self.cost_of([record])["usd"], 0.5 * 8 + 0.5 * 5)

    def test_a_message_written_over_several_lines_counts_once(self):
        lines = [assistant("2026-12-04T02:00:0%dZ" % i, "m1", usage(2, 1000, 0, out)) for i, out in enumerate((10, 80, 50))]
        out = self.cost_of(lines + [assistant("2026-12-04T02:01:00Z", "m2", usage(1, 500, 0, 5))])
        self.assertEqual(out["output"], 85)
        self.assertEqual(out["turns"], 2)

    def test_the_largest_context_is_the_largest_turn(self):
        out = self.cost_of([assistant("2026-12-04T02:00:00Z", "m1", usage(2, 4000, 1000, 5)),
                            assistant("2026-12-04T02:01:00Z", "m2", usage(3, 9000, 500, 5)),
                            assistant("2026-12-04T02:02:00Z", "m3", usage(1, 100, 0, 5))])
        self.assertEqual(out["max_context"], 9503)

    def test_a_model_with_no_price_is_named_and_not_guessed(self):
        out = self.cost_of([assistant("2026-12-04T02:00:00Z", "m1", usage(0, 0, 0, 1_000_000), model="claude-opus-5-5"),
                            assistant("2026-12-04T02:00:01Z", "m2", usage(0, 0, 0, 1_000_000), model="claude-haiku-9")])
        self.assertEqual(out["usd"], 20)
        self.assertEqual(out["unpriced"], ["claude-haiku-9"])
        self.assertEqual(out["output"], 2_000_000)
        self.assertEqual(sorted(out["by_family"]), ["opus"])

    def test_lines_that_are_not_turns_with_usage_are_skipped(self):
        out = self.cost_of([{"type": "user", "message": {"usage": usage(0, 0, 0, 99)}},
                            assistant("2026-12-04T02:00:00Z", "m1", None),
                            assistant("2026-12-04T02:00:01Z", "m2", usage(0, 0, 0, 7), model="<synthetic>"),
                            assistant("2026-12-04T02:00:02Z", "m3", {"input_tokens": "x", "output_tokens": True}),
                            assistant("2026-12-04T02:00:03Z", "m4", usage(0, 0, 0, 3))])
        self.assertEqual((out["output"], out["turns"]), (3, 2))

    def test_a_bad_prices_file_says_what_is_wrong(self):
        path = os.path.join(self.dir, "prices.json")
        for text, word in (("not json", "prices file"), ("{}", "no \"models\""),
                           ('{"models": {"opus": {"match": ["opus"], "input": 1}}}', "output"),
                           ('{"models": {"opus": {"input": 1, "output": 1, "cache_read": 1, "cache_write_5m": 1, "cache_write_1h": 1}}}', "match")):
            with open(path, "w") as handle:
                handle.write(text)
            with self.assertRaises(ValueError) as caught:
                self.cost.load_prices(path)
            self.assertIn(word, str(caught.exception))

    def test_a_transcript_is_read_whole_and_not_read_again_until_it_changes(self):
        path = os.path.join(self.dir, "t.jsonl")
        write_lines(path, [{"type": "user", "message": {"content": "x" * 3000}}, assistant("2026-12-04T02:00:00Z", "m1", usage(0, 0, 0, 100)),
                           "not json", assistant("2026-12-04T02:00:01Z", "m2", usage(0, 0, 0, 200))])
        cache = {}
        self.assertEqual(self.cost.cost_of(self.cost.read_usage(path, cache), self.prices)["output"], 300)
        info = os.stat(path)
        with open(path, "r+b") as handle:  # same size and time, other numbers: a cached read does not notice
            data = handle.read().replace(b'"output_tokens": 200', b'"output_tokens": 900')
            handle.seek(0)
            handle.write(data)
        os.utime(path, ns=(info.st_atime_ns, info.st_mtime_ns))
        self.assertEqual(self.cost.read_usage(path, cache)["models"]["claude-opus-5-5"]["output"], 300)
        self.assertEqual(self.cost.read_usage(path, {})["models"]["claude-opus-5-5"]["output"], 1000)
        with open(path, "a") as handle:  # a longer file is read again
            handle.write(json.dumps(assistant("2026-12-04T02:00:02Z", "m3", usage(0, 0, 0, 5))) + "\n")
        self.assertEqual(self.cost.read_usage(path, cache)["models"]["claude-opus-5-5"]["output"], 100 + 900 + 5)
        self.assertEqual(self.cost.read_usage(os.path.join(self.dir, "none.jsonl"), cache)["turns"], 0)

    def test_the_caches_stay_bounded_while_files_come_and_go(self):
        """A server up for days: every refresh asks for the files of its window; the ones that fell out of it, or were deleted, are dropped."""
        usage_cache, main_cache = {}, {}
        paths = []
        for number in range(60):
            path = os.path.join(self.dir, "s%d.jsonl" % number)
            write_lines(path, [assistant("2026-12-04T02:00:00Z", "m%d" % number, usage(0, 0, 0, number + 1))])
            paths.append(path)
            window = paths[-5:]  # the five newest files are in the window
            for name in window:
                self.cost.read_usage(name, usage_cache)
            self.cost.main_usage(window, 0, cache=main_cache)
            if number and number % 7 == 0:
                os.remove(paths[number - 1])  # a file deleted while it was still in the window
            self.cost.sweep(usage_cache, main_cache)
            self.assertLessEqual(len(usage_cache), 5)
            self.assertLessEqual(len(main_cache), 5)
        self.assertEqual(sorted(usage_cache), sorted(p for p in paths[-5:] if os.path.exists(p)))
        self.assertEqual(sorted(main_cache), sorted(usage_cache))

    def test_a_file_dropped_from_the_caches_is_read_whole_when_it_comes_back(self):
        path = os.path.join(self.dir, "main.jsonl")
        write_lines(path, [assistant("2026-12-04T02:00:00Z", "m1", usage(0, 0, 0, 100))])
        cache = {}
        self.assertEqual(self.cost.main_usage([path], 0, cache=cache)["models"]["claude-opus-5-5"]["output"], 100)
        self.cost.sweep(cache)  # touched since the last sweep, so it stays, and the touched set starts over
        self.assertIn(path, cache)
        self.cost.sweep(cache)  # nothing asked for it in this round
        self.assertNotIn(path, cache)
        with open(path, "a") as handle:
            handle.write(json.dumps(assistant("2026-12-04T02:00:01Z", "m2", usage(0, 0, 0, 7))) + "\n")
        self.assertEqual(self.cost.main_usage([path], 0, cache=cache)["models"]["claude-opus-5-5"]["output"], 107)
        self.cost.sweep(cache)
        self.assertIn(path, cache)
        with open(path, "a") as handle:  # a live file that stays in the window keeps its incremental read
            handle.write(json.dumps(assistant("2026-12-04T02:00:02Z", "m3", usage(0, 0, 0, 3))) + "\n")
        offset = cache[path]["offset"]
        self.assertEqual(self.cost.main_usage([path], 0, cache=cache)["models"]["claude-opus-5-5"]["output"], 110)
        self.assertGreater(cache[path]["offset"], offset)

    def test_a_long_transcript_is_counted_beyond_the_tail_the_card_reads(self):
        path = os.path.join(self.dir, "long.jsonl")
        filler = {"type": "user", "message": {"content": "y" * 4000}}
        records = [assistant("2026-12-04T02:00:00Z", "first", usage(0, 0, 0, 1000))]
        records += [filler] * (collect.FULL_MAX // 4000 + 50)
        records += [assistant("2026-12-04T02:00:01Z", "last", usage(0, 0, 0, 10))]
        write_lines(path, records)
        self.assertGreater(os.path.getsize(path), collect.FULL_MAX)
        self.assertEqual(self.cost.cost_of(self.cost.read_usage(path, {}), self.prices)["output"], 1010)

    def test_a_lane_adds_its_agents_and_keeps_the_largest_context(self):
        one = self.cost_of([assistant("2026-12-04T02:00:00Z", "m1", usage(0, 90_000, 0, 1000))])
        two = self.cost_of([assistant("2026-12-04T02:00:00Z", "m1", usage(0, 200_000, 0, 500), model="claude-sonnet-5-5"),
                            assistant("2026-12-04T02:00:01Z", "m2", usage(0, 0, 0, 5), model="claude-haiku-9")])
        lane = self.cost.lane_cost([one, None, two])
        self.assertEqual((lane["agents"], lane["output"], lane["largest_context"]), (2, 1505, 200_000))
        self.assertEqual(lane["usd"], round(one["usd"] + two["usd"], 2))
        self.assertEqual(sorted(lane["by_family"]), ["opus", "sonnet"])
        self.assertEqual(lane["by_family"]["sonnet"]["agents"], 1)
        self.assertEqual(lane["unpriced"], ["claude-haiku-9"])
        self.assertIsNone(self.cost.lane_cost([None, None]))

    def test_the_note_says_it_is_an_estimate_with_the_prices_date(self):
        self.assertIn("estimate", self.cost.note(self.prices))
        self.assertIn("2026-12-03", self.cost.note(self.prices))
        self.assertIn("not a bill", self.cost.note(self.prices))
        self.assertIsNone(self.cost.note(None))
        self.assertIsNone(self.cost.cost_of({"models": {}}, None))


class CostOnCards(Edges):
    """The cost reaches the cards and the glance's lanes."""

    def test_a_card_has_its_cost_and_a_workflow_lane_adds_its_agents(self):
        self.script()
        self.journal({"type": "started", "agentId": "c1", "label": "build[sonnet-high]:slug-a", "phase": "Build"},
                     {"type": "started", "agentId": "c2", "label": "check[opus-high]:slug-a", "phase": "Check"})
        self.agent("c1", "build[sonnet-high]:slug-a", [assistant("2026-12-04T02:58:00Z", "m1", usage(0, 0, 0, 1_000_000), model="claude-sonnet-5-5")])
        self.agent("c2", "check[opus-high]:slug-a", [assistant("2026-12-04T02:58:00Z", "m1", usage(0, 400_000, 0, 1_000_000))])
        cards = self.cards()
        self.assertEqual(cards["c1"]["cost"]["usd"], 10)
        self.assertEqual(cards["c2"]["cost"]["usd"], 20.08)
        snap = gsnap(list(cards.values()))
        lane = glance_of(snap)["lanes"][0]
        self.assertEqual((lane["cost"]["usd"], lane["cost"]["output"], lane["cost"]["largest_context"]), (30.08, 2_000_000, 400_000))
        self.assertEqual(sorted(lane["cost"]["by_family"]), ["opus", "sonnet"])

    def test_a_snapshot_drops_the_cost_caches_of_files_outside_its_window(self):
        self.script()
        self.journal({"type": "started", "agentId": "c1", "label": "build:slug-a", "phase": "Build"})
        self.agent("c1", "build:slug-a", [assistant("2026-12-04T02:58:00Z", "m1", usage(0, 0, 0, 5))])
        old = os.path.join(self.projects, "old-session.jsonl")
        write_lines(old, [assistant("2020-01-01T00:00:00Z", "o1", usage(0, 0, 0, 1))])
        os.utime(old, (1, 1))  # a transcript far outside the 24 hours
        gone = os.path.join(self.projects, "gone.jsonl")
        collect.cost.read_usage(old)
        collect.cost.read_messages(old)
        collect.cost.sweep()  # what the reads above touched is not this snapshot's business: only its own reads keep a file
        collect.cost._CACHE[gone] = (1, 1, collect.cost.empty_usage())
        collect.cost._MAIN[gone] = {"size": 1, "mtime_ns": 1, "offset": 1, "messages": {}}
        repo = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, repo, True)
        collect.snapshot(now=NOW, hours=24, projects=self.projects, repo=repo, audit=repo, inbox=os.devnull, joblog=os.devnull)
        for cache in (collect.cost._CACHE, collect.cost._MAIN):
            self.assertNotIn(old, cache)
            self.assertNotIn(gone, cache)
        self.assertTrue(any("agent-c1" in path for path in collect.cost._CACHE), "the agent in the window stays cached")

    def test_a_snapshot_reads_the_prices_once_and_the_limits_file_it_is_given(self):
        self.script()
        self.journal({"type": "started", "agentId": "c1", "label": "build:slug-a", "phase": "Build"})
        self.agent("c1", "build:slug-a", [assistant("2026-12-04T02:58:00Z", "m1", usage(0, 0, 0, 5))])
        real, calls = collect.cost.load_prices, []

        def counted(*args):
            calls.append(args)
            return real(*args)
        repo = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, repo, True)
        limits = os.path.join(repo, "thresholds.json")
        with open(limits, "w", encoding="utf-8") as handle:
            json.dump(dict(collect.glance.DEFAULTS, silent_agent_min=7, quiet_s="soon"), handle)
        collect.cost.load_prices = counted
        try:
            snap = collect.snapshot(now=NOW, hours=24, projects=self.projects, repo=repo, audit=repo, inbox=os.devnull, joblog=os.devnull,
                                    thresholds=limits)
        finally:
            collect.cost.load_prices = real
        self.assertEqual(len(calls), 1)
        self.assertIsNotNone(snap["agents"][0]["cost"])
        self.assertIn("not a bill", snap["glance"]["cost_note"])
        self.assertEqual((snap["glance"]["limits"]["silent_agent_min"], snap["glance"]["limits"]["quiet_s"]), (7, 120))
        self.assertEqual(len(snap["glance"]["limits_errors"]), 1)
        self.assertEqual(collect.snapshot(now=NOW, hours=24, projects=self.projects, repo=repo, audit=repo, inbox=os.devnull,
                                          joblog=os.devnull)["glance"]["limits_errors"], [], "the real file reads clean")

    def test_a_broken_prices_file_leaves_the_cards_without_a_cost_and_everything_else_alone(self):
        self.script()
        self.journal({"type": "started", "agentId": "c1", "label": "build:slug-a", "phase": "Build"})
        self.agent("c1", "build:slug-a", [assistant("2026-12-04T02:58:00Z", "m1", usage(0, 0, 0, 5))])
        real = collect.cost.load_prices

        def broken(*args):
            raise ValueError("prices file x: broken")
        collect.cost.load_prices = broken
        try:
            cards = self.cards()
        finally:
            collect.cost.load_prices = real
        self.assertIsNone(cards["c1"]["cost"])
        self.assertEqual(cards["c1"]["state"], "started")
        self.assertIsNone(glance_of(gsnap(list(cards.values())))["lanes"][0]["cost"])


class MainSessionCost(Edges):
    """The main sessions' cost beside the agents' (n1204l-i-main-cost, 2026-12-04): the top-level session transcripts, priced the same way,
    over the same window, never counting a message twice."""

    def main(self, name, records, mtime_age=60, folder=None):
        path = os.path.join(folder or self.projects, "%s.jsonl" % name)
        write_lines(path, records)
        age(path, mtime_age)
        return path

    def main_cost(self, hours=24, projects=None):
        return collect.collect_main_cost(projects or self.projects, NOW, hours, self.cost.load_prices())

    def setUp(self):
        super().setUp()
        self.cost = collect.cost
        collect.cost._MAIN.clear()
        self.addCleanup(collect.cost._MAIN.clear)

    def test_a_main_session_is_priced_like_an_agent_and_counted_as_a_session(self):
        self.main("s1", [assistant("2026-12-04T02:00:00Z", "m1", usage(0, 400_000, 0, 1_000_000)),
                         assistant("2026-12-04T02:01:00Z", "m2", usage(0, 0, 0, 1_000_000), model="claude-sonnet-5-5")])
        out = self.main_cost()
        self.assertEqual((out["usd"], out["output"], out["sessions"]), (20.08 + 10, 2_000_000, 1))
        self.assertEqual(sorted(out["by_family"]), ["opus", "sonnet"])

    def test_an_agents_own_transcript_is_not_read_as_a_main_session(self):
        self.script()
        self.journal({"type": "started", "agentId": "c1", "label": "build:slug-a", "phase": "Build"})
        self.agent("c1", "build:slug-a", [assistant("2026-12-04T02:58:00Z", "a1", usage(0, 0, 0, 1_000_000))])
        self.assertEqual(self.main_cost()["sessions"], 0)
        self.assertEqual(self.main_cost()["usd"], 0)

    def test_a_message_the_agent_already_counted_is_left_out_of_the_main_session(self):
        self.script()
        self.journal({"type": "started", "agentId": "c1", "label": "build:slug-a", "phase": "Build"})
        self.agent("c1", "build:slug-a", [assistant("2026-12-04T02:58:00Z", "shared", usage(0, 0, 0, 1_000_000))])
        self.main("s1", [assistant("2026-12-04T02:58:00Z", "shared", usage(0, 0, 0, 1_000_000)),
                         assistant("2026-12-04T02:59:00Z", "own", usage(0, 0, 0, 500_000))])
        out = self.main_cost()
        self.assertEqual(out["output"], 500_000)
        self.assertEqual(out["usd"], 10)

    def test_a_message_id_repeated_in_one_file_or_two_counts_once_with_the_largest_figures(self):
        self.main("s1", [assistant("2026-12-04T02:00:00Z", "m1", usage(0, 0, 0, 100)), assistant("2026-12-04T02:00:01Z", "m1", usage(0, 0, 0, 900))])
        self.main("s1-resumed", [assistant("2026-12-04T02:00:00Z", "m1", usage(0, 0, 0, 900)), assistant("2026-12-04T02:05:00Z", "m2", usage(0, 0, 0, 50))])
        out = self.main_cost()
        self.assertEqual((out["output"], out["sessions"]), (950, 2))

    def test_the_same_session_in_two_project_folders_is_counted_once(self):
        other = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, other, True)
        records = [assistant("2026-12-04T02:00:00Z", "m1", usage(0, 0, 0, 700))]
        self.main("s1", records)
        self.main("s1", records, folder=other)
        self.assertEqual(self.main_cost(projects=[self.projects, other])["output"], 700)

    def test_only_the_messages_inside_the_window_count(self):
        self.main("s1", [assistant("2026-12-02T02:00:00Z", "old", usage(0, 0, 0, 1_000_000)),
                         assistant("2026-12-04T02:00:00Z", "new", usage(0, 0, 0, 10))])
        self.assertEqual(self.main_cost(hours=24)["output"], 10)
        self.assertEqual(self.main_cost(hours=100)["output"], 1_000_010)

    def test_a_session_not_touched_in_the_window_is_not_read(self):
        self.main("s1", [assistant("2026-12-04T02:00:00Z", "m1", usage(0, 0, 0, 77))], mtime_age=30 * 3600)
        self.assertEqual(self.main_cost()["sessions"], 0)

    def test_a_growing_session_is_read_from_where_it_stopped_and_a_half_written_line_waits(self):
        path = self.main("s1", [assistant("2026-12-04T02:00:00Z", "m1", usage(0, 0, 0, 100))])
        self.assertEqual(self.main_cost()["output"], 100)
        offset = collect.cost._MAIN[path]["offset"]
        half = json.dumps(assistant("2026-12-04T02:30:00Z", "m3", usage(0, 0, 0, 5)))
        with open(path, "a") as handle:
            handle.write(json.dumps(assistant("2026-12-04T02:10:00Z", "m2", usage(0, 0, 0, 20))) + "\n" + half[:30])
        age(path, 30)
        self.assertEqual(self.main_cost()["output"], 120)
        self.assertGreater(collect.cost._MAIN[path]["offset"], offset)
        with open(path, "a") as handle:
            handle.write(half[30:] + "\n")
        age(path, 20)
        self.assertEqual(self.main_cost()["output"], 125)

    def test_a_session_file_that_was_rewritten_shorter_is_read_again_from_its_start(self):
        path = self.main("s1", [assistant("2026-12-04T02:00:00Z", "m1", usage(0, 0, 0, 100)), assistant("2026-12-04T02:00:01Z", "m2", usage(0, 0, 0, 100))])
        self.assertEqual(self.main_cost()["output"], 200)
        self.main("s1", [assistant("2026-12-04T02:00:00Z", "m9", usage(0, 0, 0, 7))])
        self.assertEqual(self.main_cost()["output"], 7)

    def test_a_session_that_did_not_change_is_not_read_again(self):
        path = self.main("s1", [assistant("2026-12-04T02:00:00Z", "m1", usage(0, 0, 0, 100))])
        self.main_cost()
        real, opened = open, []

        def spy(name, *args, **kwargs):
            opened.append(name)
            return real(name, *args, **kwargs)
        collect.cost.open = spy
        try:
            self.main_cost()
        finally:
            del collect.cost.open
        self.assertNotIn(path, opened)

    def test_no_prices_means_no_main_cost(self):
        self.main("s1", [assistant("2026-12-04T02:00:00Z", "m1", usage(0, 0, 0, 100))])
        self.assertIsNone(collect.collect_main_cost(self.projects, NOW, 24, None))

    def test_the_spend_adds_agents_and_main_sessions_and_names_what_has_no_price(self):
        agents = self.cost.cost_of(self.cost.usage_of([assistant("2026-12-04T02:00:00Z", "a", usage(0, 0, 0, 1_000_000))]), self.cost.load_prices())
        agents["agents"] = 1
        main = self.cost.cost_of(self.cost.usage_of([assistant("2026-12-04T02:00:00Z", "m", usage(0, 0, 0, 1_000_000), model="claude-sonnet-5-5"),
                                                      assistant("2026-12-04T02:00:01Z", "n", usage(0, 0, 0, 5), model="claude-haiku-9")]),
                                 self.cost.load_prices())
        main["sessions"] = 2
        out = self.cost.spend(agents, main, 24)
        self.assertEqual((out["agents"]["usd"], out["main"]["usd"], out["total"]["usd"]), (20, 10, 30))
        self.assertEqual((out["total"]["output"], out["total"]["unpriced"], out["hours"]), (2_000_005, ["claude-haiku-9"], 24))
        self.assertEqual(self.cost.spend(None, None, 24), None)
        self.assertEqual(self.cost.spend(None, main, 24)["agents"], None)

    def test_the_snapshot_carries_the_spend_with_the_main_sessions_beside_the_agents(self):
        self.script()
        self.journal({"type": "started", "agentId": "c1", "label": "build:slug-a", "phase": "Build"})
        self.agent("c1", "build:slug-a", [assistant("2026-12-04T02:58:00Z", "a1", usage(0, 0, 0, 1_000_000))])
        self.main("s1", [assistant("2026-12-04T02:58:00Z", "m1", usage(0, 0, 0, 1_000_000))])
        repo = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, repo, True)
        spend = collect.snapshot(now=NOW, hours=24, projects=self.projects, repo=repo, audit=repo, inbox=os.devnull,
                                 joblog=os.devnull)["glance"]["spend"]
        self.assertEqual((spend["agents"]["usd"], spend["main"]["usd"], spend["main"]["sessions"], spend["total"]["usd"]), (20, 20, 1, 40))

    def spend(self, hours=24):
        repo = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, repo, True)
        return collect.snapshot(now=NOW, hours=hours, projects=self.projects, repo=repo, audit=repo, inbox=os.devnull,
                                joblog=os.devnull)["glance"]["spend"]

    def test_the_agents_spend_counts_every_copy_of_an_agent_each_message_once(self):
        # mission-main-cost-fix: after a main session hands off, the agent's transcript goes on in the new session's folder with only
        # the new messages; the older copy's messages are on no other line, so the Agents line counts them too (one card still).
        self.script()
        self.journal({"type": "started", "agentId": "c1", "label": "build:slug-a", "phase": "Build"})
        self.agent("c1", "build:slug-a", [assistant("2026-12-04T02:00:00Z", "early", usage(0, 0, 0, 1_000_000)),
                                          assistant("2026-12-04T02:01:00Z", "both", usage(0, 0, 0, 500_000))], mtime_age=3000)
        self.folder = os.path.join(self.projects, "sess-2", "subagents", "workflows", self.run)
        self.agent("c1", "build:slug-a", [assistant("2026-12-04T02:50:00Z", "late", usage(0, 0, 0, 500_000)),
                                          assistant("2026-12-04T02:01:00Z", "both", usage(0, 0, 0, 500_000))])
        spend = self.spend()
        self.assertEqual((spend["agents"]["usd"], spend["agents"]["agents"], spend["agents"]["output"]), (40, 1, 2_000_000))
        self.assertEqual(spend["total"]["usd"], 40)

    def test_a_card_prices_every_copy_of_its_agent_and_the_lane_adds_up_to_the_agents_line(self):
        # mission-card-all-copies: a handed-off agent has its messages spread over copies; the card, the lane and the Agents line agree.
        self.script()
        self.journal({"type": "started", "agentId": "c1", "label": "build:slug-a", "phase": "Build"})
        self.agent("c1", "build:slug-a", [assistant("2026-12-04T02:00:00Z", "early", usage(0, 0, 0, 1_000_000)),
                                          assistant("2026-12-04T02:01:00Z", "both", usage(0, 0, 0, 500_000))], mtime_age=3000)
        self.folder = os.path.join(self.projects, "sess-2", "subagents", "workflows", self.run)
        self.agent("c1", "build:slug-a", [assistant("2026-12-04T02:50:00Z", "late", usage(0, 0, 0, 500_000)),
                                          assistant("2026-12-04T02:01:00Z", "both", usage(0, 0, 0, 500_000))])
        repo = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, repo, True)
        snap = collect.snapshot(now=NOW, hours=24, projects=self.projects, repo=repo, audit=repo, inbox=os.devnull, joblog=os.devnull)
        cards = [card for card in snap["agents"] if card["id"] == "c1"]
        self.assertEqual(len(cards), 1)
        self.assertEqual((cards[0]["cost"]["usd"], cards[0]["cost"]["output"]), (40, 2_000_000))
        lanes = snap["glance"]["lanes"]
        self.assertEqual(sum(lane["cost"]["usd"] for lane in lanes if lane["cost"]), snap["glance"]["spend"]["agents"]["usd"])

    def test_a_subagent_card_prices_every_copy_too(self):
        for session, age, records in (("sess-1", 3000, [assistant("2026-12-02T02:00:00Z", "old", usage(0, 0, 0, 4_000_000)),
                                                        assistant("2026-12-04T02:00:00Z", "early", usage(0, 0, 0, 1_000_000))]),
                                      ("sess-2", 60, [assistant("2026-12-04T02:50:00Z", "late", usage(0, 0, 0, 500_000))])):
            folder = os.path.join(self.projects, session, "subagents")
            os.makedirs(folder)
            path = os.path.join(folder, "agent-a1.jsonl")
            with open(path, "w") as handle:
                handle.write("".join(json.dumps(record) + "\n" for record in records))
            os.utime(path, (NOW - age, NOW - age))
        cards = [card for card in collect.collect_agents(self.projects, NOW, 24) if card["id"] == "a1"]
        self.assertEqual(len(cards), 1)
        self.assertEqual(cards[0]["cost"]["output"], 1_500_000)

    def test_the_agents_spend_counts_only_the_messages_inside_the_window(self):
        self.script()
        self.journal({"type": "started", "agentId": "c1", "label": "build:slug-a", "phase": "Build"})
        self.agent("c1", "build:slug-a", [assistant("2026-12-02T02:00:00Z", "old", usage(0, 0, 0, 1_000_000)),
                                          assistant("2026-12-04T02:58:00Z", "new", usage(0, 0, 0, 500_000))])
        self.assertEqual(self.spend()["agents"]["output"], 500_000)
        cards = [card for card in collect.collect_agents(self.projects, NOW, 24) if card["id"] == "c1"]
        self.assertEqual(len(cards), 1)
        self.assertEqual(cards[0]["cost"]["output"], 500_000)  # the card is cut to the window too, as the Agents line is


class AgentTools(unittest.TestCase):
    """An agent's last tool calls (the detail view): found by listing the transcripts the snapshot reads, never by a path from a request."""
    setUp, agent = Edges.setUp, Edges.agent  # the fixture folder and the agent writer, without running Edges's tests again

    def calls_of(self, count):
        return [assistant("2026-12-04T02:%02d:%02dZ" % (n // 60, n % 60), "m%d" % n, usage(), [
            {"type": "tool_use", "id": "t%d" % n, "name": "Bash" if n % 2 else "Read", "input": {"command" if n % 2 else "file_path": "arg %d" % n}}])
            for n in range(count)]

    def test_it_returns_the_last_ten_calls_newest_first_with_their_time_and_argument(self):
        self.agent("a1", "Lane", self.calls_of(14))
        out = collect.agent_tools(self.projects, "a1")
        self.assertEqual(out["id"], "a1")
        self.assertEqual([call["arg"] for call in out["calls"]], ["arg %d" % n for n in range(13, 3, -1)])
        self.assertEqual(out["calls"][0]["tool"], "Bash")
        self.assertEqual(out["calls"][1]["tool"], "Read")
        self.assertEqual(out["calls"][0]["time"], "2026-12-04T02:00:13Z")
        self.assertFalse(out["partial"])

    def test_a_long_argument_is_cut_and_a_message_over_two_lines_counts_once(self):
        block = {"type": "tool_use", "id": "same", "name": "Bash", "input": {"command": "x" * 500}}
        self.agent("a1", "Lane", [assistant("2026-12-04T02:00:00Z", "m1", usage(), [block]), assistant("2026-12-04T02:00:01Z", "m1", usage(), [block])])
        calls = collect.agent_tools(self.projects, "a1")["calls"]
        self.assertEqual(len(calls), 1)
        self.assertEqual(len(calls[0]["arg"]), collect.TOOL_ARG)

    def test_an_agent_with_no_tool_calls_has_an_empty_list(self):
        self.agent("a1", "Lane", [assistant("2026-12-04T02:00:00Z", "m1", usage())])
        self.assertEqual(collect.agent_tools(self.projects, "a1")["calls"], [])

    def test_odd_lines_are_skipped(self):
        self.agent("a1", "Lane", ["not json", "[1, 2]", '"assistant"', {"type": "assistant", "message": "x"}] + self.calls_of(2))
        self.assertEqual(len(collect.agent_tools(self.projects, "a1")["calls"]), 2)

    def test_tool_calls_skips_records_that_are_not_assistant_dicts(self):
        good = assistant("2026-12-04T02:00:00Z", "m1", usage(), tool("Read", {"file_path": "/a"}))
        self.assertEqual([call["arg"] for call in collect.tool_calls(["x", None, [1], {"type": "user"}, {"type": "assistant", "message": 5}, good])], ["/a"])

    def test_a_subagent_transcript_is_found_too(self):
        path = os.path.join(self.projects, self.session, "subagents", "agent-sub1.jsonl")
        write_lines(path, self.calls_of(3))
        self.assertEqual(len(collect.agent_tools(self.projects, "sub1")["calls"]), 3)

    def test_the_newest_copy_of_a_resumed_agent_is_read(self):
        old = self.agent("a1", "Lane", self.calls_of(2), mtime_age=900)
        newer = os.path.join(self.projects, "sess-2", "subagents", "workflows", self.run, "agent-a1.jsonl")
        write_lines(newer, self.calls_of(5))
        age(newer, 10)
        self.assertEqual(len(collect.agent_tools(self.projects, "a1")["calls"]), 5)
        self.assertEqual(collect.find_agent_transcript(self.projects, "a1"), newer)
        self.assertNotEqual(old, newer)

    def test_an_unknown_id_or_one_that_is_a_path_finds_nothing(self):
        self.agent("a1", "Lane", self.calls_of(2))
        secret = os.path.join(self.projects, "secret.jsonl")
        write_lines(secret, self.calls_of(2))
        for bad in ("nope", "", None, 5, "../../secret", "..%2Fsecret", "a1/../a1", "a1\n", "/etc/passwd", "a1*", "a?", "x" * 81, "a1.jsonl"):
            self.assertIsNone(collect.find_agent_transcript(self.projects, bad), repr(bad))
            self.assertIsNone(collect.agent_tools(self.projects, bad), repr(bad))

    def test_a_transcript_over_the_tail_reads_wider_until_the_calls_are_found(self):
        filler = [assistant("2026-12-04T02:00:00Z", "f%d" % n, usage(), [{"type": "text", "text": "y" * 4000}]) for n in range(100)]
        self.agent("a1", "Lane", self.calls_of(3) + filler)  # the calls sit before the last 256 KB of text
        path = os.path.join(self.folder, "agent-a1.jsonl")
        self.assertGreater(os.path.getsize(path), collect.TAIL_BYTES)
        out = collect.agent_tools(self.projects, "a1")
        self.assertEqual(len(out["calls"]), 3)
        self.assertFalse(out["partial"])

    def test_a_huge_transcript_says_only_its_end_was_read(self):
        filler = [assistant("2026-12-04T02:00:00Z", "f%d" % n, usage(), [{"type": "text", "text": "y" * 4000}]) for n in range(100)]
        self.agent("a1", "Lane", self.calls_of(1) + filler)
        real = collect.TOOL_TAILS
        collect.TOOL_TAILS = (1000,)
        try:
            out = collect.agent_tools(self.projects, "a1", 2)
        finally:
            collect.TOOL_TAILS = real
        self.assertEqual(out["calls"], [])  # the widest tail holds no call
        self.assertTrue(out["partial"])


class DataSources(unittest.TestCase):
    """The snapshot's "sources" (mission-sources): each part says how old it is and whether it could be read; only a failure is an alert."""

    def setUp(self):
        self.tmp = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.tmp, True)

    def source_items(self, sources):
        snap = gsnap([])
        snap["sources"] = sources.as_dict()
        return [item for item in glance_of(snap)["needs_you"] if item["kind"] == "source"]

    def repo_with_origin(self):
        """A real git folder whose origin/main exists only in packed-refs (what a fresh clone has)."""
        repo = os.path.join(self.tmp, "repo")
        os.makedirs(repo)
        env = dict(os.environ, GIT_AUTHOR_NAME="t", GIT_AUTHOR_EMAIL="t@t", GIT_COMMITTER_NAME="t", GIT_COMMITTER_EMAIL="t@t")
        for args in (["init", "-q"], ["commit", "-q", "--allow-empty", "-m", "Merge x: x: a"], ["update-ref", "refs/remotes/origin/main", "HEAD"],
                     ["pack-refs", "--all"]):
            subprocess.run(["git", "-C", repo] + args, check=True, env=env, capture_output=True)
        return repo

    def test_a_failing_command_is_a_failed_source_with_its_error_and_one_alert(self):
        real = collect.run_command_checked

        def fake(args, cwd=collect.ROOT, timeout=15):
            if any("ci_due.py" in str(part) for part in args):
                return "", "it stopped with exit code 2: no such file"
            return real(args, cwd, timeout)
        collect.run_command_checked = fake
        self.addCleanup(setattr, collect, "run_command_checked", real)
        sources = collect.Sources()
        collect.collect_pipeline(self.tmp, self.tmp, sources)
        found = sources.as_dict()["ci_due"]
        self.assertEqual((found["ok"], found["error"], found["label"]), (False, "it stopped with exit code 2: no such file", "the full-check schedule"))
        clean = collect.Sources()
        clean.good("heavy_queue", "the big-job queue")
        clean.put("ci_due", found["label"], False, None, found["error"])
        items = self.source_items(clean)
        self.assertEqual(len(items), 1)
        self.assertEqual(items[0]["text"], "Mission Control could not read the full-check schedule; the reason is under Where the data comes from.")

    def test_a_real_failing_command_says_why(self):
        text, error = collect.run_command_checked([sys.executable, "-c", "import sys; sys.stderr.write('boom\\n'); sys.exit(3)"])
        self.assertEqual((text, error), ("", "it stopped with exit code 3: boom"))
        self.assertIn("could not run", collect.run_command_checked(["/no/such/command"])[1])
        self.assertEqual(collect.run_command_checked([sys.executable, "-c", "print('hi')"]), ("hi\n", None))
        self.assertEqual(collect.run_command([sys.executable, "-c", "import sys; sys.exit(1)"]), "")

    def test_a_missing_log_is_fine_and_raises_nothing(self):
        sources = collect.Sources()
        sources.file("inbox", "the posts from the other machine", os.path.join(self.tmp, "none.jsonl"))
        found = sources.as_dict()["inbox"]
        self.assertEqual((found["ok"], found["as_of"], found["error"]), (True, None, None))
        self.assertEqual(self.source_items(sources), [])
        path = os.path.join(self.tmp, "there.jsonl")
        write_lines(path, ["{}"])
        age(path, 600)
        sources.file("run_log", "the log of checks and runs", path)
        self.assertEqual(sources.as_dict()["run_log"]["as_of"], collect.iso(NOW - 600))

    def test_the_fetch_time_is_the_newer_of_fetch_head_and_the_ref(self):
        common = os.path.join(self.tmp, "common")
        write_lines(os.path.join(common, "FETCH_HEAD"), ["x"])
        write_lines(os.path.join(common, "refs", "remotes", "origin", "main"), ["abc"])
        write_lines(os.path.join(common, "packed-refs"), ["# pack"])
        age(os.path.join(common, "FETCH_HEAD"), 5 * 86400)
        age(os.path.join(common, "refs", "remotes", "origin", "main"), 3600)
        age(os.path.join(common, "packed-refs"), 9 * 86400)
        self.assertEqual(collect.fetch_time(common), NOW - 3600)
        os.remove(os.path.join(common, "refs", "remotes", "origin", "main"))
        self.assertEqual(collect.fetch_time(common), NOW - 5 * 86400)
        os.remove(os.path.join(common, "FETCH_HEAD"))
        self.assertEqual(collect.fetch_time(common), NOW - 9 * 86400, "packed-refs is the fallback")
        os.remove(os.path.join(common, "packed-refs"))
        self.assertIsNone(collect.fetch_time(common))
        self.assertIsNone(collect.fetch_time(""))

    def test_origin_main_with_packed_refs_alone_is_ok(self):
        repo = self.repo_with_origin()
        packed = os.path.join(repo, ".git", "packed-refs")
        age(packed, 7200)
        sources = collect.Sources()
        merges = collect.main_history(repo, sources)
        found = sources.as_dict()["origin_main"]
        self.assertEqual(len(merges), 1)
        self.assertEqual((found["ok"], found["as_of"], found["label"]), (True, collect.iso(NOW - 7200), "the list of merges on main"))
        broken = collect.Sources()
        collect.main_history(self.tmp, broken)
        self.assertFalse(broken.as_dict()["origin_main"]["ok"], "a folder with no git cannot give main's merges")

    def test_an_old_fetch_raises_no_alert_and_its_limit_is_in_the_file(self):
        sources = collect.Sources()
        sources.good("origin_main", "the list of merges on main", NOW - 3 * 86400)
        self.assertEqual(self.source_items(sources), [])
        raw, errors = collect.load_limits()
        self.assertEqual((errors, raw["stale_fetch_hours"]), ([], 6))

    def test_every_label_is_plain_and_the_snapshot_carries_each_source(self):
        repo = self.repo_with_origin()
        projects = os.path.join(self.tmp, "projects")
        os.makedirs(projects)
        for folder, name in (("control-panel-plan-1203", "cp"), ("vanilla-kit3-plan-1203", "vk3")):  # two slug-named plans, as on the Omen
            os.makedirs(os.path.join(self.tmp, folder))
            write_lines(os.path.join(self.tmp, folder, name + "-plan-final.json"), [json.dumps({"prs": [{"slug": name + "-one"}]})])
        os.makedirs(os.path.join(self.tmp, "broken-plan-1204"))
        write_lines(os.path.join(self.tmp, "broken-plan-1204", "b-plan-final.json"), ["{nope"])
        snap = collect.snapshot(now=NOW, hours=24, projects=projects, repo=repo, audit=self.tmp, inbox=os.path.join(self.tmp, "none"),
                                joblog=os.path.join(self.tmp, "none-either"))
        names = ("transcripts", "origin_main", "worktrees", "run_log", "jobs_log", "inbox", "heavy_queue", "ci_due", "handoffs",
                 "prices", "thresholds", "last_full_ci", "checkout", "sections", "section_notes", "summaries", "plan:broken-plan-1204/b-plan-final.json",
                 "plan:control-panel-plan-1203/cp-plan-final.json", "plan:vanilla-kit3-plan-1203/vk3-plan-final.json")
        self.assertEqual(sorted(snap["sources"]), sorted(names))
        self.assertEqual([snap["sources"]["plan:" + key]["label"] for key in ("control-panel-plan-1203/cp-plan-final.json",
                          "vanilla-kit3-plan-1203/vk3-plan-final.json", "broken-plan-1204/b-plan-final.json")],
                         ["the progress of the control panel plan", "the progress of the vanilla kit3 plan", "the progress of the broken plan"],
                         "each plan is named as Health names it, a broken one too")
        for name, source in snap["sources"].items():
            self.assertEqual([key for key in sorted(source) if key in ("as_of", "detail", "error", "label", "ok")],
                             ["as_of", "detail", "error", "label", "ok"], name)
            self.assertTrue(source["label"].strip(), name)
            self.assertEqual(sections.title_plain(source["label"]), (source["label"], source["label"]), name)
            self.assertEqual(source["ok"], source["error"] is None, name)
        self.assertEqual(sorted(plan["key"] for plan in snap["glance"]["health"]["plans"]), ["control-panel-plan-1203", "vanilla-kit3-plan-1203"],
                         "Health's plans are keyed by folder stem, each carrying its stage counts")
        self.assertEqual(snap["glance"]["health"]["plans"][0]["counts"]["planned"], 1)
        self.assertTrue(snap["sources"]["inbox"]["ok"] and snap["sources"]["inbox"]["as_of"] is None)
        self.assertTrue(snap["sources"]["prices"]["ok"] and snap["sources"]["thresholds"]["ok"])
        failed = {name for name, source in snap["sources"].items() if not source["ok"]}
        self.assertIn("plan:broken-plan-1204/b-plan-final.json", failed)
        texts = {item["text"] for item in snap["glance"]["needs_you"] if item["kind"] == "source"}
        self.assertEqual(texts, {"Mission Control could not read %s; the reason is under Where the data comes from." % snap["sources"][name]["label"]
                                 for name in failed})
        for text in texts:
            self.assertNotIn("/", text, "no path up front: the error stays behind the details tap")
            self.assertNotIn("Errno", text)

    def test_a_missing_limits_file_needs_you_in_one_plain_sentence(self):
        sources = collect.Sources()
        collect.load_limits("/nonexistent/dir/thresholds.json", sources)
        self.assertIn("Errno", sources.as_dict()["thresholds"]["error"], "the raw reason is kept for the details tap")
        texts = [item["text"] for item in self.source_items(sources)]
        self.assertEqual(texts, ["Mission Control could not read %s; the reason is under Where the data comes from."
                                 % sources.as_dict()["thresholds"]["label"]])
        self.assertNotIn("/", texts[0])
        self.assertNotIn("Errno", texts[0])

    def test_a_broken_limits_file_is_a_failed_source(self):
        path = os.path.join(self.tmp, "t.json")
        write_lines(path, ["{nope"])
        sources = collect.Sources()
        collect.load_limits(path, sources)
        self.assertFalse(sources.as_dict()["thresholds"]["ok"])
        self.assertEqual(len(self.source_items(sources)), 1)



class Checkout(unittest.TestCase):
    """The main checkout against main (mission-checkout-behind): behind counts main's merges it lacks, amber needs the limit and the minutes."""

    ENV = dict(os.environ, GIT_AUTHOR_NAME="t", GIT_AUTHOR_EMAIL="t@t", GIT_COMMITTER_NAME="t", GIT_COMMITTER_EMAIL="t@t")

    def setUp(self):
        self.tmp = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.tmp, True)
        self.repo = os.path.join(self.tmp, "repo")
        os.makedirs(self.repo)
        self.git("init", "-q", "-b", "main")

    def git(self, *args, when=None):
        env = dict(self.ENV, GIT_COMMITTER_DATE="@%d +0000" % when, GIT_AUTHOR_DATE="@%d +0000" % when) if when else self.ENV
        return subprocess.run(["git", "-C", self.repo, *args], check=True, env=env, capture_output=True, text=True).stdout

    def main_with(self, ages_minutes):
        """main gets one merge commit per age (minutes before NOW, oldest first); the checkout stays at the first commit, origin/main is the tip."""
        self.git("commit", "-q", "--allow-empty", "-m", "Merge base: base", when=NOW - 99 * 86400)
        base = self.git("rev-parse", "HEAD").strip()
        for number, minutes in enumerate(ages_minutes):
            self.git("commit", "-q", "--allow-empty", "-m", "Merge m%d: m%d" % (number, number), when=NOW - minutes * 60)
        self.git("update-ref", "refs/remotes/origin/main", "HEAD")
        self.git("reset", "-q", "--hard", base)

    def read(self, limits=None):
        sources = collect.Sources()
        collect.collect_checkout(self.repo, sources, NOW, limits)
        return sources.as_dict()["checkout"]

    def test_a_checkout_two_merges_behind_counts_two_and_turns_amber_after_the_minutes(self):
        self.main_with([90, 60])
        found = self.read()
        self.assertEqual((found["ok"], found["behind"], found["amber"], found["label"]), (True, 2, True, "the main checkout"))
        self.assertEqual(found["detail"], "2 changes behind main, so a session reading it sees older docs; Mission itself reads main")
        self.assertEqual(found["as_of"], None)

    def test_a_checkout_that_fell_behind_a_moment_ago_is_not_amber_yet(self):
        self.main_with([20, 5])
        found = self.read()
        self.assertEqual((found["behind"], found["amber"]), (2, False), "30 minutes is the grace")
        self.assertTrue(self.read(dict(collect.glance.DEFAULTS, checkout_behind_min=10))["amber"])

    def test_the_count_limit_holds_amber_back_until_it_is_passed(self):
        self.main_with([90, 60])
        self.assertFalse(self.read(dict(collect.glance.DEFAULTS, checkout_behind_max=2))["amber"], "two is not more than two")
        self.assertTrue(self.read(dict(collect.glance.DEFAULTS, checkout_behind_max=1))["amber"])

    def test_a_checkout_level_with_main_says_zero_and_is_never_amber(self):
        self.git("commit", "-q", "--allow-empty", "-m", "Merge base: base", when=NOW - 99 * 86400)
        self.git("update-ref", "refs/remotes/origin/main", "HEAD")
        found = self.read()
        self.assertEqual((found["ok"], found["behind"], found["amber"], found["detail"]), (True, 0, False, "level with main"))

    def test_a_detached_head_on_main_is_fine(self):
        self.main_with([90, 60])
        self.git("checkout", "-q", "--detach", "origin/main")
        found = self.read()
        self.assertEqual((found["behind"], found["amber"], found["on_main"], found["branch"], found["detail"]), (0, False, True, None, "level with main"))

    def test_a_branch_off_main_says_so_and_counts_what_it_lacks(self):
        self.main_with([90])
        self.git("checkout", "-q", "-b", "side")
        self.git("commit", "-q", "--allow-empty", "-m", "side work", when=NOW - 5)
        found = self.read()
        self.assertEqual((found["behind"], found["on_main"], found["branch"]), (1, False, "side"))
        self.assertTrue(found["detail"].startswith("on a branch that is not on main, 1 change behind main"), found["detail"])

    def test_a_folder_with_no_main_to_compare_is_a_failed_source_not_a_crash(self):
        self.git("commit", "-q", "--allow-empty", "-m", "x")
        found = self.read()
        self.assertFalse(found["ok"])
        self.assertIn("could not be read", found["error"])

    def test_it_raises_no_alert_and_the_snapshot_carries_it(self):
        self.main_with([90, 60])
        sources = collect.Sources()
        collect.collect_checkout(self.repo, sources, NOW)
        snap = gsnap([])
        snap["sources"] = sources.as_dict()
        self.assertEqual([item for item in glance_of(snap)["needs_you"] if item["kind"] == "source"], [])
        projects = os.path.join(self.tmp, "projects")
        os.makedirs(projects)
        full = collect.snapshot(now=NOW, hours=24, projects=projects, repo=self.repo, audit=self.tmp, inbox=os.devnull, joblog=os.devnull)
        self.assertEqual((full["sources"]["checkout"]["behind"], full["sources"]["checkout"]["amber"]), (2, True))

    def test_the_limits_are_in_the_file_and_zero_is_a_good_count(self):
        raw, errors = collect.load_limits()
        self.assertEqual((errors, raw["checkout_behind_max"], raw["checkout_behind_min"]), ([], 0, 30))
        limits, problems = collect.glance.read_limits(dict(raw, checkout_behind_max=0))
        self.assertEqual((limits["checkout_behind_max"], problems), (0, []))
        limits, problems = collect.glance.read_limits(dict(raw, checkout_behind_max=-1, checkout_behind_min=0))
        self.assertEqual((limits["checkout_behind_max"], limits["checkout_behind_min"]), (0, 30))
        self.assertEqual(len(problems), 2, problems)


class WorktreeFolders(unittest.TestCase):
    """A session started inside a worktree keeps its records in that worktree's own folder (owner, 2026-12-04): Mission reads the base
    folder and one folder for each worktree git lists, and no other folder that merely starts with the same name."""

    def setUp(self):
        home = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, home, True)
        self.base = os.path.join(home, "-home-void-Projects-reclaimer")
        self.w21 = os.path.join(home, "-home-void-Projects-reclaimer-w21")
        self.audit = os.path.join(home, "-home-void-Projects-reclaimer-audit")
        self.trees = ["/home/void/Projects/reclaimer", "/home/void/Projects/reclaimer-w21", "/home/void/Projects/reclaimer-gone"]
        for folder, agent in ((self.base, "base1"), (self.w21, "w21a"), (self.audit, "audit1")):
            write_lines(os.path.join(folder, "sess-" + agent, "subagents", "agent-%s.jsonl" % agent),
                        [{"type": "user", "timestamp": "2026-12-04T01:00:00Z", "message": {"role": "user", "content": "go"}},
                         assistant("2026-12-04T02:58:00Z", "m1", usage(), tool("Bash", {"command": "echo " + agent}))])
            write_lines(os.path.join(folder, "main-%s.jsonl" % agent), [assistant("2026-12-04T02:58:00Z", "m1", usage())])
            for path in (os.path.join(folder, "sess-" + agent, "subagents", "agent-%s.jsonl" % agent), os.path.join(folder, "main-%s.jsonl" % agent)):
                age(path, 60)

    def dirs(self):
        return collect.project_dirs(base=self.base, tree_paths=self.trees)

    def test_the_list_is_the_base_and_each_worktree_folder_that_is_there(self):
        self.assertEqual(self.dirs(), [self.base, self.w21])  # -reclaimer-audit is no worktree; -reclaimer-gone has no folder

    def test_a_worktree_that_is_not_listed_any_more_leaves_the_list(self):
        self.trees.remove("/home/void/Projects/reclaimer-w21")
        self.assertEqual(self.dirs(), [self.base])

    def test_the_worktree_agent_and_session_appear_and_the_other_folder_does_not(self):
        cards = {card["id"]: card for card in collect.collect_agents(self.dirs(), NOW, 24)}
        self.assertEqual(sorted(cards), ["base1", "w21a"])
        self.assertEqual((cards["w21a"]["project"], cards["base1"]["project"]), ("-home-void-Projects-reclaimer-w21", "-home-void-Projects-reclaimer"))
        sessions = {line["id"]: line for line in collect.collect_sessions(self.dirs(), NOW, 24)}
        self.assertEqual(sorted(sessions), ["main-base1", "main-w21a"])
        self.assertEqual(sessions["main-w21a"]["project"], "-home-void-Projects-reclaimer-w21")

    def test_the_agent_tools_find_a_worktree_agent_and_not_the_other_folder(self):
        found = collect.agent_tools(self.dirs(), "w21a")
        self.assertEqual([call["arg"] for call in found["calls"]], ["echo w21a"])
        self.assertIsNone(collect.agent_tools(self.dirs(), "audit1"))

    def test_one_folder_alone_still_reads_as_before(self):
        self.assertEqual([card["id"] for card in collect.collect_agents(self.base, NOW, 24)], ["base1"])

    def test_the_same_agent_in_two_folders_is_one_card_with_the_newest_copy(self):
        for folder, age_s in ((self.base, 500), (self.w21, 30)):
            path = os.path.join(folder, "sess-twin", "subagents", "agent-twin.jsonl")
            write_lines(path, [assistant("2026-12-04T02:58:00Z", "m1", usage())])
            age(path, age_s)
        write_lines(os.path.join(self.base, "main-twin.jsonl"), [assistant("2026-12-04T02:50:00Z", "m1", usage())])
        write_lines(os.path.join(self.w21, "main-twin.jsonl"), [assistant("2026-12-04T02:50:00Z", "m1", usage())])
        age(os.path.join(self.base, "main-twin.jsonl"), 500)
        age(os.path.join(self.w21, "main-twin.jsonl"), 30)
        twins = [card for card in collect.collect_agents(self.dirs(), NOW, 24) if card["id"] == "twin"]
        self.assertEqual([card["project"] for card in twins], ["-home-void-Projects-reclaimer-w21"])
        self.assertEqual(len([line for line in collect.collect_sessions(self.dirs(), NOW, 24) if line["id"] == "main-twin"]), 1)

    def test_the_real_names_of_a_worktree_path_are_taken_too(self):
        # Claude's own naming turns every character that is not a letter or a digit into a dash
        self.assertIn("-tmp-a-b-c", collect.project_names(self.base, ["/tmp/a_b.c"]))


class ReadersHoldNoTree(Edges):
    """An agent that only reads is not working in a worktree, whatever its prompt names (owner, 2026-12-04)."""

    PROMPT = "Read the code in /home/void/Projects/reclaimer-w4 and say what you find."

    def one(self, agent_id, label, *calls, meta_type=None, head=None):
        self.journal({"type": "started", "agentId": agent_id, "label": label, "phase": "x"})
        records = [assistant("2026-12-04T02:58:%02dZ" % n, "m%d" % n, usage(), tool(name, arg)) for n, (name, arg) in enumerate(calls)]
        records = records or [assistant("2026-12-04T02:58:00Z", "m0", usage())]
        path = self.agent(agent_id, label, records, head=head or self.PROMPT)
        if meta_type:
            with open(path[:-6] + ".meta.json", "w") as handle:
                json.dump({"description": label, "agentType": meta_type}, handle)
        return self.cards()[agent_id]

    def test_a_read_card_whose_prompt_names_a_worktree_has_none_and_keeps_the_folder_for_details(self):
        card = self.one("r1", "read[sonnet-medium]:look", ("Read", {"file_path": "/x/a.py"}), ("Bash", {"command": "grep -n x a.py"}))
        self.assertEqual((card["reader"], card["worktree"], card["read_tree"]), (True, None, "reclaimer-w4"))

    def test_a_build_card_keeps_its_tree(self):
        card = self.one("b1", "build[sonnet-high]:make", ("Read", {"file_path": "/x/a.py"}))
        self.assertEqual((card["reader"], card["worktree"], card["read_tree"]), (False, "reclaimer-w4", None))

    def test_a_check_card_that_ran_git_commit_keeps_its_tree(self):
        card = self.one("c1", "check[opus-high]:fixit", ("Bash", {"command": "git -c user.name=x commit -m fix"}))
        self.assertEqual((card["reader"], card["worktree"], card["read_tree"]), (False, "reclaimer-w4", None))

    def test_an_edit_or_a_write_keeps_the_tree_of_a_reading_kind(self):
        for name in ("Edit", "Write"):
            card = self.one("e" + name, "plan[opus-high]:" + name, ("Read", {"file_path": "/x/a.py"}), (name, {"file_path": "/x/b.py"}))
            self.assertEqual((card["reader"], card["worktree"]), (False, "reclaimer-w4"), name)

    def test_a_landing_or_a_tree_changing_command_keeps_the_tree_of_a_reading_kind(self):
        for n, command in enumerate(("tools/heavy.sh tools/ship.sh \"t\" \"t\" body.md", "tools/land.sh mybranch", "python3 tools/fault.py unit x",
                                     "git merge origin/main", "git -C /p/reclaimer-w4 push origin HEAD", "git rebase origin/main",
                                     "git cherry-pick abc", "git am p.patch", "git reset --hard origin/main", "git apply p.diff",
                                     "git stash pop", "sed -i s/a/b/ x.py", "sed -E -i.bak s/a/b/ x.py", "sed --in-place s/a/b/ x.py")):
            card = self.one("w%d" % n, "check[opus-high]:land%d" % n, ("Bash", {"command": command}))
            self.assertEqual((card["reader"], card["worktree"]), (False, "reclaimer-w4"), command)

    def test_reading_commands_that_look_alike_leave_a_reader(self):
        for n, command in enumerate(("sed -n 1,5p x.py", "git log --oneline --grep merge", "git diff --stat origin/main", "grep -n merge docs/x.md")):
            card = self.one("l%d" % n, "check[opus-high]:look%d" % n, ("Bash", {"command": command}))
            self.assertEqual((card["reader"], card["worktree"]), (True, None), command)

    def test_a_check_that_only_looked_and_an_explorer_are_readers_a_commit_word_in_a_search_is_not_a_commit(self):
        card = self.one("c2", "check[opus-high]:look", ("Bash", {"command": "git log --oneline --grep commit"}))
        self.assertEqual((card["reader"], card["worktree"]), (True, None))
        card = self.one("x1", "Find the thing", ("Read", {"file_path": "/x/a.py"}), meta_type="explorer")
        self.assertEqual((card["reader"], card["worktree"], card["read_tree"]), (True, None, "reclaimer-w4"))

    def test_a_long_transcript_read_in_part_proves_nothing_so_it_keeps_its_tree(self):
        summary = collect.summarize_transcript([], partial=True)
        self.assertFalse(collect.is_reader("read:x", "read", None, summary))
        self.assertTrue(collect.is_reader("read:x", "read", None, collect.summarize_transcript([])))

    def test_a_reader_does_not_make_a_worktree_busy_so_its_unshipped_work_is_still_named(self):
        card = self.one("r2", "read[sonnet-medium]:look2", ("Read", {"file_path": "/x/a.py"}), head="Look at /home/void/Projects/reclaimer-w4 on branch dirty-b.")
        self.assertEqual((card["state"], card["worktree"], card["branch"]), ("started", None, "dirty-b"))
        tree = {"path": "/p/reclaimer-w4", "branch": "dirty-b", "ahead": 0, "dirty_files": 2}
        self.assertEqual([item["name"] for item in collect.glance.unshipped_worktrees([tree], [card], NOW)], ["reclaimer-w4"])
        builder = dict(card, reader=False, worktree="reclaimer-w4", label="build[sonnet-high]:dirty-b", kind=None)
        self.assertEqual(collect.glance.unshipped_worktrees([tree], [builder], NOW), [])
        checker = dict(builder, label="check[opus-medium]:dirty-b")
        self.assertEqual(len(collect.glance.unshipped_worktrees([tree], [checker], NOW)), 1, "only a started shipper makes a tree busy")

    def test_the_text_view_says_reading_no_worktree(self):
        card = self.one("r3", "read[sonnet-medium]:look3", ("Read", {"file_path": "/x/a.py"}))
        snap = {"generated": "g", "hours": 24.0, "agents": [card], "sessions": [], "queue": {"holder": None, "free": True, "waiters": []},
                "pipeline": {"merges": [], "worktrees": [], "ci_due": "", "last_ci": None, "plans": [], "handoffs": []}}
        self.assertIn("reading, no worktree", collect.render(snap))


class LiveWork(unittest.TestCase):
    """The trees that hold work, with their changed files (mission-live-work): dirty trees on main too, the status read on every collect."""

    ENV = dict(os.environ, GIT_AUTHOR_NAME="t", GIT_AUTHOR_EMAIL="t@t", GIT_COMMITTER_NAME="t", GIT_COMMITTER_EMAIL="t@t")

    def setUp(self):
        self.tmp = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.tmp, True)
        self.repo = os.path.join(self.tmp, "repo")
        os.makedirs(self.repo)
        self.git(self.repo, "init", "-q", "-b", "main")
        self.write(self.repo, "a.txt", "a\n")
        self.git(self.repo, "add", "a.txt")
        self.git(self.repo, "commit", "-q", "-m", "base")
        self.git(self.repo, "update-ref", "refs/remotes/origin/main", "HEAD")
        collect._COMMITTED.clear()

    def git(self, where, *args):
        return subprocess.run(["git", "-C", where, *args], check=True, env=self.ENV, capture_output=True, text=True).stdout

    def write(self, where, name, text):
        with open(os.path.join(where, name), "w") as handle:
            handle.write(text)

    def tree(self, name, branch):
        path = os.path.join(self.tmp, name)
        self.git(self.repo, "worktree", "add", "-q", "-b", branch, path, "main")
        return path

    def listed(self):
        return {os.path.basename(t["path"]): t for t in collect.collect_worktrees(self.repo)}

    def test_a_dirty_tree_on_main_is_listed_with_its_files_and_a_clean_one_is_not(self):
        path = self.tree("w1", "idle")
        self.tree("w2", "clean")
        self.write(path, "a.txt", "changed\n")
        self.write(path, "new.txt", "untracked\n")
        found = self.listed()
        self.assertEqual(set(found), {"w1"})
        self.assertEqual((found["w1"]["files"], found["w1"]["dirty_files"], found["w1"]["on_main"], found["w1"]["ahead"]),
                         (["a.txt"], 1, True, 0), "on main only tracked changes count, so the untracked file is left out")

    def test_untracked_files_count_off_main(self):
        path = self.tree("w3", "work")
        self.write(path, "mine.txt", "x\n")
        self.git(path, "add", "mine.txt")
        self.git(path, "commit", "-q", "-m", "ahead")
        self.write(path, "loose.txt", "y\n")
        tree = self.listed()["w3"]
        self.assertEqual((tree["files"], tree["dirty_files"], tree["ahead"], tree["on_main"]), (["mine.txt", "loose.txt"], 1, 1, False))

    def test_an_edit_after_a_collect_shows_on_the_next_one_with_the_head_unchanged(self):
        path = self.tree("w4", "again")
        self.write(path, "a.txt", "one\n")
        first = self.listed()["w4"]
        self.write(path, "b.txt", "two\n")
        self.git(path, "add", "b.txt")  # a second change between the two collects, no commit
        second = self.listed()["w4"]
        self.assertEqual(first["head"], second["head"])
        self.assertEqual(first["files"], ["a.txt"])
        self.assertEqual(sorted(second["files"]), ["a.txt", "b.txt"])

    def test_the_committed_part_is_read_once_per_head_and_origin(self):
        path = self.tree("w5", "cached")
        self.write(path, "c.txt", "c\n")
        self.git(path, "add", "c.txt")
        self.git(path, "commit", "-q", "-m", "c")
        self.listed()
        reads = []
        real = collect.git
        collect.git = lambda repo, *args: (reads.append(args) if args[:1] == ("diff",) else None) or real(repo, *args)
        try:
            self.assertEqual(self.listed()["w5"]["files"], ["c.txt"])
        finally:
            collect.git = real
        self.assertEqual(reads, [], "the same head and origin read no diff again")

    def test_the_files_are_capped_and_the_rest_counted(self):
        path = self.tree("w6", "many")
        for number in range(collect.FILES_CAP + 5):
            self.write(path, "f%d.txt" % number, "x\n")
            self.git(path, "add", "f%d.txt" % number)
        self.git(path, "commit", "-q", "-m", "many")
        tree = self.listed()["w6"]
        self.assertEqual((len(tree["files"]), tree["files_more"]), (collect.FILES_CAP, 5))

    def started(self, label, worktree, **more):
        card = gcard(label, state="started")
        card.update(dict(dict(worktree=worktree, reader=False, branch=None), **more))
        return card

    def test_a_started_shipper_makes_a_tree_live_and_a_reader_does_not(self):
        old = int(NOW - 5 * 86400)
        tree = {"path": "/p/reclaimer-w4", "branch": "mission-x", "head": "a", "ahead": 1, "dirty_files": 0, "last_commit_ts": old,
                "files": ["tools/x.py"], "files_more": 0}
        reader = self.started("read[sonnet-medium]:look", None, read_tree="reclaimer-w4", reader=True, branch="mission-x")
        looked = collect.glance.live_work([tree], [reader], [], {}, NOW)[0]
        self.assertEqual((looked["live"], looked["agents"]), (False, []))
        builder = self.started("build[sonnet-high]:mission-x", "reclaimer-w4")
        lanes = collect.glance.build_lanes([builder], {})
        found = collect.glance.live_work([tree], [builder], lanes, {}, NOW)[0]
        self.assertEqual((found["live"], found["slug"], found["agents"], found["files"]), (True, "mission-x", [builder["id"]], ["tools/x.py"]))
        self.assertEqual(found["label"], "lane-a", "no plan PR of that slug, so the lane's name")
        self.assertEqual(collect.glance.live_work([tree], [builder], lanes, {"mission-x": "Tools: the page lists live work"}, NOW)[0]["label"],
                         "Tools: the page lists live work")
        self.assertFalse(collect.glance.live_work([tree], [], [], {}, NOW)[0]["live"], "an old parked branch with no change is not live")
        recent = dict(tree, last_commit_ts=int(NOW - 3600))
        self.assertTrue(collect.glance.live_work([recent], [], [], {}, NOW)[0]["live"])
        dirty = dict(tree, dirty_files=2)
        self.assertTrue(collect.glance.live_work([dirty], [], [], {}, NOW)[0]["live"])

    def test_a_run_with_no_name_and_a_stale_card_still_give_the_branch_its_label(self):
        tree = {"path": "/p/reclaimer-w4", "branch": "mission-live-work", "ahead": 0, "dirty_files": 1, "files": ["a"], "files_more": 0}
        stale = self.started("build[sonnet-high]:mission-old", "reclaimer-w4", workflow=None, run="wf_1")
        mine = self.started("build[sonnet-high]:mission-live-work", "reclaimer-w4", workflow=None, run="wf_2")
        lanes = collect.glance.build_lanes([stale, mine], {})
        found = collect.glance.live_work([tree], [stale, mine], lanes, {}, NOW)[0]
        self.assertEqual((found["slug"], found["label"]), ("mission-live-work", "mission live work"))

    def test_the_worktree_alert_fires_for_a_dirty_tree_on_main_with_no_shipper_and_not_with_one(self):
        path = self.tree("reclaimer-w4", "idle2")
        self.write(path, "a.txt", "edited\n")
        trees = collect.collect_worktrees(self.repo)
        found = [item for item in glance_of(gsnap([], worktrees=trees))["needs_you"] if item["kind"] == "worktree"]
        self.assertEqual(len(found), 1)
        self.assertIn("reclaimer-w4 (idle2, 1 changed file)", found[0]["text"])
        builder = self.started("build[sonnet-high]:idle2", "reclaimer-w4")
        shipped = [item for item in glance_of(gsnap([builder], worktrees=trees))["needs_you"] if item["kind"] == "worktree"]
        self.assertEqual(shipped, [])

    def test_an_agent_on_main_in_another_folder_does_not_hide_the_main_checkouts_changes(self):
        main = {"path": "/x/reclaimer", "branch": "main", "head": "a", "ahead": 0, "dirty_files": 3, "on_main": True,
                "files": ["a", "b", "c"], "files_more": 0}
        elsewhere = self.started("build[sonnet-high]:fix-x", "reclaimer-w7", branch="main")
        found = collect.glance.unshipped_worktrees([main], [elsewhere], NOW)
        self.assertEqual([(item["name"], item["main"]) for item in found], [("reclaimer", True)])
        self.assertEqual(collect.glance.live_work([main], [elsewhere], [], {}, NOW)[0]["agents"], [], "the two agree")
        inside = self.started("build[sonnet-high]:fix-y", "reclaimer", branch="main")
        self.assertEqual(collect.glance.unshipped_worktrees([main], [inside], NOW), [], "a shipper in the folder itself does")

    def test_the_main_checkout_is_its_own_plain_sentence_with_its_folder_behind_the_tap(self):
        main = {"path": "/x/reclaimer", "branch": "main", "head": "a", "ahead": 0, "dirty_files": 1, "on_main": True,
                "files": ["tools/a.py"], "files_more": 0, "last_commit_ts": int(NOW - 3600)}
        other = {"path": "/x/reclaimer-w3", "branch": "bh5-frame-lag-l154", "head": "b", "ahead": 1, "dirty_files": 0, "on_main": False,
                 "files": ["tools/a.py"], "files_more": 0, "last_commit_ts": int(NOW - 3600)}
        found = [item for item in glance_of(gsnap([], worktrees=[main, other]))["needs_you"] if item["kind"] == "worktree"]
        self.assertEqual(len(found), 1)
        text = found[0]["text"]
        self.assertTrue(text.startswith("The main checkout has 1 changed file not committed. One worktree holds work that is not on main: "
                                        "reclaimer-w3 (bh5-frame-lag-l154, 1 commit ahead)."), text)
        self.assertTrue(text.endswith("Two lanes are changing the same file: the main checkout and bh5 frame lag l154."), text)
        self.assertNotIn("reclaimer (", text)
        self.assertEqual(plain_problems(text.split(" One worktree")[0], [], {"main"}), [])
        self.assertIn("the main checkout is reclaimer, on main", found[0]["detail"])
        self.assertEqual(collect.glance.live_work([main], [], [], {}, NOW)[0]["label"], "the main checkout")

    def test_a_branch_stacked_on_an_unlanded_one_names_the_tree_below_it(self):
        lower = self.tree("w8", "lower")
        self.write(lower, "x.txt", "x\n")
        self.git(lower, "add", "x.txt")
        self.git(lower, "commit", "-q", "-m", "lower")
        upper = os.path.join(self.tmp, "w9")
        self.git(self.repo, "worktree", "add", "-q", "-b", "upper", upper, "lower")
        self.write(upper, "y.txt", "y\n")
        self.git(upper, "add", "y.txt")
        self.git(upper, "commit", "-q", "-m", "upper")
        side = self.tree("w10", "side")
        self.write(side, "x.txt", "other\n")
        self.git(side, "add", "x.txt")
        self.git(side, "commit", "-q", "-m", "side")
        found = self.listed()
        self.assertEqual(found["w9"]["files"], ["x.txt", "y.txt"], "the upper branch's diff carries the lower one's file")
        self.assertEqual((found["w9"]["stacked_on"], found["w8"]["stacked_on"], found["w10"]["stacked_on"]), (["w8"], [], []))
        live = collect.glance.live_work(list(found.values()), [], [], {}, NOW)
        groups = collect.glance.overlap_groups(live)
        self.assertEqual([sorted(tree["tree"] for tree in group["trees"]) for group in groups], [["w10", "w8"]],
                         "the side branch overlaps the stack's lower tree once, the stack itself is no overlap")

    def test_the_snapshot_carries_live_work(self):
        path = self.tree("w7", "snapped")
        self.write(path, "a.txt", "edited\n")
        with tempfile.TemporaryDirectory() as empty:
            snap = collect.snapshot(now=NOW, projects=[empty], repo=self.repo, audit=empty, inbox=os.path.join(empty, "i"),
                                    joblog=os.path.join(empty, "j"))
        mine = [item for item in snap["live_work"] if item["tree"] == "w7"]
        self.assertEqual([(item["files"], item["live"], item["agents"]) for item in mine], [(["a.txt"], True, [])])


class OverlapAlert(unittest.TestCase):
    """Live trees that change the same files (mission-overlap): one plain heads-up for each set of trees, the file names behind the tap."""

    TITLES = {"helm-controls": "Helm controls", "held-bodies": "Held bodies fixes", "cc-item-4": "CC item 4", "other": "Another change"}

    def tree(self, branch, files, name=None, ahead=1, dirty=1):
        return {"path": "/p/" + (name or "w-" + branch), "branch": branch, "head": "abc", "ahead": ahead, "dirty_files": dirty,
                "last_commit_ts": int(NOW - 3600), "files": list(files), "files_more": 0}

    def items(self, trees, agents=(), limits=None, kinds=("overlap",)):
        snap = gsnap(list(agents), worktrees=trees)
        snap["pipeline"]["plans"] = [{"name": "p", "landed": 0, "total": 4, "titles": self.TITLES}]
        found = collect.glance.glance(snap, collect.parse_time, limits=limits)["needs_you"]
        return [item for item in found if item["kind"] in kinds]

    def busy(self, trees):
        """An agent working in each tree, so the worktree alert (no one working in it) stays quiet and the overlap one stands alone."""
        cards = []
        for tree in trees:
            card = gcard("build[sonnet-high]:" + tree["branch"], state="started")
            card.update(worktree=os.path.basename(tree["path"]), reader=False, branch=tree["branch"])
            cards.append(card)
        return cards

    def test_two_trees_on_one_file_give_one_item_with_the_lane_labels_up_front_and_the_file_behind_the_tap(self):
        trees = [self.tree("helm-controls", ["a/A.java", "b.py"]), self.tree("held-bodies", ["a/A.java"])]
        found = self.items(trees, self.busy(trees))
        self.assertEqual(len(found), 1)
        self.assertEqual(found[0]["text"], "Two lanes are changing the same file: Helm controls and Held bodies fixes.")
        self.assertEqual((found[0]["how"], found[0]["target"], found[0]["detail"]), ("heads_up", {"box": "branches"}, "a/A.java"))
        self.assertEqual(plain_problems(found[0]["text"], list(self.TITLES.values()), {"helm-controls", "held-bodies"}), [])

    def test_three_trees_on_the_same_files_are_one_item(self):
        shared = ["x/A.java", "x/B.java", "x/C.java"]
        trees = [self.tree(branch, shared + ["own-" + branch]) for branch in ("helm-controls", "held-bodies", "cc-item-4")]
        found = self.items(trees, self.busy(trees))
        self.assertEqual([item["text"] for item in found],
                         ["Three lanes are changing the same 3 files: Helm controls, Held bodies fixes and CC item 4."])
        self.assertEqual(found[0]["detail"], "x/A.java, x/B.java, x/C.java")
        self.assertEqual(plain_problems(found[0]["text"], list(self.TITLES.values()), set(self.TITLES)), [])

    def test_two_different_sets_of_trees_are_two_items_and_a_third_tree_alone_none(self):
        trees = [self.tree("helm-controls", ["a.java", "b.java"]), self.tree("held-bodies", ["a.java"]), self.tree("cc-item-4", ["b.java"]),
                 self.tree("other", ["c.java"])]
        found = self.items(trees, self.busy(trees))
        self.assertEqual(len(found), 2)
        self.assertTrue(all(item["text"].startswith("Two lanes are changing the same file: ") for item in found))

    def test_the_files_every_branch_changes_never_count(self):
        shared = ["src/generated/resources/assets/void_reclaimer/lang/en_us.json", "src/generated/data/x.json", "docs/known-issues.md",
                  "docs/recipes.md", "docs/reachability.md", "PROGRESS.md", "docs/progress/helm-controls.md"]
        trees = [self.tree("helm-controls", shared), self.tree("held-bodies", shared)]
        self.assertEqual(self.items(trees, self.busy(trees)), [])
        self.assertEqual(len(self.items(trees, self.busy(trees), limits=dict(collect.glance.DEFAULTS, overlap_ignore=[]))), 1,
                         "only the ignore list kept it quiet")

    def test_a_tree_with_nothing_live_is_left_out(self):
        old = self.tree("held-bodies", ["a.java"], ahead=3, dirty=0)
        old["last_commit_ts"] = int(NOW - 5 * 86400)
        trees = [self.tree("helm-controls", ["a.java"]), old]
        self.assertEqual(self.items(trees, self.busy(trees[:1])), [])

    def test_a_tree_the_worktree_alert_names_takes_the_sentence_into_that_item(self):
        trees = [self.tree("helm-controls", ["a.java"], name="w1"), self.tree("held-bodies", ["a.java"], name="w2")]
        found = self.items(trees, kinds=("overlap", "worktree"))
        self.assertEqual([item["kind"] for item in found], ["worktree"])
        self.assertTrue(found[0]["text"].endswith("Two lanes are changing the same file: Helm controls and Held bodies fixes."), found[0]["text"])
        self.assertEqual((found[0]["target"], found[0]["detail"]), ({"box": "branches"}, "a.java"))
        mixed = [trees[0], self.tree("cc-item-4", ["a.java"], name="w3")]
        beside = self.items(mixed, self.busy(mixed[1:]), kinds=("overlap", "worktree"))
        self.assertEqual(sorted(item["kind"] for item in beside), ["worktree"], "w1 is named by the worktree item, so the sentence joins it")

    def test_an_overlap_between_working_lanes_stands_alone_beside_a_worktree_item(self):
        trees = [self.tree("helm-controls", ["a.java"], name="w1"), self.tree("held-bodies", ["a.java"], name="w2"),
                 self.tree("other", ["z.java"], name="w3")]
        found = self.items(trees, self.busy(trees[:2]), kinds=("overlap", "worktree"))
        self.assertEqual(sorted(item["kind"] for item in found), ["overlap", "worktree"])

    def test_a_branch_stacked_on_another_is_one_piece_of_work_not_an_overlap(self):
        lower = self.tree("helm-controls", ["a.java", "b.java"], name="w1")
        upper = dict(self.tree("held-bodies", ["a.java", "b.java", "c.java"], name="w2"), stacked_on=["w1"])
        third = self.tree("cc-item-4", ["c.java"], name="w3")
        trees = [lower, upper, third]
        found = self.items(trees, self.busy(trees))
        self.assertEqual([item["text"] for item in found], ["Two lanes are changing the same file: Held bodies fixes and CC item 4."],
                         "w2's own file still overlaps w3; the files it shares with the branch below it do not count")
        self.assertEqual(found[0]["detail"], "c.java")

    def test_the_limits_file_carries_the_ignore_list_and_a_bad_one_falls_back(self):
        raw, errors = collect.load_limits()
        self.assertEqual(errors, [])
        self.assertIn("docs/progress/*", raw["overlap_ignore"])
        limits, problems = collect.glance.read_limits(dict(raw, overlap_ignore="src/generated"))
        self.assertEqual(limits["overlap_ignore"], collect.glance.OVERLAP_IGNORE)
        self.assertEqual(len(problems), 1, problems)
        self.assertIn("overlap_ignore", problems[0])

    # ---- a plan PR that could start now, in a live tree's files (mission-plan-overlap) ----

    def pr(self, slug, files, title=None, depends=(), landed=False):
        return {"slug": slug, "order": 1, "title": title or slug, "depends_on": list(depends), "files": [] if landed else list(files),
                "landed": landed, "stages": {"planned": True, "in_lane": landed, "landed": landed}}

    def ahead(self, prs, trees, agents=(), limits=None):
        snap = gsnap(list(agents), worktrees=trees)
        snap["pipeline"]["plans"] = [{"name": "p", "file": "/a/ships-plan-1204/x-plan-final.json", "landed": 0, "total": len(prs),
                                      "titles": self.TITLES, "prs": prs}]
        found = collect.glance.glance(snap, collect.parse_time, limits=limits)["needs_you"]
        return [item for item in found if item["kind"] == "plan_overlap"]

    def live_tree(self, files=("a/A.java", "own.txt")):
        return [self.tree("held-bodies", files)]

    def test_a_plan_pr_that_could_start_and_shares_a_file_with_a_live_tree_gives_one_item_in_plain_words(self):
        trees = self.live_tree()
        found = self.ahead([self.pr("helm-keeps", ["a/A.java", "x/New.java"], "Helm keeps its target")], trees, self.busy(trees))
        self.assertEqual(len(found), 1)
        self.assertEqual(found[0]["text"], 'The next Ships plan change, "Helm keeps its target", would change files the lane building '
                                           '"Held bodies fixes" is changing now.', "a tree on a plan PR is named by its work, not as a lane")
        self.assertEqual((found[0]["how"], found[0]["target"], found[0]["detail"]), ("heads_up", {"box": "branches"}, "a/A.java"))
        self.assertEqual(plain_problems(found[0]["text"], list(self.TITLES.values()), {"helm-keeps", "held-bodies"}), [])

    def test_two_live_trees_on_the_file_are_named_together(self):
        trees = [self.tree("helm-controls", ["a/A.java"]), self.tree("held-bodies", ["a/A.java"])]
        found = self.ahead([self.pr("helm-keeps", ["a/A.java"], "Helm keeps its target")], trees, self.busy(trees))
        self.assertEqual([item["text"] for item in found], ['The next Ships plan change, "Helm keeps its target", would change files '
                                                            'the lane building "Helm controls" and the lane building "Held bodies fixes" '
                                                            'are changing now.'])

    def test_lanes_plan_work_and_the_main_checkout_are_each_named_as_what_they_are(self):
        main = dict(self.tree("main", ["a/A.java"], name="reclaimer"), on_main=True)
        trees = [self.tree("frame-lag", ["a/A.java"]), main, self.tree("bin-sorter", ["a/A.java"]), self.tree("held-bodies", ["a/A.java"])]
        found = self.ahead([self.pr("helm-keeps", ["a/A.java"], "Helm keeps its target")], trees, self.busy(trees[3:]))
        text = found[0]["text"]
        self.assertEqual(text, 'The next Ships plan change, "Helm keeps its target", would change files the main checkout, the frame lag '
                               'and bin sorter lanes and the lane building "Held bodies fixes" are changing now.')
        self.assertEqual(plain_problems(text, list(self.TITLES.values()) + ["Helm keeps its target"], {"helm-keeps", "held-bodies"}), [])
        only_main = self.ahead([self.pr("helm-keeps", ["a/A.java"], "Helm keeps its target")], [main])
        self.assertEqual(only_main[0]["text"], 'The next Ships plan change, "Helm keeps its target", would change files the main checkout '
                                               'is changing now.')

    def test_a_long_plan_title_on_a_live_tree_is_quoted_whole_and_reads_plainly(self):
        long_title = "Tools, Mission Control's Sections tab opens each section with plain sentences: what it is and what is tested"
        trees = [self.tree("section-page", ["a/A.java"])]
        snap_titles = dict(self.TITLES, **{"section-page": long_title})
        snap = gsnap(self.busy(trees), worktrees=trees)
        snap["pipeline"]["plans"] = [{"name": "p", "file": "/a/ships-plan-1204/x-plan-final.json", "landed": 0, "total": 1,
                                      "titles": snap_titles, "prs": [self.pr("helm-keeps", ["a/A.java"], "Helm keeps its target")]}]
        found = [item for item in collect.glance.glance(snap, collect.parse_time)["needs_you"] if item["kind"] == "plan_overlap"]
        text = found[0]["text"]
        self.assertIn('would change files the lane building "', text)
        self.assertTrue(text.endswith('" is changing now.'), text)
        quoted = text.split('the lane building "')[1].rsplit('" is changing now.')[0]
        self.assertEqual(plain_problems(text, [quoted, "Helm keeps its target"], {"helm-keeps", "section-page"}), [])
        self.assertNotIn(" lane is ", text, "the plan title is not used as a lane's name")

    def test_two_ready_prs_of_one_plan_are_not_both_the_next(self):
        trees = self.live_tree()
        found = self.ahead([self.pr("ships-a", ["a/A.java"], "Ships, A"), self.pr("ships-b", ["a/A.java"], "Ships, B")], trees,
                           self.busy(trees))
        self.assertEqual([item["text"] for item in found],
                         ['A Ships plan change that can start now, "Ships, A", would change files the lane building "Held bodies fixes" '
                          'is changing now.',
                          'A Ships plan change that can start now, "Ships, B", would change files the lane building "Held bodies fixes" '
                          'is changing now.'])
        for item in found:
            self.assertEqual(plain_problems(item["text"], list(self.TITLES.values()) + ["Ships, A", "Ships, B"], {"ships-a", "ships-b"}), [])
        one = self.ahead([self.pr("ships-a", ["a/A.java"], "Ships, A"), self.pr("ships-b", ["z.java"], "Ships, B", depends=["ships-a"])],
                         trees, self.busy(trees))
        self.assertTrue(one[0]["text"].startswith("The next Ships plan change"), "a PR waiting on another is not ready, so one is next")

    def test_a_plan_pr_whose_dependency_has_not_landed_gives_none(self):
        trees = self.live_tree()
        blocked = self.pr("second", ["a/A.java"], depends=["first"])
        self.assertEqual(self.ahead([self.pr("first", ["z.java"]), blocked], trees, self.busy(trees)), [])
        self.assertEqual(len(self.ahead([self.pr("first", ["z.java"], landed=True), blocked], trees, self.busy(trees))), 1,
                         "once its dependency landed the same PR is named")
        self.assertEqual(self.ahead([self.pr("third", ["a/A.java"], depends=["nobody-knows-it"])], trees, self.busy(trees)), [],
                         "a dependency no plan PR names is not landed")

    def test_a_plan_pr_already_in_a_lane_or_a_live_tree_gives_none(self):
        trees = self.live_tree()
        mine = [self.pr("held-bodies", ["a/A.java"]), self.pr("taken", ["a/A.java"])]
        cards = self.busy(trees) + [gcard("build[sonnet-high]:taken", state="started")]
        self.assertEqual(self.ahead(mine, trees, cards), [], "one is the live tree's own PR, the other has an agent in a lane")

    def test_files_that_every_branch_changes_never_count(self):
        shared = ["src/generated/data/x.json", "docs/progress/helm-keeps.md", "PROGRESS.md"]
        trees = [self.tree("held-bodies", shared)]
        self.assertEqual(self.ahead([self.pr("helm-keeps", shared)], trees, self.busy(trees)), [])
        self.assertEqual(len(self.ahead([self.pr("helm-keeps", shared)], trees, self.busy(trees),
                                        limits=dict(collect.glance.DEFAULTS, overlap_ignore=[]))), 1, "only the ignore list kept it quiet")

    def test_a_plan_pr_that_shares_no_file_or_meets_no_live_tree_gives_none(self):
        trees = self.live_tree()
        self.assertEqual(self.ahead([self.pr("elsewhere", ["other/B.java"])], trees, self.busy(trees)), [])
        self.assertEqual(self.ahead([self.pr("helm-keeps", ["a/A.java"])], []), [])

    def test_a_tree_that_is_not_live_gives_none(self):
        old = dict(self.tree("held-bodies", ["a/A.java"], dirty=0), last_commit_ts=int(NOW - 30 * 86400))
        self.assertEqual(self.ahead([self.pr("helm-keeps", ["a/A.java"])], [old]), [], "an old branch with nothing changed is not live work")

    def test_a_folder_in_the_plan_names_the_files_under_it(self):
        trees = self.live_tree(["a/b/C.java"])
        found = self.ahead([self.pr("helm-keeps", ["a/b/"])], trees, self.busy(trees))
        self.assertEqual([item["detail"] for item in found], ["a/b/C.java"])

    def test_the_item_waits_as_a_heads_up(self):
        self.assertEqual(collect.glance.HOW["plan_overlap"], "heads_up")


DAY = 86400


class TempRepo(unittest.TestCase):
    """A temp git repo with a main and origin/main, and what lands branches into it as tools/land.sh does (no tests of its own)."""

    ENV = dict(os.environ, GIT_AUTHOR_NAME="t", GIT_AUTHOR_EMAIL="t@t", GIT_COMMITTER_NAME="t", GIT_COMMITTER_EMAIL="t@t")
    BASE = collect.parse_time("2026-12-01T12:00:00Z")

    def setUp(self):
        self.tmp = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.tmp, True)
        self.repo = os.path.join(self.tmp, "repo")
        os.makedirs(self.repo)
        self.clock = self.BASE
        self.git("init", "-q", "-b", "main")
        self.write("HANDOFF.md", "# Handoff\n")
        self.write("PROGRESS.md", "# Progress\n")
        self.git("add", "-A")
        self.git("commit", "-q", "-m", "base", when=self.BASE - 30 * DAY)
        self.base = self.git("rev-parse", "HEAD").strip()
        self.update()

    def git(self, *args, when=None):
        env = dict(self.ENV, GIT_COMMITTER_DATE="@%d +0000" % when, GIT_AUTHOR_DATE="@%d +0000" % when) if when else self.ENV
        return subprocess.run(["git", "-C", self.repo, *args], check=True, env=env, capture_output=True, text=True).stdout

    def write(self, name, text):
        path = os.path.join(self.repo, name)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w") as handle:
            handle.write(text)

    def update(self):
        self.git("update-ref", "refs/remotes/origin/main", "HEAD")

    def land(self, slug, title, files=None, when=None, remove=()):
        """A branch of one commit (the files, a dict of path to text) merged into main with `git merge --no-ff`, as tools/land.sh does."""
        self.clock += 3600
        when = when or self.clock
        self.git("checkout", "-q", "-b", slug)
        for name, text in (files or {"x/%s.txt" % slug: slug}).items():
            self.write(name, text)
        self.git("add", "-A")
        self.git("commit", "-q", "-m", title, when=when)
        for name in remove:
            self.git("rm", "-q", name)
            self.git("commit", "-q", "-m", "remove " + name, when=when)
        self.git("checkout", "-q", "main")
        self.git("merge", "-q", "--no-ff", "-m", "Merge %s: %s: %s" % (slug, slug, title), slug, when=when)
        self.update()
        return self.git("rev-parse", "HEAD").strip()

    def run_line(self, sha, result="ok", suite="all", when="2026-12-02T10:00:00Z"):
        return json.dumps({"tool": "ci", "suite": suite, "result": result, "time": when, "sha": sha})

    def posted(self, sha, text="Full test run passed in 23 min", kind="full-ci", when="2026-12-03T10:00:00Z"):
        return json.dumps({"time": when, "machine": "omen", "kind": kind, "text": text, "hash": sha})

    def green(self, runs=(), inbox=()):
        return collect.last_green_ci(self.repo, list(runs), list(inbox))


class MergeEvidence(TempRepo):
    """Every merge on main, the last green full run and each merge's test and client-look evidence (mission-merge-evidence), in a temp repo."""

    def test_a_merge_before_the_green_run_is_green_and_one_after_is_waiting(self):
        first = self.land("first-one", "Ships, the first")
        second = self.land("second-one", "Ships, the second")
        third = self.land("third-one", "Ships, the third")
        found = self.green(runs=[self.run_line(second)])
        self.assertEqual((found["sha"], found["source"]), (second, "run log"))
        sets = collect.ci_sets(self.repo, second, third)
        self.assertEqual(sets["waiting"], [third])
        self.assertIn(first, sets["green"])
        self.assertIn(second, sets["green"])
        merges = [{"sha": sha[:9]} for sha in (third, second, first)]
        collect.collect_merge_evidence(self.repo, merges, found)
        self.assertEqual([m["evidence"]["ci"] for m in merges], ["waiting", "green", "green"])
        self.assertEqual(merges[0]["evidence"]["title"], "Ships, the third")

    def test_the_bold_handoff_line_is_read_through_ci_due(self):
        tip = self.land("one", "Ships, one")
        self.write("HANDOFF.md", "**Full CI** last ran green on %s (the Omen)\n" % tip[:9])
        self.git("add", "-A")
        self.git("commit", "-q", "-m", "handoff", when=self.clock + 60)
        self.update()
        found = self.green()
        self.assertEqual((found["sha"], found["source"]), (tip, "handoff"))

    def test_a_handoff_hash_newer_than_the_run_log_record_wins(self):
        older = self.land("one", "Ships, one")
        newer = self.land("two", "Ships, two")
        self.write("HANDOFF.md", "**Full CI** last ran green on %s\n" % newer)
        self.git("add", "-A")
        self.git("commit", "-q", "-m", "handoff", when=self.clock + 60)
        self.update()
        self.assertEqual(self.green(runs=[self.run_line(older)])["source"], "handoff")
        # the other way round: the run log holds the newer commit
        self.assertEqual(self.green(runs=[self.run_line(self.git("rev-parse", "HEAD").strip())])["source"], "run log")

    def test_a_posted_green_run_newer_than_both_wins_and_a_red_one_never_does(self):
        older = self.land("one", "Ships, one")
        newest = self.land("two", "Ships, two")
        self.assertEqual(self.green(runs=[self.run_line(older)], inbox=[self.posted(newest)])["source"], "inbox")
        failed = self.posted(newest, text="Full test run failed in 23 min: aeronautics")
        found = self.green(runs=[self.run_line(older)], inbox=[failed])
        self.assertEqual((found["sha"], found["source"]), (older, "run log"))
        self.assertEqual(found["last_red"]["sha"], newest)
        self.assertEqual(found["last_red"]["source"], "inbox")
        self.assertIsNone(self.green(inbox=[failed]))
        # an older green post than the run log's record loses to it
        self.assertEqual(self.green(runs=[self.run_line(newest)], inbox=[self.posted(older)])["source"], "run log")

    def test_a_hash_that_is_not_on_main_never_counts(self):
        self.land("one", "Ships, one")
        self.git("checkout", "-q", "-b", "side")
        self.write("side.txt", "x")
        self.git("add", "-A")
        self.git("commit", "-q", "-m", "side", when=self.clock + 10)
        side = self.git("rev-parse", "HEAD").strip()
        self.git("checkout", "-q", "main")
        self.assertIsNone(self.green(inbox=[self.posted(side)]))
        self.assertIsNone(self.green(runs=[self.run_line(side)]))
        self.assertIsNone(self.green(runs=[self.run_line("0123456789abcdef0123")]))

    def test_a_run_that_skipped_the_restart_tests_or_a_partial_post_never_counts(self):
        tip = self.land("one", "Ships, one")
        self.assertIsNone(self.green(runs=[self.run_line(tip, suite="all-no-restart")]))
        self.assertIsNone(self.green(inbox=[self.posted(tip, text="Partial test run (no restart tests) passed in 15 min", kind="ci-partial")]))
        self.assertIsNone(self.green(runs=[self.run_line(tip, result="fail")]))

    def test_a_note_with_a_client_look_line_is_seen(self):
        tip = self.land("hud-bit", "UI, the bit", {"docs/progress/hud-bit.md": "## Title\n- Client look: the bar shows it\n",
                                                   "src/main/java/a/b/client/hud/Bit.java": "x"})
        merge = {"sha": tip, "time": self.clock}
        self.assertEqual(collect.looked(self.repo, merge, "hud-bit"), "seen")

    def test_a_note_that_says_not_seen_is_not_seen_and_a_silent_one_with_player_text_is_missing(self):
        quiet = self.land("quiet", "UI, quiet", {"docs/progress/quiet.md": "- Not seen in a client: nothing to see\n"})
        missing = self.land("missing", "UI, missing", {"docs/progress/missing.md": "- none\n", "src/main/resources/assets/x/lang/en_us.json": "{}"})
        plain = self.land("plain", "Tools, plain", {"docs/progress/plain.md": "- none\n", "tools/a.py": "x"})
        self.assertEqual(collect.looked(self.repo, {"sha": quiet, "time": self.clock}, "quiet"), "not seen")
        self.assertEqual(collect.looked(self.repo, {"sha": missing, "time": self.clock}, "missing"), "missing")
        self.assertEqual(collect.looked(self.repo, {"sha": plain, "time": self.clock}, "plain"), "n/a")

    def test_the_last_version_of_a_note_the_fold_deleted_is_read_from_the_branch(self):
        tip = self.land("folded", "UI, folded", {"docs/progress/folded.md": "- Client look: seen\n", "tools/a.py": "x"}, remove=["docs/progress/folded.md"])
        self.assertEqual(collect.looked(self.repo, {"sha": tip, "time": self.clock}, "folded"), "seen")

    def test_a_ship_fold_merge_whose_note_is_only_in_progress_md_is_seen(self):
        heading = "## The title (2026-12-04, foldme)\n- Client look: seen in the client\n## Other (2026-12-04, other)\n- nothing\n"
        tip = self.land("foldme", "UI, foldme", {"PROGRESS.md": "# Progress\n" + heading})
        other = self.land("other", "UI, other", {"x/o.txt": "o", "src/main/java/a/client/screen/S.java": "x"})
        self.assertEqual(collect.looked(self.repo, {"sha": tip, "time": self.clock}, "foldme"), "seen")
        # the fold's lines under another slug's heading are not this slug's
        self.assertEqual(collect.looked(self.repo, {"sha": other, "time": self.clock}, "other"), "missing")

    def test_a_merge_before_the_rule_is_not_applicable(self):
        tip = self.land("old", "UI, old", {"src/main/java/a/client/hud/H.java": "x"}, when=collect.parse_time("2026-11-01T10:00:00Z"))
        self.assertEqual(collect.looked(self.repo, {"sha": tip, "time": collect.parse_time("2026-11-01T10:00:00Z")}, "old"), "n/a")

    def test_player_text_follows_ships_file_rules(self):
        self.assertTrue(collect.player_text(["src/main/resources/assets/void_reclaimer/lang/en_us.json"]))
        self.assertTrue(collect.player_text(["src/main/java/com/voidreclaimer/datagen/ModLangProvider.java"]))
        self.assertTrue(collect.player_text(["src/main/java/com/voidreclaimer/client/hold/HoldLine.java"]))
        self.assertTrue(collect.player_text(["src/main/java/com/voidreclaimer/client/screen/a/B.java"]))
        self.assertFalse(collect.player_text(["src/main/java/com/voidreclaimer/client/render/R.java", "tools/a.py", "docs/progress/x.md"]))

    def test_two_collects_on_one_sha_make_one_log_call(self):
        self.land("one", "Ships, one")
        calls, real = [], collect.git_checked

        def counting(repo, *args):
            calls.append(args)
            return real(repo, *args)
        collect.git_checked = counting
        try:
            first = collect.merge_log(self.repo)
            second = collect.merge_log(self.repo)
            logs = [args for args in calls if args[0] == "log"]
            self.land("two", "Ships, two")
            third = collect.merge_log(self.repo)
        finally:
            collect.git_checked = real
        self.assertEqual(len(logs), 1)
        self.assertIs(first, second)
        self.assertEqual([m["slug"] for m in third["merges"]], ["two", "one"])
        self.assertEqual(third["by_slug"]["one"]["title"], "Ships, one")

    def test_the_log_gives_each_merge_its_plain_title_and_the_slug_map(self):
        self.land("one-thing", "Ships, the helm, see one-thing for more")
        log = collect.merge_log(self.repo)
        self.assertEqual(log["merges"][0]["title"], "Ships, the helm, see for more")
        self.assertEqual(log["slugs"], {"one-thing"})

    def test_the_snapshot_reads_the_last_green_run_and_the_waiting_merges(self):
        tip = self.land("one", "Ships, one")
        self.land("two", "Ships, two")
        common = os.path.join(self.repo, ".git")
        with open(os.path.join(common, "void-reclaimer-runs.jsonl"), "w") as handle:
            handle.write(self.run_line(tip) + "\n")
        sources = collect.Sources()
        found = collect.collect_last_green(self.repo, sources)
        self.assertEqual((found["sha"], found["waiting"]["count"]), (tip, 1))
        self.assertIn("The last full test run passed on", found["text"])
        self.assertTrue(sources.as_dict()["last_full_ci"]["ok"])
        health = collect.glance.ci_health(None, "", found)
        self.assertEqual((health["passed"], health["green"]["waiting"]), (True, 1))
        self.assertEqual(health["green"]["text_waiting"], "1 merge waiting for the next full test run")


    # ---- the plans' PRs and their stages (mission-plan-stages) ----

    def plan_file(self, name, prs, folder="demo-plan-1204"):
        audit = os.path.join(self.tmp, "audit")
        os.makedirs(os.path.join(audit, folder), exist_ok=True)
        path = os.path.join(audit, folder, name + "-plan-final.json")
        with open(path, "w") as handle:
            json.dump({"prs": prs}, handle)
        return audit

    def test_a_pr_landed_days_ago_keeps_its_sha_and_ci_stage_past_the_pages_last_fifteen(self):
        old = self.land("old-one", "Ships, the old one", when=self.BASE - 5 * DAY)
        for number in range(17):
            self.land("filler-%d" % number, "Ships, filler %d" % number)
        tip = self.land("last-green", "Ships, the last green")
        late = self.land("late-one", "Ships, after the green run")
        audit = self.plan_file("demo", [{"slug": "old-one", "order": 1, "title": "The old one", "playerText": [], "change": ["z/Z.java"]},
                                        {"slug": "late-one", "order": 2, "title": "The late one"},
                                        {"slug": "not-yet", "order": 3, "title": "Not yet", "dependsOn": ["late-one"],
                                         "change": ["a/A.java (the helm)"], "create": ["b/B.java"]}])
        found = self.green(runs=[self.run_line(tip)])
        self.assertGreater(len(collect.merge_log(self.repo)["merges"]), 15)
        plans = collect.collect_plans(self.repo, audit, green=found)
        self.assertEqual(len(plans), 1)
        by_slug = {pr["slug"]: pr for pr in plans[0]["prs"]}
        self.assertEqual((by_slug["old-one"]["sha"], by_slug["old-one"]["ci"]), (old[:9], "green"))
        self.assertEqual(by_slug["old-one"]["landed_at"], collect.iso(self.BASE - 5 * DAY))
        self.assertEqual((by_slug["late-one"]["sha"], by_slug["late-one"]["ci"]), (late[:9], "waiting"))
        self.assertEqual((by_slug["not-yet"]["sha"], by_slug["not-yet"]["ci"], by_slug["not-yet"]["look"]), (None, None, None))
        self.assertEqual(by_slug["not-yet"]["depends_on"], ["late-one"])
        self.assertEqual((by_slug["old-one"]["files"], by_slug["not-yet"]["files"]), ([], ["b/B.java", "a/A.java"]),
                         "the paths of a PR that has not landed are carried whole; a landed PR's are not")
        self.assertEqual(by_slug["old-one"]["stages"], {"planned": True, "in_lane": True, "landed": True, "ci": True, "looked": True},
                         "a landed PR with no player text owes no look")
        self.assertEqual(by_slug["late-one"]["stages"]["ci"], False)
        self.assertEqual(by_slug["not-yet"]["stages"], {"planned": True, "in_lane": False, "landed": False, "ci": False, "looked": False})
        self.assertEqual((plans[0]["landed"], plans[0]["total"]), (2, 3))

    def test_the_ci_stage_is_set_afterwards_when_the_green_run_is_known_later(self):
        tip = self.land("one-pr", "Ships, one")
        audit = self.plan_file("demo", [{"slug": "one-pr", "playerText": []}])
        plans = collect.collect_plans(self.repo, audit)
        self.assertEqual(plans[0]["prs"][0]["ci"], "unknown")
        collect.restage_ci(self.repo, plans, self.green(runs=[self.run_line(tip)]))
        self.assertEqual((plans[0]["prs"][0]["ci"], plans[0]["prs"][0]["stages"]["ci"]), ("green", True))
        self.land("two-pr", "Ships, two")
        collect.restage_ci(self.repo, plans, self.green(runs=[self.run_line(tip)]))
        self.assertEqual(plans[0]["prs"][0]["ci"], "green", "a merge after the green run leaves an earlier one green")

    def test_the_look_stage_follows_the_note_and_a_silent_player_text_pr_is_still_to_look(self):
        self.land("seen-pr", "UI, seen", {"docs/progress/seen-pr.md": "- Client look: the bar\n", "src/main/java/a/client/hud/B.java": "x"})
        self.land("silent-pr", "UI, silent", {"docs/progress/silent-pr.md": "- none\n", "src/main/java/a/client/hud/C.java": "x"})
        self.land("tool-pr", "Tools, plain", {"tools/a.py": "x"})
        audit = self.plan_file("demo", [{"slug": "seen-pr", "playerText": ["x"]}, {"slug": "silent-pr", "playerText": ["y"]}, {"slug": "tool-pr"}])
        plan = collect.collect_plans(self.repo, audit)[0]
        self.assertEqual([pr["look"] for pr in plan["prs"]], ["seen", "missing", "n/a"])
        self.assertEqual([pr["stages"]["looked"] for pr in plan["prs"]], [True, False, True])
        self.assertEqual([pr["player_text"] for pr in plan["prs"]], [True, True, False])
        health = glance.plan_health(plan, [])
        self.assertEqual(health["counts"], {"planned": 3, "in_lane": 3, "landed": 3, "ci": 0, "looked": 2, "to_look": 1})

    def test_a_server_pr_whose_note_says_not_seen_owes_no_look_and_a_player_text_one_does(self):
        self.land("server-pr", "Ships, a server rule", {"docs/progress/server-pr.md": "- Not seen in a client: no player text\n",
                                                        "src/main/java/a/ship/S.java": "x"})
        self.land("hud-pr", "UI, a bar", {"docs/progress/hud-pr.md": "- Not seen in a client: later\n", "src/main/java/a/client/hud/H.java": "x"})
        self.land("unsaid-pr", "UI, unsaid", {"docs/progress/unsaid-pr.md": "- Not seen in a client: later\n",
                                              "src/main/java/a/client/hud/U.java": "x"})
        audit = self.plan_file("demo", [{"slug": "server-pr", "playerText": []}, {"slug": "hud-pr", "playerText": ["the bar"]},
                                        {"slug": "unsaid-pr", "playerText": []}])
        plan = collect.collect_plans(self.repo, audit)[0]
        self.assertEqual([pr["look"] for pr in plan["prs"]], ["not seen"] * 3)
        self.assertEqual([pr["needs_look"] for pr in plan["prs"]], [False, True, True], "the plan's word, or the merge's own files")
        self.assertEqual([pr["stages"]["looked"] for pr in plan["prs"]], [True, False, False])
        health = glance.plan_health(plan, [])
        self.assertEqual((health["counts"]["looked"], health["counts"]["to_look"]), (1, 2))
        self.assertEqual(health["counts"]["looked"] + health["counts"]["to_look"], health["counts"]["landed"])
        server_only = dict(plan, prs=plan["prs"][:1])
        self.assertEqual(glance.plan_health(server_only, [])["counts"]["to_look"], 0)

    def test_the_plan_is_keyed_by_its_folder_stem_not_its_display_name(self):
        self.land("one-pr", "Ships, one")
        audit = self.plan_file("zz", [{"slug": "one-pr"}], folder="some-plan-1204")
        plan = collect.collect_plans(self.repo, audit)[0]
        self.assertEqual(plan["key"], "some-plan-1204")
        self.assertEqual(plan["name"], "zz-plan-final", "the display name is the file's, and is not the key")
        health = glance.plan_health(plan, [])
        self.assertEqual((health["key"], health["name"]), ("some-plan-1204", "Some plan"))
        self.assertEqual(glance.plan_health({"file": "/a/b-plan-1204/x-plan-final.json", "name": "x"}, [])["key"], "b-plan-1204")

    def test_a_plan_with_neither_player_text_field_records_a_warning_the_page_can_say(self):
        self.land("one-pr", "Ships, one")
        audit = self.plan_file("demo", [{"slug": "one-pr", "files": ["a.py"]}])
        sources = collect.Sources()
        plan = collect.collect_plans(self.repo, audit, sources)[0]
        self.assertEqual(len(plan["warnings"]), 1)
        self.assertEqual(glance.plan_health(plan, [])["warnings"], plan["warnings"])
        self.assertIn(plan["warnings"][0], list(sources.as_dict().values())[0]["detail"])

    def test_a_pr_a_live_work_folder_holds_is_in_a_lane_until_it_lands(self):
        self.land("done-pr", "Ships, done")
        audit = self.plan_file("demo", [{"slug": "done-pr", "title": "Done one", "playerText": []},
                                        {"slug": "busy-pr", "title": "Busy, in a lane", "playerText": []},
                                        {"slug": "idle-pr", "title": "Idle", "playerText": []}])
        plan = collect.collect_plans(self.repo, audit)[0]
        live = [{"slug": "busy-pr", "live": True}, {"slug": "idle-pr", "live": False}, {"slug": "done-pr", "live": True}]
        health = glance.plan_health(plan, live)
        self.assertEqual((health["counts"]["in_lane"], health["counts"]["landed"], health["counts"]["planned"]), (2, 1, 3))
        self.assertEqual(health["working_now"], ["Busy, in a lane"], "a landed PR is not working now, an idle tree holds nothing")
        for value in health["counts"].values():
            self.assertIsInstance(value, int)
        self.assertNotIn("percent", " ".join(health))

    def test_a_plan_with_no_pr_records_still_counts_what_landed(self):
        health = glance.plan_health({"name": "old", "landed": 4, "total": 9}, [])
        self.assertEqual((health["counts"]["planned"], health["counts"]["landed"], health["counts"]["in_lane"]), (9, 4, 0))


SHIP = "src/main/java/com/voidreclaimer/ship/"
CC = "src/main/java/com/voidreclaimer/compat/cc/"
BODY = "src/main/java/com/voidreclaimer/body/"


class SectionsCollect(TempRepo):
    """What landed in each section and what is being worked on (mission-sections-collect), in a temp repo with the real section map."""

    def collect(self, live=(), plans=(), green=None, **more):
        sources = collect.Sources()
        pipe = {"green": green, "plans": list(plans)}
        found = collect.collect_sections(self.repo, pipe, list(live), self.clock + 3600, sources, **more)
        self.sources = sources.as_dict()
        return found

    def rename(self, slug, old, new, title):
        """A merge that only renames a file: the same text under another name."""
        self.clock += 3600
        self.git("checkout", "-q", "-b", slug)
        os.makedirs(os.path.dirname(os.path.join(self.repo, new)), exist_ok=True)
        self.git("mv", old, new)
        self.git("commit", "-q", "-m", title, when=self.clock)
        self.git("checkout", "-q", "main")
        self.git("merge", "-q", "--no-ff", "-m", "Merge %s: %s: %s" % (slug, slug, title), slug, when=self.clock)
        self.update()

    def bulk(self, count):
        """`count` merges made at once with git fast-import (one commit and one merge each, a file of its own under body/)."""
        tip = self.git("rev-parse", "HEAD").strip()
        lines, last = [], tip
        for number in range(count):
            when = self.clock + 60 * (number + 1)
            for ref, parent, extra in (("refs/heads/b%d" % number, last, None), ("refs/heads/main", None, number)):
                message = "Add body part %d" % number if extra is None else "Merge bulk-%d: bulk-%d: Body part %d" % (number, number, number)
                lines += ["commit " + ref, "mark :%d" % (number * 2 + (1 if extra is None else 2)),
                          "committer t <t@t> %d +0000" % when, "data %d" % len(message), message]
                lines.append("from " + (parent if extra is None else last))
                if extra is not None:
                    lines.append("merge :%d" % (number * 2 + 1))
                lines += ["M 100644 inline %sP%d.java" % (BODY, number), "data 1", "x"]
                lines.append("")
            last = ":%d" % (number * 2 + 2)
        subprocess.run(["git", "-C", self.repo, "fast-import", "--quiet", "--force"], input="\n".join(lines) + "\n", text=True, check=True, env=self.ENV)
        self.git("reset", "-q", "--hard", "main")
        self.clock += 60 * (count + 1)
        self.update()

    def test_each_section_counts_its_merges_and_a_cc_or_perf_file_is_a_tag(self):
        self.land("ship-one", "Added the helm", {SHIP + "A.java": "a"})
        self.land("ship-two", "Added the keel", {SHIP + "B.java": "b", CC + "ShipPeripheral.java": "c"})
        self.land("ship-three", "Added the sail", {SHIP + "C.java": "c", SHIP + "SailBench.java": "d"})
        self.land("body-one", "Added a hull", {BODY + "A.java": "a"})
        found = self.collect()
        self.assertTrue(found["ok"], found["error"])
        by = found["by_id"]
        self.assertEqual((by["ships"]["landed_30d"], by["body"]["landed_30d"]), (3, 1))
        self.assertEqual((by["cc"]["landed_30d"], by["perf"]["landed_30d"]), (1, 1), "a merge counts in its own section and in each tag")
        self.assertEqual(by["cc"]["landed"][0]["shared_with"], ["ships"])
        self.assertEqual(by["cc"]["landed"][0]["primary"], "ships")
        self.assertEqual(by["ships"]["landed"][0]["tags"], ["perf"])
        self.assertEqual([row["title"] for row in by["ships"]["landed"]], ["Added the sail", "Added the keel", "Added the helm"], "newest first")
        self.assertEqual(by["ships"]["landed"][0]["how"], "paths")
        self.assertEqual(by["ships"]["last_landed_at"], by["ships"]["landed"][0]["time"])
        self.assertEqual(by["world"]["landed_30d"], 0)
        self.assertIsNone(by["world"]["last_landed_at"])
        self.assertEqual((by["ships"]["world"], by["held"]["world"], by["tooling"]["world"]), ("ships", "bodies", "none"),
                         "each section's showcase world, 'none' for none (mission-section-worlds)")

    def test_an_all_rename_merge_is_a_move_and_not_landed_work(self):
        self.land("ship-one", "Added the helm", {SHIP + "A.java": "text of the helm\n" * 5})
        self.rename("ship-move", SHIP + "A.java", SHIP + "helm/A.java", "Moved the helm")
        by = self.collect()["by_id"]
        self.assertEqual((by["ships"]["landed_30d"], by["ships"]["moves_30d"]), (1, 1))
        self.assertEqual([row["title"] for row in by["ships"]["landed"]], ["Added the helm"])

    def test_the_window_has_no_cap_on_the_number_of_merges(self):
        self.bulk(430)
        found = self.collect()
        self.assertEqual(found["by_id"]["body"]["landed_30d"], 430)
        self.assertEqual(len(found["by_id"]["body"]["landed"]), collect.SECTION_ROWS, "only the list is cut, never the count")

    def test_a_merge_older_than_the_window_does_not_count(self):
        self.land("old-body", "Added an old hull", {BODY + "O.java": "o"}, when=self.BASE - 20 * DAY)
        self.land("new-body", "Added a new hull", {BODY + "N.java": "n"})
        by = self.collect()["by_id"]
        self.assertEqual(by["body"]["landed_30d"], 2)
        self.clock = self.BASE + 40 * DAY
        self.assertEqual(self.collect()["by_id"]["body"]["landed_30d"], 0)

    def test_the_seven_day_count_is_the_short_window(self):
        self.land("old-body", "Added an old hull", {BODY + "O.java": "o"}, when=self.BASE - 20 * DAY)
        self.land("new-body", "Added a new hull", {BODY + "N.java": "n"})
        body = self.collect()["by_id"]["body"]
        self.assertEqual((body["landed_7d"], body["landed_30d"]), (1, 2))

    def test_an_unchanged_sha_is_a_cache_hit_and_a_new_one_reads_only_what_came_after(self):
        self.land("body-one", "Added a hull", {BODY + "A.java": "a"})
        calls = []
        real = collect.git_checked

        def spy(repo, *args):
            if "--name-status" in args:
                calls.append(args)
            return real(repo, *args)
        collect.git_checked = spy
        self.addCleanup(setattr, collect, "git_checked", real)
        collect._SECTION_LOG.pop(self.repo, None)
        first = self.collect()
        self.assertEqual(len(calls), 1)
        self.assertEqual(self.collect()["rev"], first["rev"])
        self.assertEqual(len(calls), 1, "the same sha of origin/main reads nothing again")
        self.land("body-two", "Added a limb", {BODY + "B.java": "b"})
        again = self.collect()
        self.assertEqual(len(calls), 2)
        self.assertIn("..", calls[1][1], "only the merges after the held sha are read")
        self.assertEqual(again["by_id"]["body"]["landed_30d"], 2)
        self.assertNotEqual(again["rev"], first["rev"])

    SHIPS_DOC = "docs/design/ships-and-stations.md"
    HOLD = "src/main/java/com/voidreclaimer/space/hold/"

    def ship_merges(self, untouched, touched, first=0):
        """`untouched` ship code merges that leave the design notes alone and `touched` that change them (a code file and the notes in one merge)."""
        for number in range(first, first + untouched):
            self.land("ship-u%d" % number, "Ships, change %d" % number, {SHIP + "U%d.java" % number: "u", "docs/progress/ship-u%d.md" % number: "n"})
        for number in range(first, first + touched):
            self.land("ship-t%d" % number, "Ships, noted %d" % number, {SHIP + "T%d.java" % number: "t", self.SHIPS_DOC: "doc %d" % number})

    def doc_check(self, sid="ships", **more):
        return self.collect(**more)["by_id"][sid]["doc_check"]

    def test_the_design_notes_of_a_section_are_checked_against_its_last_20_code_merges(self):
        self.ship_merges(14, 6)
        found = self.doc_check()
        self.assertEqual((found["merges"], found["untouched"], found["window"], found["limit"]), (20, 14, 20, 14))
        self.assertTrue(found["stale"], "14 of 20 reaches the default limit of 14")
        limits = lambda limit: dict(collect.glance.DEFAULTS, doc_stale_untouched=limit)
        self.assertTrue(self.doc_check(limits=limits(12))["stale"])
        self.assertFalse(self.doc_check(limits=limits(15))["stale"])
        self.assertFalse(self.doc_check(limits=limits(15))["untouched"] != 14, "the count does not depend on the limit")

    def test_a_merge_of_only_notes_or_moved_files_is_no_code_merge(self):
        self.ship_merges(2, 1)
        before = self.doc_check()
        self.land("notes-only", "Ships, a note", {self.SHIPS_DOC: "more", "docs/progress/notes-only.md": "n", "docs/design/other.md": "x"})
        self.land("ship-moved-in", "Ships, a file", {SHIP + "Old.java": "same text\n" * 5})
        self.rename("ship-moved", SHIP + "Old.java", SHIP + "New.java", "Ships, move a file")
        after = self.doc_check()
        self.assertEqual((before["merges"], before["untouched"]), (3, 2))
        self.assertEqual((after["merges"], after["untouched"]), (4, 3), "only the one real code merge (the file's first landing) was added: the notes-only merge and the rename are not")

    def test_a_merge_with_code_and_notes_counts_as_touched(self):
        self.land("both", "Ships, code and notes", {SHIP + "Both.java": "b", self.SHIPS_DOC: "doc"})
        self.land("code", "Ships, only code", {SHIP + "Code.java": "c"})
        found = self.doc_check()
        self.assertEqual((found["merges"], found["untouched"]), (2, 1))

    def test_a_section_with_no_design_notes_gets_no_check(self):
        self.land("perf-one", "Framecost, a bench", {"src/main/java/com/voidreclaimer/perf/Bench.java": "x"})
        found = self.collect()
        self.assertIsNone(found["by_id"]["perf"]["doc_check"])
        self.assertIsNone(found["by_id"]["other"]["doc_check"])
        self.assertIsNotNone(found["by_id"]["ships"]["doc_check"])

    def test_a_note_two_sections_share_counts_for_a_merge_of_either_only_where_the_merge_is_its_own(self):
        for number in range(3):
            self.land("held-%d" % number, "Held, change %d" % number, {self.HOLD + "H%d.java" % number: "h"})
        self.land("ships-noted", "Ships, noted", {SHIP + "Noted.java": "s", self.SHIPS_DOC: "shared"})
        found = self.collect()["by_id"]
        self.assertEqual((found["held"]["doc_check"]["merges"], found["held"]["doc_check"]["untouched"]), (3, 3),
                         "a ships merge that changed the shared note neither counts for Held nor makes its merges touched")
        self.assertEqual((found["ships"]["doc_check"]["merges"], found["ships"]["doc_check"]["untouched"]), (1, 0))
        self.land("held-noted", "Held, noted", {self.HOLD + "Noted.java": "h", self.SHIPS_DOC: "shared again"})
        found = self.collect()["by_id"]
        self.assertEqual((found["held"]["doc_check"]["merges"], found["held"]["doc_check"]["untouched"]), (4, 3), "a held merge that changes it is touched")

    def test_an_area_note_counts_as_its_own_sections_notes_only(self):
        self.land("dock-note", "Ships, a rule", {SHIP + "dock/Rule.java": "r", SHIP + "dock/CLAUDE.md": "rule"})
        self.land("hold-note", "Held, a rule", {self.HOLD + "Rule.java": "r", self.HOLD + "CLAUDE.md": "rule"})
        found = self.collect()["by_id"]
        self.assertEqual((found["ships"]["doc_check"]["merges"], found["ships"]["doc_check"]["untouched"]), (1, 0),
                         "a CLAUDE.md the map places in the section is its note though the section does not list it")
        self.assertEqual((found["held"]["doc_check"]["merges"], found["held"]["doc_check"]["untouched"]), (1, 0))
        self.land("ship-other", "Ships, other", {SHIP + "Other.java": "o", self.HOLD + "CLAUDE.md": "rule two"})
        found = self.collect()["by_id"]
        self.assertEqual((found["ships"]["doc_check"]["merges"], found["ships"]["doc_check"]["untouched"]), (2, 1),
                         "another area's CLAUDE.md is no note of the ships section")

    def test_a_merge_tagged_for_a_second_section_touches_that_sections_notes_only_by_its_own_note(self):
        self.land("ship-cc", "Ships, with a peripheral", {SHIP + "A.java": "a", SHIP + "B.java": "b", CC + "P.java": "p", self.SHIPS_DOC: "z"})
        found = self.collect()["by_id"]
        self.assertEqual(found["cc"]["landed"][0]["slug"], "ship-cc", "the merge is tagged for CC")
        self.assertEqual((found["ships"]["doc_check"]["merges"], found["ships"]["doc_check"]["untouched"]), (1, 0))
        self.assertEqual((found["cc"]["doc_check"]["merges"], found["cc"]["doc_check"]["untouched"]), (1, 1),
                         "it changed the ships note, which is no note of CC")
        self.land("ship-cc-note", "Ships, with a peripheral note", {SHIP + "C.java": "a", SHIP + "D.java": "b", CC + "Q.java": "p", "docs/CC_PERIPHERALS.md": "z"})
        found = self.collect()["by_id"]
        self.assertEqual((found["ships"]["doc_check"]["merges"], found["ships"]["doc_check"]["untouched"]), (2, 1))
        self.assertEqual((found["cc"]["doc_check"]["merges"], found["cc"]["doc_check"]["untouched"]), (2, 1))

    def test_only_the_newest_20_code_merges_are_counted_and_the_limit_is_in_the_rev(self):
        self.ship_merges(0, 5)
        self.ship_merges(20, 0, first=100)
        found = self.collect()
        self.assertEqual((found["by_id"]["ships"]["doc_check"]["merges"], found["by_id"]["ships"]["doc_check"]["untouched"]), (20, 20))
        again = self.collect(limits=dict(collect.glance.DEFAULTS, doc_stale_untouched=3))
        self.assertNotEqual(again["rev"], found["rev"], "a new limit changes the answer, so it changes the rev")

    def test_a_broken_map_gives_ok_false_an_empty_summary_and_a_source_that_says_so(self):
        bad = os.path.join(self.tmp, "sections.json")
        with open(bad, "w") as handle:
            handle.write("{ not json")
        found = self.collect(map_path=bad)
        self.assertFalse(found["ok"])
        self.assertEqual((found["by_id"], found["unplaced"], found["rev"]), ({}, [], None))
        self.assertFalse(self.sources["sections"]["ok"])
        self.assertIn("map", self.sources["sections"]["error"])
        self.assertEqual(glance.section_view(found), {"sections": [], "sections_unplaced": [], "sections_rev": None, "sections_next": None,
                                                      "sections_any_area": None, "sections_aliases": {}, "sections_worlds": {}})
        self.assertEqual(glance.section_view(None)["sections"], [])

    def test_a_good_read_is_a_good_source(self):
        self.land("body-one", "Added a hull", {BODY + "A.java": "a"})
        self.collect()
        self.assertTrue(self.sources["sections"]["ok"])
        self.assertIn("1 merges", self.sources["sections"]["detail"])

    def tree(self, name, files, live=True, slug=None):
        return {"tree": name, "branch": slug or name, "slug": slug or name, "files": files, "agents": ["a1"], "live": live, "label": "Work in " + name}

    def pr(self, slug, files, landed=False, deps=()):
        return {"slug": slug, "title": "Plan " + slug.replace("-", " "), "order": 1, "files": files, "landed": landed, "depends_on": list(deps),
                "stages": {}}

    def test_every_live_entry_is_placed_or_not_placed(self):
        live = [self.tree("w1", [SHIP + "A.java"]), self.tree("w2", []), self.tree("w3", ["docs/progress/x.md"]),
                self.tree("w4", [], slug="plan-one"), self.tree("w5", [BODY + "A.java"], live=False)]
        plan = {"name": "p", "key": "p", "file": "/nowhere", "prs": [self.pr("plan-one", [CC + "X.java"])]}
        found = self.collect(live=live, plans=[plan])
        placed = {item["tree"] for entry in found["by_id"].values() for item in entry["live"]}
        unplaced = {item["tree"] for item in found["unplaced"]}
        self.assertEqual(placed, {"w1", "w4"})
        self.assertEqual(unplaced, {"w2", "w3"})
        self.assertEqual(placed | unplaced, {item["tree"] for item in live if item["live"]}, "a folder that is not live is neither")
        self.assertEqual({item["tree"]: item["why"] for item in found["unplaced"]},
                         {"w2": "has changed nothing the map reads yet", "w3": "has changed only files the map ignores"})
        self.assertEqual([item["tree"] for item in found["by_id"]["cc"]["live"]], ["w4"], "a plan PR's own paths place its folder")
        self.assertEqual([item["tree"] for item in found["by_id"]["ships"]["live"]], ["w1"])

    def test_the_rev_ignores_idle_times_and_follows_the_work(self):
        live = [self.tree("w1", [SHIP + "A.java"])]
        first = self.collect(live=live)["rev"]
        busy = [dict(live[0], idle_s=999, agents=["a1", "a2"], label="Another words")]
        self.assertEqual(self.collect(live=busy)["rev"], first, "an idle time or a label is not in it")
        self.assertNotEqual(self.collect(live=[dict(live[0], files=[SHIP + "A.java", SHIP + "B.java"])])["rev"], first)
        self.assertNotEqual(self.collect()["rev"], first)

    def test_the_rev_follows_a_newer_failed_run_and_the_day(self):
        self.land("body-one", "Added a hull", {BODY + "A.java": "a"})
        green = {"sha": "a" * 40, "time": "2026-12-01T00:00:00Z", "last_red": None}
        first = self.collect(green=green)["rev"]
        self.assertEqual(self.collect(green=dict(green))["rev"], first, "the same answer keeps its rev")
        red = dict(green, last_red={"sha": "b" * 40, "time": "2026-12-02T00:00:00Z", "source": "run log"})
        self.assertNotEqual(self.collect(green=red)["rev"], first, "a newer failed run changes what the panel says")
        pipe = {"green": green, "plans": []}
        later = collect.collect_sections(self.repo, pipe, [], self.clock + 3600 + 86400, collect.Sources())["rev"]
        self.assertNotEqual(later, first, "a new day moves the 7- and 30-day counts")

    def test_waiting_and_verified_add_up_to_the_sections_merges(self):
        self.land("body-one", "Added a hull", {BODY + "A.java": "a"})
        self.land("body-two", "Added a limb", {BODY + "B.java": "b"})
        tip = self.land("body-three", "Added a gill", {BODY + "C.java": "c"})
        self.land("body-four", "Added a fin", {BODY + "D.java": "d"})
        green = {"sha": tip}
        body = self.collect(green=green)["by_id"]["body"]
        self.assertEqual((body["verified_recent"], body["waiting_ci"], body["ci_unknown"]), (3, 1, 0))
        self.assertEqual(body["verified_recent"] + body["waiting_ci"], body["landed_30d"])
        self.assertEqual([row["ci"] for row in body["landed"]], ["waiting", "green", "green", "green"])
        none = self.collect()["by_id"]["body"]
        self.assertEqual((none["ci_unknown"], none["verified_recent"]), (4, 0), "with no green run nothing is called verified")

    GT = "src/main/java/com/voidreclaimer/gametest/"

    def gametest_class(self, name, *methods, holder=True):
        """A GameTest class's text: a method is (name, annotation line), the annotation as written above it."""
        body = ["@GameTestHolder(VoidReclaimer.MOD_ID)" if holder else "", "public class %s {" % name,
                "    private static void setUpTheSweep() {}", ""]
        for method, annotation in methods:
            body += ["    " + annotation, "    public static void %s(GameTestHelper helper) {" % method, "        helper.succeed();", "    }"]
        return "\n".join(body + ["}", ""])

    def test_the_game_tests_of_each_section_at_the_green_run_are_counted_by_annotation(self):
        speed = self.gametest_class("ShipSpeedLimitGameTests", ("aShipIsCapped", "@GameTest(template = \"empty\")"),
                                    ("aShipSlowsDown", "@GameTest"), ("aShipKeepsDrift", '@GameTest(template = "empty",\n            timeoutTicks = 400)'),
                                    ("shipSweepBench", '@GameTest(template = "empty", batch = "bench")'))
        speed += "// @GameTestHolder is not a test\n"
        restart = self.gametest_class("ShipRestartGameTests", ("aDeckSurvivesBeforeRestart", "@GameTest"), ("aDeckSurvivesAfterRestart", "@GameTest"))
        cc = self.gametest_class("CCRealGameTests", ("aPeripheralAnswers", "@GameTest"), ("aPeripheralLists", "@GameTest"))
        self.land("ship-tests", "Added the ship tests", {self.GT + "ships/ShipSpeedLimitGameTests.java": speed,
                                                          self.GT + "ships/ShipRestartGameTests.java": restart,
                                                          self.GT + "cc/CCRealGameTests.java": cc,
                                                          self.GT + "debug/ShowcaseExhibitGameTests.java": "@GameTestHolder\nclass ShowcaseExhibitGameTests {\n    @GameTestGenerator\n    public static Collection<TestFunction> exhibits() { return null; }\n}\n"})
        green = self.land("ship-after", "Added the helm", {SHIP + "A.java": "a"})
        self.land("ship-late", "Added a late test", {self.GT + "ships/LateGameTests.java": self.gametest_class("LateGameTests", ("aLateTest", "@GameTest"))})
        by = self.collect(green={"sha": green})["by_id"]
        ships, cc_entry = by["ships"]["gametests"], by["cc"]["gametests"]
        self.assertEqual((ships["tests"], ships["restart_pairs"]), (3, 1), "a bench is left out, a restart pair is one, a holder line is no test, a test after the green run is not counted")
        self.assertEqual({item["name"] for item in ships["classes"]}, {"Ship speed limit", "Ship restart"})
        self.assertEqual((cc_entry["tests"], cc_entry["restart_pairs"]), (2, 0))
        self.assertEqual([item["name"] for item in cc_entry["classes"]], ["CC real"])
        self.assertEqual(sum(entry["gametests"]["generated"] for entry in by.values()), 1, "a generator is named, never counted")
        self.assertEqual(sum(entry["gametests"]["tests"] for entry in by.values()), 5)
        self.assertIsNone(self.collect()["by_id"]["ships"]["gametests"], "with no green run there is no count")

    def test_a_merge_with_player_text_and_no_look_is_not_looked(self):
        self.land("body-text", "Added a word", {"src/main/resources/assets/void_reclaimer/lang/en_us.json": "{}", BODY + "T.java": "t"})
        self.land("body-plain", "Added a limb", {BODY + "B.java": "b"})
        body = self.collect()["by_id"]["body"]
        self.assertEqual(body["not_looked"], 1)
        self.assertEqual([row["player_text"] for row in body["landed"]], [False, True])

    def test_the_guessed_placements_are_counted_apart(self):
        self.land("odd-one", "Moved things about", {"zz/odd.txt": "z"})
        self.land("ship-one", "Added the helm", {SHIP + "A.java": "a"})
        by = self.collect()["by_id"]
        self.assertEqual((by["other"]["other_count"], by["ships"]["other_count"]), (1, 0))

    def test_a_plan_pr_not_built_is_planned_in_the_section_its_paths_name(self):
        landed = self.pr("done-pr", [], landed=True)
        plan = {"name": "p", "key": "p", "file": "/nowhere", "prs": [landed, self.pr("next-pr", [BODY + "Q.java"], deps=["done-pr"]),
                                                                       self.pr("later-pr", [BODY + "R.java"], deps=["next-pr"]),
                                                                       self.pr("busy-pr", [BODY + "S.java"])]}
        found = self.collect(plans=[plan], live=[self.tree("w1", [BODY + "S.java"], slug="busy-pr")])
        planned = found["by_id"]["body"]["planned"]
        self.assertEqual([(item["slug"], item["ready"]) for item in planned], [("next-pr", True), ("later-pr", False)],
                         "a PR a live folder carries is its work, not planned")
        self.assertEqual(planned[0]["title"], "Plan next pr")

    def test_the_slim_summary_names_each_section_in_the_maps_order(self):
        self.land("ship-one", "Added the helm", {SHIP + "A.java": "a"})
        found = self.collect(live=[self.tree("w1", [SHIP + "A.java"]), self.tree("w2", [])])
        view = glance.section_view(found)
        self.assertEqual([item["id"] for item in view["sections"]], found["order"])
        ships = next(item for item in view["sections"] if item["id"] == "ships")
        self.assertEqual((ships["landed_30d"], ships["live"], ships["open_issues"], ships["ideas_exact"]),
                         (1, [{"tree": "w1", "branch": "w1", "slug": "w1", "agent_ids": ["a1"]}], None, None))
        self.assertEqual([item["tree"] for item in view["sections_unplaced"]], ["w2"])
        self.assertEqual(view["sections_rev"], found["rev"])


NOTE_LAYOUT = """# Known issues

## Can strand a player or lose items (any area)

<!-- issues -->

## Ships and stations (Sable, Aeronautics, the ship layer)

<!-- issues -->

## Held bodies, gravity and Mag Boots (`space/hold`, gravity fields)

<!-- issues -->

## Fixed since (for the record)

### Ships, tugs, blueprints and black holes

<!-- issues -->
"""

NOTE_IDEAS = """# Approved ideas

Intro text, not a list.

## Build it

### Ships and stations

- (n1-helm-auto) **A Helm autopilot that docks on its own** at the nearest port.
- ~~(n1-struck) **A struck ship idea**~~ gone.
- (n1-built) **A ship idea built already** **Built (2026-12-01, `x`):** done.

## Waiting on the owner

- (n1-wait) **Ship paint colours wait on the owner** for a palette.

## Later

### Ships and stations

- (n1-later-a) **A ship horn** that sounds on docking.
- (n1-later-b) **A ship flag** on the mast.

### Workflow and tools

- (n1-later-tagged) **A tagged screen idea for the HUD** (section: ui)

## Build it,Later,No

### Ships and stations

- (n1-stray) **A stray ship idea under the odd heading** for a ship.
"""

NOTE_ANSWERED = """# Running Decisions: answered, archived

## Moved 2026-12-04: 3 answers

- `n2-open` A ship hangar that shows the parked ships: **Build it** Build it: being built next.
- `n2-landed` A ship radar for the Helm: **Build it** Build it: being built next.
- `n2-da-thing` A decided ship row: **Build it** Kept.
"""

NOTE_PROGRESS = """# Progress

## Ideas for the owner
Intro.
- **A ship mirror for the Helm (2026-12-01):** so a pilot sees behind.
- **Something with no section words at all:** plain.

## Decisions pending (for the owner)
- **Not an idea:** a ship decision.
"""

NOTE_HANDOFF = """# Handoff

## Where things stand
**The Next list:**
- Levelling a held body with a block waits on the owner's own flight (held bodies 6.2 is built).
- The T14 runs only the full CI.

**Full CI** last ran.
"""


class SectionHistory(TempRepo):
    """Each section's Earlier fold (mission-section-history): its merges before this week by week and then by month, in the local time zone,
    and one period's merges fetched on a tap."""

    NOW = collect.parse_time("2026-12-03T12:00:00Z")   # a Thursday: this week began on Monday 30 November

    def setUp(self):
        super().setUp()
        self.zone("UTC")
        collect._SECTION_LOG.pop(self.repo, None)
        collect._SECTION_HISTORY.pop(self.repo, None)

    def zone(self, name):
        old = os.environ.get("TZ")
        os.environ["TZ"] = name
        time.tzset()
        collect._SECTION_HISTORY.pop(self.repo, None)

        def back():
            if old is None:
                os.environ.pop("TZ", None)
            else:
                os.environ["TZ"] = old
            time.tzset()
        self.addCleanup(back)

    def at(self, text):
        return collect.parse_time(text)

    def history(self, sid="body", now=None):
        found = collect.collect_sections(self.repo, {"green": None, "plans": []}, [], now or self.NOW, collect.Sources())
        self.assertTrue(found["ok"], found["error"])
        return found["by_id"][sid]["history"]

    def snap(self, now=None):
        return {"sections": collect.collect_sections(self.repo, {"green": None, "plans": []}, [], now or self.NOW, collect.Sources()),
                "pipeline": {"green": None}}

    def test_weeks_then_whole_months_and_never_this_week_or_this_month(self):
        self.land("this-week", "Added a hull this week", {BODY + "W.java": "w"}, when=self.at("2026-12-02T09:00:00Z"))
        self.land("last-sunday", "Added a hull on Sunday", {BODY + "S.java": "s"}, when=self.at("2026-11-29T20:00:00Z"))
        self.land("cross", "Added a hull in a week that crosses months", {BODY + "C.java": "c"}, when=self.at("2026-10-03T10:00:00Z"))
        self.land("august", "Added a hull in August", {BODY + "A.java": "a"}, when=self.at("2026-08-15T10:00:00Z"))
        self.land("ships", "Added the helm", {SHIP + "H.java": "h"}, when=self.at("2026-11-25T10:00:00Z"))
        found = self.history()
        self.assertEqual(found["weeks"], [{"key": "2026-11-23", "count": 1}], "this week's merge is no row; Sunday's is last week's")
        self.assertEqual(found["months"], [{"key": "2026-09", "count": 1}, {"key": "2026-08", "count": 1}],
                         "3 October falls in the week of Monday 28 September, so it counts in September")
        self.assertEqual(self.history("ships")["weeks"], [{"key": "2026-11-23", "count": 1}])
        later = self.history(now=self.at("2026-12-17T12:00:00Z"))
        self.assertEqual(later["weeks"][0], {"key": "2026-11-30", "count": 1}, "the week of 30 November is a week once it has ended")
        self.assertNotIn("2026-12", [item["key"] for item in later["months"]], "the current month is never a month")
        self.assertNotIn("2026-11", [item["key"] for item in later["months"]], "nor one the weeks still cover")

    def test_the_bounds_keep_every_month_whole(self):
        current, first = collect.history_bounds(self.at("2026-12-17T12:00:00Z"))
        self.assertEqual((current.isoformat(), first.isoformat()), ("2026-12-14", "2026-10-05"),
                         "8 weeks back is 19 October; the weeks reach back to October's first Monday so October is never a part month")
        current, first = collect.history_bounds(self.NOW)
        self.assertEqual((current.isoformat(), first.isoformat()), ("2026-11-30", "2026-10-05"))

    def test_a_move_is_no_change_in_the_history(self):
        self.land("body-a", "Added a hull", {BODY + "M.java": "text of the hull\n" * 5}, when=self.at("2026-11-24T10:00:00Z"))
        SectionsCollect.rename(self, "body-move", BODY + "M.java", BODY + "m/M.java", "Moved the hull")
        self.assertEqual(self.history(now=self.at("2026-12-10T12:00:00Z"))["weeks"], [{"key": "2026-11-23", "count": 1}])

    def test_the_local_time_zone_is_used(self):
        self.land("late", "Added a hull late on Sunday", {BODY + "L.java": "l"}, when=self.at("2026-11-22T23:30:00Z"))
        self.assertEqual(self.history()["weeks"], [{"key": "2026-11-16", "count": 1}], "Sunday 22 November in UTC")
        self.zone("Asia/Tokyo")
        self.assertEqual(self.history()["weeks"], [{"key": "2026-11-23", "count": 1}], "Monday 23 November, 08:30 in Tokyo")

    def test_a_period_lists_its_merges_newest_first_capped_at_50(self):
        self.clock = self.at("2026-11-24T00:00:00Z")
        SectionsCollect.bulk(self, 53)
        found = collect.section_period(self.repo, self.snap(), "body", "week", "2026-11-23", self.NOW)
        self.assertEqual((found["count"], len(found["merges"]), found["more"]), (53, collect.HISTORY_SHOWN, 3))
        self.assertEqual(found["merges"][0]["title"], "Body part 52")
        self.assertEqual(found["merges"][0]["ci"], "unknown")
        for kind, key in (("week", "2026-11-16"), ("week", "2026-11-24"), ("month", "2026-11"), ("week", "bad"), ("year", "2026")):
            self.assertIsNone(collect.section_period(self.repo, self.snap(), "body", kind, key, self.NOW), (kind, key))
        self.assertIsNone(collect.section_period(self.repo, self.snap(), "nope", "week", "2026-11-23", self.NOW))

    def test_the_server_answers_a_period_in_plain_words_and_404_for_a_bad_one(self):
        import server
        import words
        self.land("body-a", "added a hull", {BODY + "A.java": "a"}, when=self.at("2026-11-24T10:00:00Z"))
        snap, memo = self.snap(), {}
        status, body = server.period_answer(snap, "body", {"week": ["2026-11-23"]}, memo, repo=self.repo, now=self.NOW)
        data = json.loads(body)
        self.assertEqual((status, data["title"], data["count"], data["more_text"]), (200, "Week of 23 November", 1, ""))
        self.assertEqual(data["merges"], [{"title": "Added a hull", "day": "Tuesday 24 November", "ci": "unknown"}], "a title starts upper case")
        self.assertEqual(words.plain_problems(data["title"]), [])
        for query in ({"week": ["2026-11-16"]}, {"week": [""]}, {"month": ["2026-11-23"]}, {"week": ["2026-11-23"], "month": ["2026-10"]}, {}):
            self.assertEqual(server.period_answer(snap, "body", query, memo, repo=self.repo, now=self.NOW)[0], 404, query)
        self.assertEqual(server.period_answer(snap, "nope", {"week": ["2026-11-23"]}, memo, repo=self.repo, now=self.NOW)[0], 404)

    def test_the_same_sha_reads_no_history_and_a_new_one_only_what_came_after(self):
        self.land("body-a", "Added a hull", {BODY + "A.java": "a"}, when=self.at("2026-11-24T10:00:00Z"))
        calls = []
        real = collect.git_checked

        def spy(repo, *args):
            if "--name-status" in args:
                calls.append(args)
            return real(repo, *args)
        collect.git_checked = spy
        self.addCleanup(setattr, collect, "git_checked", real)
        snap = self.snap()
        self.history()
        collect.section_period(self.repo, snap, "body", "week", "2026-11-23", self.NOW)
        self.assertEqual(len(calls), 1, "the whole history is read once for a sha of origin/main")
        self.assertNotIn("--since", " ".join(calls[0]))
        self.land("body-b", "Added a limb", {BODY + "B.java": "b"}, when=self.at("2026-11-25T10:00:00Z"))
        self.assertEqual(self.history()["weeks"], [{"key": "2026-11-23", "count": 2}])
        self.assertEqual(len(calls), 2)
        self.assertIn("..", calls[1][1], "only the merges after the held sha are read")


class SectionNotes(TempRepo):
    """What each section has open (mission-section-ideas): problems, approved ideas and ideas, from temp docs at origin/main and a temp
    Running file."""

    def setUp(self):
        super().setUp()
        self.audit = os.path.join(self.tmp, "audit")
        os.makedirs(self.audit)
        self.docs = {
            "docs/known-issues/_layout.md": NOTE_LAYOUT,
            "docs/known-issues/ship-a.md": "area: Ships and stations (Sable, Aeronautics, the ship layer)\n\nA docked ship drifts: it slides 1 block an hour. (`ship-a`, 2026-12-01)\n",
            "docs/known-issues/ship-b.md": "area: Ships and stations (Sable, Aeronautics, the ship layer)\n\n**Station Core chest:** a spectator sees only page 1; the rest is hidden. (`ship-b`, 2026-12-01)\n",
            "docs/known-issues/old-fixed.md": "area: Ships, tugs, blueprints and black holes\n\nA fixed ship tug bug kept for the record. (`old`, 2026-11-01)\n",
            "docs/known-issues/strand.md": "area: Can strand a player or lose items (any area)\n\nA body held in `space/hold` can lose its items on a crash: a held Mech. (`strand`, 2026-12-01)\n",
            "docs/approved-ideas.md": NOTE_IDEAS,
            "docs/history/running-decisions-answered.md": NOTE_ANSWERED,
            "docs/progress/radar.md": "## Ship radar (2026-12-03, radar)\nCloses: n2-landed\n",
            "docs/debug-tools-backlog.md": "# Backlog\n\n## Next (the selector's order)\n\n- (n3-debug-ship) **debug ship drift** prints a ship's drift.\n\n## Built\n\n- (n3-old) **debug old** built.\n",
            "PROGRESS.md": NOTE_PROGRESS,
            "HANDOFF.md": NOTE_HANDOFF,
        }
        self.land("notes", "Docs, the notes", self.docs)
        self.running("running-1204a.json", [{"id": "n4-old-row", "t": "An old ship row", "have": "", "section": "ships"}], later=True)
        self.running("running-1204b.json", [{"id": "n4-row", "t": "A <code>ship</code> row with its section", "have": "from a builder", "section": "ui"},
                                            {"id": "n4-da-row", "t": "A decided ship row", "have": ""}])
        self.running("draft.json", [{"id": "n4-draft", "t": "A draft ship row", "have": "", "section": "ships"}], later=True)

    def running(self, name, items, later=False):
        path = os.path.join(self.audit, name)
        with open(path, "w") as handle:
            json.dump({"sections": [{"h": "A group", "items": items}]}, handle)
        when = self.clock + (7200 if later else 0)
        os.utime(path, (when, when))

    def notes(self):
        collect._NOTES.clear()
        self.sources = collect.Sources()
        found = collect.collect_sections(self.repo, {"green": None, "plans": []}, [], self.clock + 3600, self.sources, audit=self.audit)
        self.assertTrue(found["ok"], found["error"])
        return found

    def refs(self, found, sid, kind):
        return [row["ref"] for row in found["by_id"][sid]["notes"][kind]["rows"]]

    def test_the_counts_of_each_section(self):
        found = self.notes()
        ships = found["by_id"]["ships"]["notes"]
        self.assertEqual((ships["broken"]["exact"], ships["broken"]["guessed"]), (2, 0))
        self.assertEqual(self.refs(found, "ships", "broken"), ["ship-a", "ship-b"])
        self.assertEqual([row["title"] for row in ships["broken"]["rows"]],
                         ["A docked ship drifts", "Station Core chest: a spectator sees only page 1"], "the first clause of each")
        self.assertEqual((ships["planned"]["exact"], ships["ideas"]["exact"]), (1, 2), "Build it is approved, Later is ideas, by their ### headings")
        self.assertEqual(self.refs(found, "ships", "planned")[0], "n1-helm-auto", "exact first")
        self.assertIn("n1-wait", self.refs(found, "ships", "planned"), "Waiting on the owner is approved too; with no ### heading, as a guess")
        self.assertIn("n2-open", self.refs(found, "ships", "planned"), "a Build-it answer not built is approved")
        view = glance.section_view(found)
        chips = {item["id"]: item for item in view["sections"]}
        self.assertEqual((chips["ships"]["open_issues"], chips["ships"]["ideas_exact"]), (2, 2), "the chips count exact rows only")
        self.assertEqual(view["sections_next"]["total"], 2)
        self.assertEqual(view["sections_next"]["rows"][1]["title"], "The T14 runs only the full CI")

    def test_a_fixed_since_file_is_left_out(self):
        found = self.notes()
        every = [row["ref"] for entry in found["by_id"].values() for row in entry["notes"]["broken"]["rows"]]
        self.assertNotIn("old-fixed", every)
        self.assertEqual(sorted(every), ["ship-a", "ship-b", "strand"])

    def test_an_any_area_problem_is_placed_by_its_paths_as_a_guess(self):
        found = self.notes()
        held = found["by_id"]["held"]["notes"]["broken"]
        self.assertEqual((held["exact"], held["guessed"], held["rows"][0]["ref"]), (0, 1, "strand"))
        self.assertEqual(found["notes"]["any_area"]["total"], 1)
        self.assertEqual(found["notes"]["any_area"]["rows"][0]["section"], "held")
        view = glance.section_view(found)
        self.assertEqual(view["sections_any_area"]["rows"][0]["section"], "Held")
        self.assertEqual([item["open_issues"] for item in view["sections"] if item["id"] == "held"], [0], "a guessed problem is not in the chip")

    def test_struck_and_built_lines_are_left_out(self):
        found = self.notes()
        every = [row["ref"] for entry in found["by_id"].values() for kind in ("planned", "ideas") for row in entry["notes"][kind]["rows"]]
        self.assertNotIn("n1-struck", every)
        self.assertNotIn("n1-built", every)
        self.assertNotIn("n3-old", every, "the backlog's other headings are not read")

    def test_the_stray_heading_is_reported_and_its_lines_are_not_exact(self):
        found = self.notes()
        self.assertEqual(found["notes"]["stray_headings"], ["Build it,Later,No"])
        self.assertIn('("Build it,Later,No")', self.sources.as_dict()["section_notes"]["detail"])
        rows = {row["ref"]: row for entry in found["by_id"].values() for row in entry["notes"]["ideas"]["rows"]}
        self.assertEqual(rows["n1-stray"]["how"], "guessed")
        self.assertNotIn("n1-stray", self.refs(found, "ships", "planned"), "a line under a heading it does not know is not approved")

    def test_a_section_tag_is_exact(self):
        found = self.notes()
        ui = found["by_id"]["ui"]["notes"]["ideas"]
        self.assertIn("n1-later-tagged", [row["ref"] for row in ui["rows"] if row["how"] == "exact"])

    def test_the_running_row_with_a_section_field_is_exact_from_the_best_named_file(self):
        self.assertEqual(os.path.basename(collect.newest_running(self.audit)), "running-1204b.json")
        found = self.notes()
        ui = found["by_id"]["ui"]["notes"]["ideas"]
        self.assertIn(("n4-row", "exact"), [(row["ref"], row["how"]) for row in ui["rows"]])
        self.assertEqual([row["title"] for row in ui["rows"] if row["ref"] == "n4-row"], ["A ship row with its section"])
        every = [row["ref"] for entry in found["by_id"].values() for row in entry["notes"]["ideas"]["rows"]]
        self.assertNotIn("n4-old-row", every, "an older Running file is not read, though it was saved later")
        self.assertNotIn("n4-draft", every, "a newer draft is not read")

    def test_decided_alone_rows_are_left_out(self):
        found = self.notes()
        every = [row["ref"] for entry in found["by_id"].values() for kind in ("planned", "ideas") for row in entry["notes"][kind]["rows"]]
        self.assertNotIn("n4-da-row", every)
        self.assertNotIn("n2-da-thing", every)
        self.assertNotIn("n2-landed", every, "an answer a note closes has landed")

    def test_perf_has_no_problem_source(self):
        found = self.notes()
        perf = found["by_id"]["perf"]["notes"]
        self.assertFalse(perf["broken"]["tracked"])
        chips = {item["id"]: item for item in glance.section_view(found)["sections"]}
        self.assertIsNone(chips["perf"]["open_issues"], "'-' on the chip, never 0")
        self.assertEqual(chips["perf"]["ideas_exact"], 0)

    def test_a_new_running_file_changes_the_rev(self):
        before = self.notes()["rev"]
        self.running("running-1204c.json", [{"id": "n5-row", "t": "A new ship row", "have": ""}])
        self.assertNotEqual(self.notes()["rev"], before)

    def built(self, found, sid="ships"):
        return found["by_id"][sid]["notes"]["built"]["rows"]

    def test_a_landed_note_that_closes_an_approved_idea_moves_it_to_built(self):
        self.assertIn("n1-helm-auto", self.refs(self.notes(), "ships", "planned"))
        sha = self.land("helm-built", "A Helm autopilot", {"docs/progress/helm-built.md": "## A Helm autopilot (2026-12-02, helm-built)\n- Closes: n1-helm-auto, n9-nothing\n"})
        found = self.notes()
        self.assertNotIn("n1-helm-auto", self.refs(found, "ships", "planned"), "a closed idea is no longer planned")
        self.assertEqual(self.refs(found, "ships", "planned")[0:1], ["n1-wait"], "the others stay")
        rows = self.built(found)
        self.assertEqual([row["ref"] for row in rows], ["n1-helm-auto"])
        self.assertEqual(rows[0]["built_at"], collect.iso(int(self.git("log", "-1", "--format=%ct", sha).strip())))
        self.assertEqual(found["by_id"]["ships"]["notes"]["planned"]["total"], 3 - 1, "the planned count drops by one")
        texts = [item["text"] for item in words.built_lines(found["by_id"]["ships"]["notes"])]
        self.assertEqual(len(texts), 1)
        self.assertRegex(texts[0], r'^Built: "A Helm autopilot that docks on its own", \d{1,2} [A-Z][a-z]+\.$')
        self.assertEqual(plain_problems(texts[0]), [])

    def test_a_git_failure_is_not_kept_as_closing_nothing(self):
        from unittest import mock
        self.land("helm-built", "A Helm autopilot", {"docs/progress/helm-built.md": "## A Helm autopilot (2026-12-02, helm-built)\n- Closes: n1-helm-auto\n"})
        real = collect.read_specs
        with mock.patch.object(collect, "read_specs", side_effect=lambda repo, specs: None if any("^2:" in spec for spec in specs) else real(repo, specs)):
            found = self.notes()
        self.assertIn("n1-helm-auto", self.refs(found, "ships", "planned"), "nothing could be read, so nothing is closed yet")
        self.assertFalse(self.sources.as_dict()["closes"]["ok"], "Sources names the failure")
        found = self.notes()
        self.assertEqual([row["ref"] for row in self.built(found)], ["n1-helm-auto"], "the next read finds the Closes line")
        self.assertNotIn("closes", self.sources.as_dict())

    def test_a_failed_fold_log_is_not_kept_as_closing_nothing(self):
        from unittest import mock
        progress = NOTE_PROGRESS + "\n## A Helm autopilot (2026-12-02, helm-folded)\n- Closes: n1-helm-auto\n"
        self.land("helm-folded", "A Helm autopilot", {"PROGRESS.md": progress})
        real = collect.git_checked
        with mock.patch.object(collect, "git_checked", side_effect=lambda repo, *args: ("", "git timed out") if "-p" in args and "PROGRESS.md" in args
                               else real(repo, *args)):
            found = self.notes()
        self.assertEqual(self.built(found), [])
        self.assertIn("git timed out", self.sources.as_dict()["closes"]["error"])
        self.assertEqual([row["ref"] for row in self.built(self.notes())], ["n1-helm-auto"])

    def test_an_id_that_matches_nothing_changes_nothing(self):
        before = self.notes()
        self.land("nothing-built", "Nothing", {"docs/progress/nothing-built.md": "## Nothing (2026-12-02, nothing-built)\n- Closes: n9-no-such-idea\n"})
        found = self.notes()
        for sid in found["by_id"]:
            for kind in ("planned", "ideas"):
                self.assertEqual(self.refs(found, sid, kind), self.refs(before, sid, kind), (sid, kind))
            self.assertEqual(self.built(found, sid), [])
        self.assertEqual(found["by_id"]["ships"]["notes"]["built"]["total"], 0)
        self.assertEqual(words.built_lines(found["by_id"]["ships"]["notes"]), [], "no 'Built lately' group with nothing built")

    def test_a_folded_note_is_read_from_progress_md(self):
        progress = NOTE_PROGRESS + "\n## A Helm autopilot (2026-12-02, helm-folded)\n- Closes: n1-helm-auto\n- Something else.\n"
        self.land("helm-folded", "A Helm autopilot", {"PROGRESS.md": progress})
        found = self.notes()
        self.assertEqual([row["ref"] for row in self.built(found)], ["n1-helm-auto"], "a SHIP_FOLD merge has no note on its branch tip")
        self.assertNotIn("n1-helm-auto", self.refs(found, "ships", "planned"))

    def test_a_closes_line_under_another_heading_of_progress_md_is_not_this_merges(self):
        progress = NOTE_PROGRESS + "\n## Another change (2026-12-02, other-slug)\n- Closes: n1-helm-auto\n"
        self.land("helm-wrong", "A change", {"PROGRESS.md": progress})
        found = self.notes()
        self.assertEqual(self.built(found), [], "the heading names another slug")
        self.assertIn("n1-helm-auto", self.refs(found, "ships", "planned"))

    def test_a_struck_approved_line_stays_skipped_though_a_note_closes_it(self):
        self.land("struck-built", "A struck idea", {"docs/progress/struck-built.md": "## A struck idea (2026-12-02, struck-built)\n- Closes: n1-struck\n"})
        found = self.notes()
        for kind in ("built", "planned"):
            every = [row["ref"] for entry in found["by_id"].values() for row in entry["notes"][kind]["rows"]]
            self.assertNotIn("n1-struck", every, kind)
        self.assertEqual([row["ref"] for entry in found["by_id"].values() for row in entry["notes"]["built"]["rows"]], [])

    def test_a_repo_with_no_docs_gives_none_not_zero(self):
        collect._NOTES.clear()
        self.git("rm", "-q", "-r", "docs")
        self.git("commit", "-q", "-m", "no docs", when=self.clock + 60)
        self.update()
        found = self.notes()
        ships = found["by_id"]["ships"]["notes"]
        self.assertIsNone(ships["broken"], "no known issues read is None, never 0")
        self.assertIsNotNone(ships["ideas"], "PROGRESS.md and the Running file are still read")


class SectionNoteTitles(unittest.TestCase):
    """Row titles from free text (collect.first_clause)."""

    def test_the_first_clause_and_its_cut(self):
        self.assertEqual(collect.first_clause("Earth: A crash can lose a Spire's sector claim; more text."), "Earth: A crash can lose a Spire's sector claim")
        self.assertEqual(collect.first_clause("**Hazards:** Sable already hurts a living entity: more."), "Hazards: Sable already hurts a living entity")
        self.assertEqual(collect.first_clause("(n1-x) **One ship broke up in flight and it never came back:** text"),
                         "One ship broke up in flight and it never came back")
        self.assertEqual(collect.first_clause("A lamp (see `ship/Lamp.java`: the dye) stays white: long."), "A lamp (see Lamp: the dye) stays white")
        long = collect.first_clause("word " * 40)
        self.assertLessEqual(len(long), collect.TITLE_LIMIT)
        self.assertTrue(long.endswith("…"))

    def test_ids_flags_code_names_and_file_names_read_as_words(self):
        clause = collect.first_clause
        self.assertEqual(clause("`docs/approved-ideas.md`, \"Build it\", holds i089 (a look); more"), 'approved ideas, "Build it", holds (a look)')
        self.assertEqual(clause("**`debug spires` (approved idea i166) could list the claims too**, with a way"), "debug spires could list the claims too")
        self.assertEqual(clause("Ruined Earth's air sections could get i026's rule too: text"), "Ruined Earth's air sections could get another idea's rule too")
        self.assertEqual(clause("(n1-k) **`tools/known_issues.py --answers DIR`** (the second triage): joins"), "known issues answers: (the second triage): joins")
        self.assertEqual(clause("**`tools/test_heavy.sh` also runs on a real btrfs lock.** Its check"), "test heavy also runs on a real btrfs lock")
        self.assertEqual(clause("An item carrying kept_unread stays whole; more"), "An item carrying kept unread stays whole")
        self.assertEqual(clause("The `void_reclaimer:blueprint` component's JSON shape: text"), "The blueprint component's JSON shape")
        for text in ("approved ideas, \"Build it\", holds", "known issues answers (the second triage)", "An item carrying kept unread"):
            self.assertEqual(plain_problems(text), [], text)

    def test_an_answer_built_under_another_slug_has_landed(self):
        answered = "\n".join([
            "- `n1204e-idea-mission-gzip` Mission Control: gzip the snapshot: **Build it** Build it: being built now in mission-lane-1204.",
            "- `n1203u-idea-phone` Mission Control on the phone: **Build it** Build it: being built now (mission-phone-key, mission-phone-slim).",
            "- `n1203u-idea-overnight` Mission Control's overnight report: as text: **Build it** Build it: being built next.",
            "- `n1203u-idea-hangar` A ship hangar for the parked ships: **Build it** Build it: being built next."])
        landed = ("## Gzip (2026-12-04, mission-gzip)\n## Phone key (2026-12-04, mission-phone-key)\n"
                  "## Overnight (2026-12-04, mission-overnight)\n## A hangar door (2026-12-03, hangar-door)\n")
        rows = collect.answered_rows(sections.load_map(), answered, landed, "")
        self.assertEqual([row["ref"] for row in rows], ["n1203u-idea-overnight", "n1203u-idea-hangar"],
                         "the id less its prefix is a landed slug (gzip); the answer names a landed slug (phone)")
        self.assertEqual(rows[0]["title"], "Mission Control's overnight report (may already be built)")
        self.assertEqual(rows[0]["maybe_built"], ["mission-overnight"])
        self.assertEqual(rows[1]["title"], "A ship hangar for the parked ships", "a slug that only shares a word is not it")

    def test_every_open_known_issue_title_at_origin_main_is_plain_and_short(self):
        repo = collect.ROOT
        sha = collect.full_sha(repo, "origin/main")
        if not sha:
            self.skipTest("no origin/main here")
        listing = collect.git(repo, "ls-tree", "--name-only", sha, collect.ISSUES_DIR).split()
        texts = collect.read_blobs(repo, sha, listing)
        layout = texts.pop(collect.ISSUES_DIR + "_layout.md")
        rows, any_area = collect.issue_rows(sections.load_map(), layout, [(os.path.basename(path)[:-3], text) for path, text in texts.items()
                                                                          if not os.path.basename(path).startswith("_")])
        self.assertGreater(len(rows), 20)
        for row in rows + any_area:
            self.assertTrue(row["title"], row["ref"])
            self.assertLessEqual(len(row["title"]), collect.TITLE_LIMIT, row["ref"])
            self.assertEqual(plain_problems(row["title"]), [], "%s: %r" % (row["ref"], row["title"]))

    def test_every_row_shown_from_origin_main_is_plain_and_short(self):
        sha = collect.full_sha(collect.ROOT, "origin/main")
        if not sha:
            self.skipTest("no origin/main here")
        found = collect._section_notes(collect.ROOT, sha, sections.load_map(), None, ())
        self.assertTrue(found["ok"], found["error"])
        rows = [row for entry in found["by_id"].values() for group in entry.values() if group for row in group["rows"]]
        self.assertGreater(len(rows), 50)
        for row in rows + found["next"]["rows"]:
            self.assertLessEqual(len(row["title"]), collect.TITLE_LIMIT, row)
            self.assertEqual(plain_problems(row["title"]), [], row)


ISSUE_DIR = "docs/known-issues/"
SHIPS_AREA = "Ships and stations (Sable, Aeronautics, the ship layer)"
HELD_AREA = "Held bodies, gravity and Mag Boots (`space/hold`, gravity fields)"


def issue_file(area, text="A problem."):
    return "area: %s\n\n%s (`x`, 2026-11-01)\n" % (area, text)


RECORD = issue_file("Ships, tugs, blueprints and black holes", "A tug bug kept as a record, in `%sShipTug.java`." % SHIP)   # a Fixed since file the text would place in ships


class SectionIssueTrend(TempRepo):
    """How many known problems each section had found and fixed lately (mission-issue-trend), read from the adds and deletes of
    docs/known-issues/ on origin/main."""

    NOW = collect.parse_time("2026-12-03T12:00:00Z")   # a Thursday: this week began on Monday 30 November

    def setUp(self):
        super().setUp()
        old = os.environ.get("TZ")
        os.environ["TZ"] = "UTC"
        time.tzset()
        self.addCleanup(lambda: (os.environ.pop("TZ", None) if old is None else os.environ.update(TZ=old), time.tzset()))
        collect._SECTION_LOG.pop(self.repo, None)
        collect._TREND_EVENTS.clear()
        self.land("layout", "Docs, the layout", {ISSUE_DIR + "_layout.md": NOTE_LAYOUT, ISSUE_DIR + "old-fixed.md": RECORD},
                  when=self.at("2026-10-01T10:00:00Z"))

    def at(self, text):
        return collect.parse_time(text)

    def trend(self, sid="ships", now=None):
        collect._SECTION_LOG.pop(self.repo, None)
        found = collect.collect_sections(self.repo, {"green": None, "plans": []}, [], now or self.NOW, collect.Sources())
        self.assertTrue(found["ok"], found["error"])
        return found["by_id"][sid]["issue_trend"]

    def story(self):
        self.land("found-a", "Found a ship problem", {ISSUE_DIR + "ship-old.md": issue_file(SHIPS_AREA)}, when=self.at("2026-11-20T10:00:00Z"))
        self.land("found-b", "Found two ship problems", {ISSUE_DIR + "ship-a.md": issue_file(SHIPS_AREA), ISSUE_DIR + "ship-b.md": issue_file(SHIPS_AREA)},
                  when=self.at("2026-11-25T10:00:00Z"))
        self.land("fix-old", "Fixed the old ship problem", {"x/fix-old.txt": "x"}, when=self.at("2026-11-30T10:00:00Z"), remove=[ISSUE_DIR + "ship-old.md"])
        self.land("found-c", "Found another", {ISSUE_DIR + "ship-c.md": issue_file(SHIPS_AREA)}, when=self.at("2026-12-01T10:00:00Z"))

    def test_found_and_fixed_are_counted_in_the_right_week(self):
        self.story()
        found = self.trend()
        self.assertEqual((found["found_7d"], found["fixed_7d"]), (1, 1), "the 7 days before 3 December noon: one found on the 1st, one fixed on the 30th")
        self.assertEqual(found["weeks"], [{"key": "2026-11-30", "found": 1, "fixed": 1}, {"key": "2026-11-23", "found": 2, "fixed": 0},
                                          {"key": "2026-11-16", "found": 1, "fixed": 0}])
        self.assertEqual(self.trend("held"), {"found_7d": 0, "fixed_7d": 0, "weeks": []})

    def test_a_merge_history_that_cannot_be_read_counts_nothing(self):
        from unittest import mock
        self.story()
        sources = collect.Sources()
        collect._SECTION_LOG.pop(self.repo, None)
        real = collect.merge_history

        def failing(repo, tip):   # only the trend's read fails: the section rows read the same history first
            return ([], "git log timed out") if sys._getframe(1).f_code.co_name == "collect_sections" else real(repo, tip)
        with mock.patch.object(collect, "merge_history", failing):
            found = collect.collect_sections(self.repo, {"green": None, "plans": []}, [], self.NOW, sources)
        self.assertTrue(found["ok"], found["error"])
        self.assertEqual({sid: entry["issue_trend"] for sid, entry in found["by_id"].items() if entry["issue_trend"] is not None}, {},
                         "no history is no count, never 'no problem was found or fixed'")
        self.assertIn("git log timed out", sources.as_dict()["issue-trend"]["error"])
        self.assertEqual(words.trend_lines(found["by_id"]["ships"]["issue_trend"]), [])

    def test_a_fixed_since_edit_is_not_a_fix(self):
        self.story()
        self.land("kept", "Wrote a kept record", {ISSUE_DIR + "old-fixed.md": RECORD.replace("kept", "kept longer"),
                                                  ISSUE_DIR + "ship-a.md": issue_file(SHIPS_AREA, "Narrowed.")}, when=self.at("2026-12-02T10:00:00Z"))
        self.assertEqual(self.trend()["fixed_7d"], 1, "an edit is neither found nor fixed")
        self.assertEqual(self.trend()["found_7d"], 1)
        self.land("drop-record", "Dropped the record", {"x/d.txt": "d"}, when=self.at("2026-12-02T12:00:00Z"), remove=[ISSUE_DIR + "old-fixed.md"])
        self.assertEqual(self.trend()["fixed_7d"], 1, "a kept record of a fix is no open problem, so its removal fixes nothing")

    def test_a_rename_is_not_counted(self):
        self.story()
        SectionsCollect.rename(self, "rename-a", ISSUE_DIR + "ship-a.md", ISSUE_DIR + "ship-a2.md", "Renamed a problem")
        self.clock = self.at("2026-12-02T10:00:00Z")
        SectionsCollect.rename(self, "rename-out", ISSUE_DIR + "ship-b.md", "docs/history/ship-b.md", "Moved a problem away")
        found = self.trend(now=self.clock + 7200)
        self.assertEqual((found["found_7d"], found["fixed_7d"]), (1, 1))
        self.assertEqual(sum(week["fixed"] for week in found["weeks"]), 1)

    def test_a_fix_counts_in_the_area_the_file_had_when_it_went(self):
        self.land("found-d", "Found a problem", {ISSUE_DIR + "move.md": issue_file(SHIPS_AREA)}, when=self.at("2026-11-24T10:00:00Z"))
        self.land("retag", "Moved a problem to another area", {ISSUE_DIR + "move.md": issue_file(HELD_AREA)}, when=self.at("2026-11-25T10:00:00Z"))
        self.land("fix-d", "Fixed it", {"x/fix.txt": "x"}, when=self.at("2026-11-26T10:00:00Z"), remove=[ISSUE_DIR + "move.md"])
        self.assertEqual(self.trend("ships")["weeks"], [{"key": "2026-11-23", "found": 1, "fixed": 0}], "found in ships, where its area was then")
        self.assertEqual(self.trend("held")["weeks"], [{"key": "2026-11-23", "found": 0, "fixed": 1}], "fixed in held, where its area was when it went")

    def test_a_week_older_than_eight_is_left_out_and_its_merge_is_not_read(self):
        self.land("ancient", "Found a long ago problem", {ISSUE_DIR + "ancient.md": issue_file(SHIPS_AREA)}, when=self.at("2026-09-20T10:00:00Z"))
        self.land("recent", "Found a recent problem", {ISSUE_DIR + "recent.md": issue_file(SHIPS_AREA)}, when=self.at("2026-10-20T10:00:00Z"))
        self.assertEqual(self.trend()["weeks"], [{"key": "2026-10-19", "found": 1, "fixed": 0}], "the oldest week listed began 19 October")
        self.assertEqual(len([key for key in collect._TREND_EVENTS if key[0] == self.repo]), 1, "only the merge inside the weeks is read")

    def test_the_words_are_plain_sentences_and_a_quiet_week_is_one_too(self):
        self.story()
        found = self.trend()
        self.assertEqual(words.trend_lines(found)[0]["text"], "In the 7 days before today 1 problem was found and 1 fixed.")
        self.assertEqual([item["text"] for item in words.trend_weeks(found, today=__import__("datetime").date(2026, 12, 3))],
                         ["Week of 30 November: 1 problem found, 1 fixed.", "Week of 23 November: 2 problems found, 0 fixed.",
                          "Week of 16 November: 1 problem found, 0 fixed."])
        self.assertEqual(words.trend_lines({"found_7d": 0, "fixed_7d": 0, "weeks": []})[0]["text"], "In the 7 days before today no problem was found or fixed.")
        self.assertEqual(words.trend_lines({"found_7d": 3, "fixed_7d": 5, "weeks": []})[0]["text"], "In the 7 days before today 3 problems were found and 5 fixed.")
        self.assertEqual((words.trend_lines(None), words.trend_weeks(None)), ([], []))
        for item in words.trend_lines(found) + words.trend_weeks(found):
            self.assertEqual(plain_problems(item["text"]), [], item)


if __name__ == "__main__":
    unittest.main()
