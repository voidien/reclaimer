#!/usr/bin/env python3
"""Tests for tools/ci_post.py (ci-post-result): the event a finished full test run posts to Mission Control's inbox.

A local HTTP server on port 0 stands in for Mission Control; the settings come from temp folders. Run: python3 tools/test_ci_post.py
"""
import http.server
import json
import os
import re
import subprocess
import sys
import tempfile
import threading
import unittest

sys.dont_write_bytecode = True
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.join(HERE, "mission"))

import ci_post  # noqa: E402
import inbox  # noqa: E402
import collect  # noqa: E402

SCRIPT = os.path.join(HERE, "ci_post.py")
HASH = "b17d6417b"


class Stub(http.server.BaseHTTPRequestHandler):
    status = 201
    seen = []

    def do_POST(self):
        body = self.rfile.read(int(self.headers.get("Content-Length") or 0))
        Stub.seen.append({"path": self.path, "type": self.headers.get("Content-Type"), "body": body})
        self.send_response(Stub.status)
        self.send_header("Content-Length", "0")
        self.end_headers()

    def log_message(self, *args):
        pass


class Base(unittest.TestCase):
    def setUp(self):
        Stub.status = 201
        Stub.seen = []
        self.server = http.server.HTTPServer(("127.0.0.1", 0), Stub)
        threading.Thread(target=self.server.serve_forever, daemon=True).start()
        self.url = "http://127.0.0.1:%d" % self.server.server_address[1]
        self.dir = tempfile.TemporaryDirectory()
        self.key_file = os.path.join(self.dir.name, "mission-token")
        with open(self.key_file, "w") as handle:
            handle.write("SECRETKEY123456789\n")

    def tearDown(self):
        self.server.shutdown()
        self.server.server_close()
        self.dir.cleanup()

    def send(self, kind="full-ci", scope="all", result="green", **extra):
        return ci_post.post(self.url, self.key_file, "omen", kind, result, HASH, 1404, "921516511", scope, **extra)


class Posting(Base):
    def test_full_run_posts_one_well_formed_event_with_the_hash(self):
        line = self.send()
        self.assertEqual(len(Stub.seen), 1)
        seen = Stub.seen[0]
        self.assertEqual(seen["path"], "/api/event?t=SECRETKEY123456789")
        self.assertEqual(seen["type"], "application/json")
        event = json.loads(seen["body"])
        self.assertEqual(event["kind"], "full-ci")
        self.assertEqual(event["hash"], HASH)
        self.assertEqual(event["machine"], "omen")
        self.assertEqual(event["text"], "Full test run passed in 23 min (test order seed 921516511)")
        self.assertIn("posted full-ci", line)
        self.assertNotIn("SECRETKEY", line)

    def test_the_body_passes_the_inbox_check(self):
        for scope in ("all", "no-restart"):
            body = ci_post.make_body("My Box!", ci_post.kind_for(scope), "red", HASH, 90, "7", scope, "gametests  restart")
            event, why = inbox.parse_event(body)
            self.assertIsNone(why)
            self.assertEqual(event["hash"], HASH)
            self.assertEqual(event["machine"], "My-Box")
            self.assertIn("failed in 2 min: gametests restart", event["text"])

    def test_only_the_whole_scope_is_a_full_ci(self):
        self.assertEqual(ci_post.kind_for("all"), "full-ci")
        self.assertEqual(ci_post.kind_for("no-restart"), "ci-partial")

    def test_a_no_restart_run_posts_ci_partial_from_the_command_line(self):
        env = dict(os.environ, VR_MISSION_URL=self.url, VR_MISSION_KEY_FILE=self.key_file)
        run = subprocess.run([sys.executable, SCRIPT, "--machine", "omen", "--result", "green", "--commit", HASH, "--seconds", "700",
                              "--seed", "5", "--scope", "no-restart"], env=env, capture_output=True, text=True, timeout=30)
        self.assertEqual(run.returncode, 0)
        self.assertEqual(len(run.stdout.strip().splitlines()), 1)
        event = json.loads(Stub.seen[0]["body"])
        self.assertEqual(event["kind"], "ci-partial")
        self.assertTrue(event["text"].startswith("Partial test run (no restart tests) passed in 12 min"))

    def test_a_full_run_from_the_command_line_posts_full_ci(self):
        env = dict(os.environ, VR_MISSION_URL=self.url, VR_MISSION_KEY_FILE=self.key_file)
        subprocess.run([sys.executable, SCRIPT, "--machine", "omen", "--result", "red", "--commit", HASH, "--seconds", "700",
                        "--seed", "5", "--scope", "all", "--failed", "aeronautics"], env=env, capture_output=True, text=True, timeout=30)
        event = json.loads(Stub.seen[0]["body"])
        self.assertEqual(event["kind"], "full-ci")
        self.assertEqual(event["text"], "Full test run failed in 12 min: aeronautics (test order seed 5)")

    def test_the_text_is_a_sentence_without_slugs_or_raw_seconds(self):
        self.assertEqual(ci_post.make_text("green", 45, "", "all"), "Full test run passed in 45 s")
        self.assertEqual(ci_post.make_text("red", 89, None, "no-restart"), "Partial test run (no restart tests) failed in 89 s")
        self.assertEqual(ci_post.make_text("green", 90, "3", "all"), "Full test run passed in 2 min (test order seed 3)")
        for text in (ci_post.make_text("red", 1404, "9", scope, "a  b") for scope in ("all", "no-restart")):
            self.assertNotRegex(text, r"\bscope\b|\d+ s,|batch order|ci-partial|full-ci")


    def test_a_key_file_that_is_not_there_prints_one_line_and_posts_without_a_key(self):
        line = ci_post.post(self.url, os.path.join(self.dir.name, "nope"), "omen", "full-ci", "green", HASH, 5, "1", "all")
        self.assertEqual(line.count("\n"), 0)
        self.assertEqual(Stub.seen[0]["path"], "/api/event")
        Stub.status = 403
        line = ci_post.post(self.url, os.path.join(self.dir.name, "nope"), "omen", "full-ci", "green", HASH, 5, "1", "all")
        self.assertIn("403", line)
        self.assertIn("no key file", line)
        self.assertNotIn("Traceback", line)


