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

    def test_a_reset_after_a_full_ci_says_the_count_it_sets(self):
        self.write("HANDOFF.md", "Full CI last ran on abc ... Code merges since: 0.\n")
        self.commit("the full CI is green")
        line, handoff = self.run_tool("--bump")
        self.assertIn("sets the count back to 0 of 10", line)
        self.assertNotIn("3 of 10", line)
        self.assertIn("Code merges since: 0.", handoff)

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
        self.assertIn("due now: this merge may touch saved data (Body.java: CompoundTag;", line)
        self.assertTrue(line.endswith("(Body.java: CompoundTag; 4 of 10 game-code merges)."), line)
        self.assertIn("Code merges since: 4.", handoff)

    def test_a_codec_field_is_saved_data(self):
        self.write(JAVA + "replicator/Job.java", "class Job { Codec<Job> C = r.group(Codec.INT.optionalFieldOf(\"id\", 0).forGetter(Job::id)); }\n")
        self.commit("a field")
        line, handoff = self.run_tool("--bump")
        self.assertIn("due now: this merge may touch saved data (Job.java: optionalFieldOf;", line)
        self.assertIn("Code merges since: 4.", handoff)
        self.git("branch", "-f", "base")
        self.write(JAVA + "replicator/Order.java", "class Order { Codec<Order> C = r.group(Codec.INT.fieldOf(\"id\").forGetter(Order::id)); }\n")
        self.commit("a required field")
        line, _ = self.run_tool()
        self.assertIn("may touch saved data (Order.java: fieldOf;", line)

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

    def test_nbt_in_a_network_payload_or_client_code_is_not_saved_data(self):
        self.write(JAVA + "network/ShellListPayload.java", "record ShellListPayload(CompoundTag shells) {}\n")
        self.write(JAVA + "client/screen/ShellPickerScreen.java", "class ShellPickerScreen { void read(CompoundTag tag, ListTag rows) {} }\n")
        self.commit("a payload and its screen")
        line, handoff = self.run_tool("--bump")
        self.assertIn("not due: 4 of 10 game-code merges", line)
        self.assertIn("Code merges since: 4.", handoff)

    def test_a_stored_word_in_a_payload_is_still_saved_data(self):
        self.write(JAVA + "network/SavePayload.java", "class SavePayload { void handle() { new SavedData(); } }\n")
        self.commit("a payload that stores")
        line, _ = self.run_tool()
        self.assertIn("may touch saved data (SavePayload.java: SavedData;", line)

    def test_a_restart_test_line_says_the_count(self):
        self.write(JAVA + "gametest/RestartGameTests.java", "class RestartGameTests {}\n")
        self.write(JAVA + "body/Body.java", "class Body { int mass; }\n")
        self.commit("restart and code")
        line, _ = self.run_tool()
        self.assertTrue(line.endswith("(RestartGameTests.java; 4 of 10 game-code merges)."), line)

    def test_a_stored_word_in_a_debug_command_is_still_saved_data(self):
        self.write(JAVA + "debug/DebugLog.java", "class DebugLog extends SavedData {}\n")
        self.commit("debug store")
        line, _ = self.run_tool()
        self.assertIn("may touch saved data (DebugLog.java: SavedData;", line)

    def test_chunk_handling_is_due_now(self):
        self.write(JAVA + "space/Tickets.java", "class Tickets { TicketType<?> t; }\n")
        self.commit("chunks")
        line, _ = self.run_tool()
        self.assertIn("may touch chunk handling (Tickets.java: TicketType;", line)

    def test_a_restart_test_is_due_now_though_it_is_a_test(self):
        self.write(JAVA + "gametest/RestartGameTests.java", "class RestartGameTests {}\n")
        self.commit("restart")
        line, handoff = self.run_tool("--bump")
        self.assertIn("due now: this merge changes a restart test (RestartGameTests.java;", line)
        self.assertIn("Code merges since: 3.", handoff)

    # A restart pair can live in any GameTest class (seven held them on 2026-11-15): helm-restart-hold's, in AeronauticsGameTests,
    # once said "not due".
    SHIP_TESTS = ("class ShipGameTests {\n"
                  "    public static void aShipFlies(GameTestHelper helper) {\n"
                  "        int speed = 1;\n"
                  "    }\n"
                  "\n"
                  "    public static void aShipKeepsItsSpeedAfterRestart(GameTestHelper helper) {\n"
                  "        int speed = 1;\n"
                  "    }\n"
                  "}\n")

    def ship_tests(self):
        self.write(JAVA + "gametest/ShipGameTests.java", self.SHIP_TESTS)
        self.commit("ship tests")
        self.git("branch", "-f", "base")

    def test_a_restart_pair_in_another_class_is_due_now(self):
        self.write(JAVA + "gametest/ShipGameTests.java", "class ShipGameTests {\n"
                   "    public static void aShipKeepsItsSpeedBeforeRestart(GameTestHelper helper) {\n"
                   "    }\n"
                   "}\n")
        self.commit("restart pair")
        line, handoff = self.run_tool("--bump")
        self.assertIn("due now: this merge changes a restart test (ShipGameTests.java;", line)
        self.assertIn("Code merges since: 3.", handoff)

    def test_a_change_inside_a_restart_tests_body_is_due_now(self):
        self.ship_tests()
        self.write(JAVA + "gametest/ShipGameTests.java", self.SHIP_TESTS.replace("        int speed = 1;\n    }\n}", "        int speed = 2;\n    }\n}"))
        self.commit("restart body")
        line, _ = self.run_tool()
        self.assertIn("due now: this merge changes a restart test (ShipGameTests.java;", line)

    def test_a_change_beside_a_restart_test_is_not_due(self):
        self.ship_tests()
        self.write(JAVA + "gametest/ShipGameTests.java", self.SHIP_TESTS.replace("        int speed = 1;\n    }\n\n", "        int speed = 2;\n    }\n\n", 1))
        self.commit("other test")
        line, _ = self.run_tool()
        self.assertIn("not due: no game code changed", line)

    def test_a_restart_test_listed_in_the_workflow_is_due_now(self):
        self.write(".github/workflows/build.yml", "jobs:\n  restart:\n    strategy:\n      matrix:\n        test:\n          - aLinkOutlivesACrash\n")
        self.commit("workflow")
        self.git("branch", "-f", "base")
        self.write(".github/workflows/build.yml", "jobs:\n  restart:\n    strategy:\n      matrix:\n        test:\n          - aLinkOutlivesACrash\n          - aShipKeepsItsSpeed\n")
        self.commit("listed")
        line, _ = self.run_tool()
        self.assertIn("due now: this merge changes a restart test (build.yml;", line)
        self.write(".github/workflows/build.yml", "jobs:\n  restart:\n    # Each on its own machine.\n    strategy:\n      matrix:\n        test:\n          - aLinkOutlivesACrash\n          - aShipKeepsItsSpeed\n")
        self.commit("a comment")
        self.git("branch", "-f", "base", "HEAD~1")
        line, _ = self.run_tool()
        self.assertIn("not due", line)

    def test_a_save_word_in_a_gametest_is_not_saved_data(self):
        self.write(JAVA + "gametest/BodyGameTests.java", "class BodyGameTests { CompoundTag tag; }\n")
        self.commit("test")
        line, _ = self.run_tool()
        self.assertIn("not due", line)

    # --land: main at 3 is "base". Two branches count 4 from it; "other" lands first, then this one is merged onto it.
    def two_landings(self, mine="Code merges since: 4.\n", theirs="Code merges since: 4.\n"):
        self.git("checkout", "-q", "-b", "other")
        self.write(JAVA + "body/Other.java", "class Other {}\n")
        self.write("HANDOFF.md", "Full CI ... " + theirs)
        self.commit("other")
        self.git("checkout", "-q", "main")
        self.write(JAVA + "body/Body.java", "class Body { int speed; }\n")
        self.write("HANDOFF.md", "Full CI ... " + mine)
        self.commit("mine")
        tree = subprocess.run(["git", "merge-tree", "--write-tree", "other", "main"], capture_output=True, text=True, check=True).stdout.strip()
        done = subprocess.run([sys.executable, str(TOOL), "--land", tree, "main", "other"], capture_output=True, text=True, check=True)
        lines = done.stdout.strip().splitlines()
        return tree, lines[0], lines[1] if len(lines) > 1 else None

    def show(self, tree, path):
        return subprocess.run(["git", "show", f"{tree}:{path}"], capture_output=True, text=True, check=True).stdout

    def test_a_landing_after_another_from_the_same_main_counts_both(self):
        merged, tree, line = self.two_landings()
        self.assertEqual("Full CI ... Code merges since: 4.\n", self.show(merged, "HANDOFF.md"))
        self.assertEqual("Full CI ... Code merges since: 5.\n", self.show(tree, "HANDOFF.md"))
        self.assertIn("not due: 5 of 10", line)
        self.assertIn("main moved to 4 during the checks, so 4 became 5", line)
        # The rest of the tree is the merge's: both branches' code is in it.
        self.assertEqual("class Other {}\n", self.show(tree, JAVA + "body/Other.java"))
        self.assertEqual("class Body { int speed; }\n", self.show(tree, JAVA + "body/Body.java"))

    def test_the_recount_can_make_the_full_ci_due(self):
        self.write("HANDOFF.md", "Code merges since: 8.\n")
        self.commit("eight")
        self.git("branch", "-f", "base")
        _, tree, line = self.two_landings(mine="Code merges since: 9.\n", theirs="Code merges since: 9.\n")
        self.assertIn("Code merges since: 10.", self.show(tree, "HANDOFF.md"))
        self.assertIn("due now: 10 of 10", line)

    def test_a_landing_onto_a_main_that_did_not_count_is_kept_as_merged(self):
        merged, tree, line = self.two_landings(theirs="Code merges since: 3.\n")
        self.assertEqual(merged, tree)
        self.assertIsNone(line)
        self.assertIn("Code merges since: 4.", self.show(tree, "HANDOFF.md"))

    def test_a_reset_is_kept_as_merged(self):
        merged, tree, line = self.two_landings(mine="Code merges since: 0.\n", theirs="Code merges since: 3.\n")
        self.assertEqual(merged, tree)
        self.assertIsNone(line)

    # A landing mended by hand: main ("other", at 4) merged into the branch, main's HANDOFF.md taken, no --bump after it.
    def mended_landing(self, path, text):
        self.git("checkout", "-q", "-b", "other")
        self.write(JAVA + "body/Other.java", "class Other {}\n")
        self.write("HANDOFF.md", "Full CI ... Code merges since: 4.\n")
        self.commit("other")
        self.git("checkout", "-q", "main")
        self.write(path, text)
        self.commit("mine")
        self.git("merge", "-q", "--no-edit", "other")
        tree = subprocess.run(["git", "merge-tree", "--write-tree", "other", "main"], capture_output=True, text=True, check=True).stdout.strip()
        done = subprocess.run([sys.executable, str(TOOL), "--land", tree, "main", "other"], capture_output=True, text=True, check=True)
        lines = done.stdout.strip().splitlines()
        return tree, lines[0], lines[1] if len(lines) > 1 else None

    def test_a_game_code_landing_mended_by_hand_counts_itself(self):
        merged, tree, line = self.mended_landing(JAVA + "body/Body.java", "class Body { int speed; }\n")
        self.assertEqual("Full CI ... Code merges since: 4.\n", self.show(merged, "HANDOFF.md"))
        self.assertEqual("Full CI ... Code merges since: 5.\n", self.show(tree, "HANDOFF.md"))
        self.assertIn("not due: 5 of 10", line)
        self.assertIn("had not counted itself", line)

    def test_a_docs_landing_mended_by_hand_is_kept_as_merged(self):
        merged, tree, line = self.mended_landing("docs/notes.md", "words\n")
        self.assertEqual(merged, tree)
        self.assertIsNone(line)

    # A block entity's client-sync methods (idea t1122b-ci-due-update-tag): the Payload Chamber's getUpdateTag made "due now" with the
    # save format untouched.
    CHAMBER = (
        "class Chamber {\n"
        "    @Override\n"
        "    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {\n"
        "        tag.putInt(\"n\", 1);\n"
        "    }\n"
        "\n"
        "    @Override\n"
        "    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {\n"
        "        return new CompoundTag();\n"
        "    }\n"
        "\n"
        "    @Override\n"
        "    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {\n"
        "        int seen = 1;\n"
        "    }\n"
        "}\n")

    def chamber(self, text=None):
        self.write(JAVA + "machine/Chamber.java", text or self.CHAMBER)
        self.commit("a chamber")
        self.git("branch", "-f", "base")

    def test_a_new_getUpdateTag_is_not_saved_data(self):
        self.chamber("class Chamber {\n    int n;\n}\n")
        self.write(JAVA + "machine/Chamber.java", "class Chamber {\n    int n;\n\n    @Override\n    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {\n        return saveCustomOnly(registries);\n    }\n}\n")
        self.commit("sync it")
        line, handoff = self.run_tool("--bump")
        self.assertIn("not due: 4 of 10 game-code merges", line)
        self.assertIn("Code merges since: 4.", handoff)

    def test_a_changed_line_in_handleUpdateTag_or_getUpdateTag_is_not_saved_data(self):
        self.chamber()
        self.write(JAVA + "machine/Chamber.java", self.CHAMBER.replace("int seen = 1;", "int seen = 2; CompoundTag copy = tag;").replace("return new CompoundTag();", "return new CompoundTag().copy();"))
        self.commit("change both")
        line, _ = self.run_tool()
        self.assertIn("not due: 4 of 10 game-code merges", line)

    def test_a_removed_line_in_a_sync_method_is_not_saved_data(self):
        self.chamber()
        self.write(JAVA + "machine/Chamber.java", self.CHAMBER.replace("        return new CompoundTag();\n", "        return null;\n"))
        self.commit("a removed CompoundTag")
        line, _ = self.run_tool()
        self.assertIn("not due: 4 of 10 game-code merges", line)

    def test_a_line_after_an_inner_block_of_a_sync_method_is_not_saved_data(self):
        body = "        CompoundTag out = new CompoundTag();\n        if (out.isEmpty()) {\n            out.putInt(\"n\", 1);\n        }\n        return out;\n"
        text = self.CHAMBER.replace("        return new CompoundTag();\n", body)
        self.chamber(text)
        self.write(JAVA + "machine/Chamber.java", text.replace("        return out;\n", "        CompoundTag copy = out.copy();\n        return copy;\n"))
        self.commit("a line after the inner block")
        line, _ = self.run_tool()
        self.assertIn("not due: 4 of 10 game-code merges", line)

    def test_a_one_line_sync_method_is_not_saved_data(self):
        self.chamber("class Chamber {\n    int n;\n}\n")
        self.write(JAVA + "machine/Chamber.java", "class Chamber {\n    int n;\n    public CompoundTag getUpdateTag(HolderLookup.Provider r) { return saveCustomOnly(r); }\n}\n")
        self.commit("a one-line sync")
        line, _ = self.run_tool()
        self.assertIn("not due: 4 of 10 game-code merges", line)

    def test_a_changed_save_method_beside_a_sync_method_is_still_saved_data(self):
        self.chamber()
        self.write(JAVA + "machine/Chamber.java", self.CHAMBER.replace("saveAdditional(CompoundTag tag,", "saveAdditional(CompoundTag saved,").replace("return new CompoundTag();", "return null;"))
        self.commit("save and sync")
        line, _ = self.run_tool()
        self.assertIn("may touch saved data (Chamber.java: ", line)

    def test_a_chunk_word_in_a_sync_method_is_still_chunk_handling(self):
        self.chamber()
        self.write(JAVA + "machine/Chamber.java", self.CHAMBER.replace("return new CompoundTag();", "return load(LevelChunk.class);"))
        self.commit("a chunk call in a sync")
        line, _ = self.run_tool()
        self.assertIn("may touch chunk handling (Chamber.java: LevelChunk", line)

    def test_a_save_word_between_two_sync_methods_is_still_saved_data(self):
        self.chamber()
        self.write(JAVA + "machine/Chamber.java", self.CHAMBER.replace("    @Override\n    public void handleUpdateTag", "    void between(CompoundTag tag) {}\n\n    @Override\n    public void handleUpdateTag"))
        self.commit("a method between")
        line, _ = self.run_tool()
        self.assertIn("may touch saved data (Chamber.java: CompoundTag", line)


if __name__ == "__main__":
    unittest.main()
