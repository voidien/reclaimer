#!/usr/bin/env python3
"""tools/mission/collect.py (Mission Control, 2026-12-03) on small fixture journals and transcripts written into a temp folder, never
the live ones: cards, the tier tag of a label, idle time, context size, a finished agent's result, a failed one, the window, the
copies of a resumed run, the heavy queue's text and the git lists.

    python3 tools/test_mission_collect.py
"""
import json
import os
import shutil
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "mission"))
import collect  # noqa: E402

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

    def test_a_card_with_no_named_branch_takes_its_worktrees(self):
        cards = [{"worktree": "reclaimer-w5", "branch": None}, {"worktree": "reclaimer-w4", "branch": "own"},
                 {"worktree": None, "branch": None}]
        collect.fill_branches(cards, {"reclaimer-w5": "vkit-merchant", "reclaimer-w4": "other"})
        self.assertEqual([(card["branch"], card["branch_from"]) for card in cards],
                         [("vkit-merchant", "worktree"), ("own", "prompt"), (None, None)])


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
        self.assertIsNone(collect.result_summary("text"))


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


if __name__ == "__main__":
    unittest.main()