class Failing(Base):
    def test_a_500_prints_one_line(self):
        Stub.status = 500
        line = self.send()
        self.assertEqual(line, "not posted: 127.0.0.1 answered 500")

    def test_a_redirect_is_not_followed(self):
        Stub.status = 302
        line = self.send()
        self.assertIn("302", line)
        self.assertEqual(len(Stub.seen), 1)

    def test_a_refused_connection_prints_one_line(self):
        self.server.shutdown()
        self.server.server_close()
        line = self.send()
        self.assertTrue(line.startswith("not posted: could not reach 127.0.0.1"), line)
        self.assertNotIn("\n", line)
        self.server = http.server.HTTPServer(("127.0.0.1", 0), Stub)   # tearDown shuts it down, which waits for a running loop
        threading.Thread(target=self.server.serve_forever, daemon=True).start()

    def test_a_bad_address_prints_one_line(self):
        for url in ("ftp://example.com", "file:///etc/passwd", "not a url"):
            line = ci_post.post(url, self.key_file, "omen", "full-ci", "green", HASH, 5, "1", "all")
            self.assertTrue(line.startswith("not posted:"), line)
        self.assertEqual(Stub.seen, [])

    def test_post_never_raises(self):
        self.assertEqual(ci_post.post(12345, self.key_file, "omen", "full-ci", "green", HASH, 5, "1", "all"), "not posted: AttributeError")
        self.assertEqual(Stub.seen, [])


class Settings(unittest.TestCase):
    def run_cli(self, home, **env):
        base = {key: value for key, value in os.environ.items() if not key.startswith("VR_MISSION")}
        base["HOME"] = home
        base.update(env)
        return subprocess.run([sys.executable, SCRIPT, "--machine", "omen", "--result", "green", "--commit", HASH, "--seconds", "1"],
                              env=base, capture_output=True, text=True, timeout=30)

    def test_no_settings_prints_not_posted_and_exits_0(self):
        with tempfile.TemporaryDirectory() as home:
            run = self.run_cli(home)
        self.assertEqual(run.returncode, 0)
        self.assertEqual(run.stdout.strip(), "not posted: no Mission address set")

    def test_the_address_comes_from_the_config_file(self):
        with tempfile.TemporaryDirectory() as home:
            config = os.path.join(home, ".config", "void-reclaimer")
            os.makedirs(config)
            with open(os.path.join(config, "mission-url"), "w") as handle:
                handle.write("http://127.0.0.1:9/\nignored\n")
            self.assertEqual(ci_post.settings_url({}, config), "http://127.0.0.1:9/")
            self.assertEqual(ci_post.settings_url({"VR_MISSION_URL": "http://other:1"}, config), "http://other:1")
            self.assertEqual(ci_post.settings_key_file({}, config), os.path.join(config, "mission-token"))
            self.assertEqual(ci_post.settings_key_file({"VR_MISSION_KEY_FILE": "/x/k"}, config), "/x/k")
            run = self.run_cli(home)
        self.assertEqual(run.returncode, 0)
        self.assertTrue(run.stdout.startswith("not posted: could not reach 127.0.0.1"), run.stdout)

    def test_bad_arguments_still_exit_0(self):
        run = subprocess.run([sys.executable, SCRIPT, "--scope", "nonsense"], capture_output=True, text=True, timeout=30)
        self.assertEqual(run.returncode, 0)
        self.assertEqual(run.stdout.strip(), "not posted: bad arguments")


