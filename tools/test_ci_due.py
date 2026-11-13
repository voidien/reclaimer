#!/usr/bin/env python3
"""Tests for ci_due.py on a throwaway repository: python3 tools/test_ci_due.py"""
import os
import pathlib
import subprocess
import sys
import tempfile
import unittest

TOOL = pathlib.Path(__file__).resolve().parent / "ci_due.py"
JAVA = "src/main/java/com/voidreclaimer/"


class Due(unittest.TestCase):
    def setUp(self):
        self.dir = tempfile.TemporaryDirectory()
        self.cwd = os.getcwd()
        os.chdir(self.dir.name)
        self.git("init", "-q", "-b", "main")
        self.write("HANDOFF.md", "Full CI ... Code merges since: 3.\n")
        self.write(JAVA + "body/Body.java", "class Body {}\n")
        self.commit("root")
        self.git("branch", "base")

    def tearDown(self):
        os.chdir(self.cwd)
        self.dir.cleanup()

    def git(self, *args):
        subprocess.run(["git", "-c", "user.name=t", "-c", "user.email=t@t", *args], check=True, capture_output=True)

    def write(self, path, text):
        pathlib.Path(path).parent.mkdir(parents=True, exist_ok=True)
        pathlib.Path(path).write_text(text)

    def commit(self, message):
        self.git("add", "-A")
        self.git("commit", "-q", "-m", message)

    def run_tool(self, *args):
        done = subprocess.run([sys.executable, str(TOOL), *args, "base"], capture_output=True, text=True, check=True)
        return done.stdout.strip(), pathlib.Path("HANDOFF.md").read_text()

    def test_game_code_counts_and_is_not_due_before_ten(self):
        self.write(JAVA + "body/Body.java", "class Body { int speed; }\n")
        self.commit("code")
        line, handoff = self.run_tool("--bump")
        self.assertIn("not due: 4 of 10", line)
        self.assertIn("Code merges since: 4.", handoff)

    def test_without_bump_the_counter_stays(self):
        self.write(JAVA + "body/Body.java", "class Body { int speed; }\n")
        self.commit("code")
        line, handoff = self.run_tool()
        self.assertIn("4 of 10", line)
        self.assertIn("Code merges since: 3.", handoff)

    def test_running_twice_counts_once(self):
        self.write(JAVA + "body/Body.java", "class Body { int speed; }\n")
        self.commit("code")
        self.run_tool("--bump")
        self.commit("the counter")
        line, handoff = self.run_tool("--bump")
        self.assertIn("not due: 4 of 10", line)
        self.assertIn("Code merges since: 4.", handoff)

    def test_tests_tools_and_docs_do_not_count(self):
        self.write(JAVA + "gametest/BodyGameTests.java", "class BodyGameTests {}\n")
        self.write("src/main/resources/gametest_pack/x.json", "{}\n")
        self.write("tools/x.sh", "true\n")
        self.write("docs/x.md", "x\n")
        self.commit("not code")
        line, handoff = self.run_tool("--bump")
        self.assertIn("not due: no game code changed (3 of 10", line)
        self.assertIn("Code merges since: 3.", handoff)

    def test_the_tenth_is_due(self):
        self.write("HANDOFF.md", "Code merges since: 9.\n")
        self.commit("nine")
        self.git("branch", "-f", "base")
        self.write(JAVA + "body/Body.java", "class Body { int speed; }\n")
        self.commit("code")
        line, handoff = self.run_tool("--bump")
        self.assertIn("due now: 10 of 10", line)
        self.assertIn("Code merges since: 10.", handoff)

    def test_saved_data_is_due_now_and_named(self):
        self.write(JAVA + "body/Body.java", "class Body { void save(CompoundTag tag) {} }\n")
        self.commit("save")
        line, handoff = self.run_tool("--bump")
        self.assertIn("due now: this merge may touch saved data (Body.java: CompoundTag)", line)
        self.assertIn("Code merges since: 4.", handoff)

    def test_a_codec_field_is_saved_data(self):
        self.write(JAVA + "replicator/Job.java", "class Job { Codec<Job> C = r.group(Codec.INT.optionalFieldOf(\"id\", 0).forGetter(Job::id)); }\n")
        self.commit("a field")
        line, handoff = self.run_tool("--bump")
        self.assertIn("due now: this merge may touch saved data (Job.java: optionalFieldOf)", line)
        self.assertIn("Code merges since: 4.", handoff)
        self.git("branch", "-f", "base")
        self.write(JAVA + "replicator/Order.java", "class Order { Codec<Order> C = r.group(Codec.INT.fieldOf(\"id\").forGetter(Order::id)); }\n")
        self.commit("a required field")
        line, _ = self.run_tool()
        self.assertIn("may touch saved data (Order.java: fieldOf)", line)

    def test_a_codec_field_in_a_gametest_is_not_saved_data(self):
        self.write(JAVA + "gametest/JobGameTests.java", "class JobGameTests { Object c = Codec.INT.fieldOf(\"id\"); }\n")
        self.commit("test")
        line, _ = self.run_tool()
        self.assertIn("not due", line)

    def test_nbt_in_a_debug_command_is_not_saved_data(self):
        self.write(JAVA + "debug/DebugMenus.java", "class DebugMenus { void fill(CompoundTag tag, ListTag jobs) {} }\n")
        self.commit("debug")
        line, _ = self.run_tool()
        self.assertIn("not due", line)

    def test_a_stored_word_in_a_debug_command_is_still_saved_data(self):
        self.write(JAVA + "debug/DebugLog.java", "class DebugLog extends SavedData {}\n")
        self.commit("debug store")
        line, _ = self.run_tool()
        self.assertIn("may touch saved data (DebugLog.java: SavedData)", line)

    def test_chunk_handling_is_due_now(self):
        self.write(JAVA + "space/Tickets.java", "class Tickets { TicketType<?> t; }\n")
        self.commit("chunks")
        line, _ = self.run_tool()
        self.assertIn("may touch chunk handling (Tickets.java: TicketType)", line)

    def test_a_restart_test_is_due_now_though_it_is_a_test(self):
        self.write(JAVA + "gametest/RestartGameTests.java", "class RestartGameTests {}\n")
        self.commit("restart")
        line, handoff = self.run_tool("--bump")
        self.assertIn("due now: this merge changes a restart test (RestartGameTests.java)", line)
        self.assertIn("Code merges since: 3.", handoff)

    def test_a_save_word_in_a_gametest_is_not_saved_data(self):
        self.write(JAVA + "gametest/BodyGameTests.java", "class BodyGameTests { CompoundTag tag; }\n")
        self.commit("test")
        line, _ = self.run_tool()
        self.assertIn("not due", line)


if __name__ == "__main__":
    unittest.main()