class SeenOnThePage(unittest.TestCase):
    """What Mission Control makes of a post: the body as the inbox stores it, read back by collect.py (review r3, the tone was lost)."""

    def stored(self, scope, result, at):
        event, why = inbox.parse_event(ci_post.make_body("t14", ci_post.kind_for(scope), result, HASH, 1404, "7", scope,
                                                         "main" if result == "red" else ""))
        self.assertIsNone(why)
        return json.dumps(inbox.stamp(event, now=at))

    def test_full_and_partial_runs_get_their_tone_and_count_as_ci_runs(self):
        at = 1796400000
        lines = [self.stored("all", "red", at), self.stored("all", "green", at + 60), self.stored("no-restart", "green", at + 120),
                 self.stored("no-restart", "red", at + 180)]
        events = collect.inbox_events(lines)
        self.assertEqual([event["tone"] for event in events], ["bad", "ok", "ok", "bad"])
        self.assertTrue(all(collect.is_ci_event(event) for event in events))
        self.assertEqual(events[0]["text"], "Full test run failed in 23 min: main (test order seed 7)")
        self.assertFalse(any(event["text"].startswith("[") for event in events))
        snap = {"generated": collect.iso(at + 600), "hours": 24.0, "timeline": events}
        counts = collect.overnight_report(snap, "1h")["counts"]
        self.assertEqual((counts["ci_runs"], counts["ci_green"], counts["ci_red"]), (4, 2, 2))

    def test_an_older_post_that_starts_with_green_or_red_keeps_its_tone(self):
        self.assertEqual(collect.posted_tone("full-ci", "red in 1404 s, scope all"), "bad")
        self.assertEqual(collect.posted_tone("ci-partial", "green in 700 s"), "ok")
        self.assertEqual(collect.posted_tone("full-ci", "something else"), "info")


class CiLocalScript(unittest.TestCase):
    """tools/ci-local.sh cannot run here (it wants the CI worktree), so its scope choice is read from its text."""

    def setUp(self):
        with open(os.path.join(HERE, "ci-local.sh")) as handle:
            self.text = handle.read()

    def test_the_run_log_suite_follows_the_restart_switch(self):
        self.assertRegex(self.text, r'append ci "\$\(\[ "\$restart" = 1 \] && echo all \|\| echo all-no-restart\)"')

    def test_the_post_gets_the_scope_and_never_changes_the_exit_status(self):
        self.assertIn('ci_scope=$([ "$restart" = 1 ] && echo all || echo no-restart)', self.text)
        post = [line for line in self.text.splitlines() if line.startswith('[ ! -f "$ci_post_tool" ]')]
        self.assertEqual(len(post), 1)
        self.assertIn('--scope "$ci_scope"', post[0])
        self.assertIn('--commit "$(git rev-parse --short "$commit")"', post[0])
        self.assertTrue(post[0].endswith("|| true"))
        self.assertLess(self.text.index("append ci"), self.text.index('[ ! -f "$ci_post_tool" ]'))
        self.assertLess(self.text.index('[ ! -f "$ci_post_tool" ]'), self.text.index("\nexit $failed"))

    def test_the_tool_comes_from_the_scripts_own_checkout(self):
        # Found from $here, which is set before the cd into the CI worktree (review r3: a relative $0 resolved after it named the
        # worktree's own, maybe older, copy).
        self.assertIn("ci_post_tool=$here/tools/ci_post.py", self.text)
        self.assertIn("run_log_tool=$here/tools/run_log.py", self.text)
        self.assertNotIn('$(dirname "$0")" && pwd)/', self.text)
        self.assertLess(self.text.index('here="$(cd "$(dirname "$0")/.." && pwd)"'), self.text.index('cd "$ci"'))


if __name__ == "__main__":
    unittest.main()
