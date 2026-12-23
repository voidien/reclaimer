#!/usr/bin/env python3
"""Tests for ci_due.py on a throwaway repository: python3 tools/test_ci_due.py"""
import os
import pathlib
import shutil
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
        self.write(JAVA + "body/Body.java", "class Body {}\n")
        self.commit("root")
        # The last full run was on the root; HANDOFF.md names it, and three game-code commits have landed since.
        self.run_on = self.rev("HEAD")
        self.write("HANDOFF.md", f"**Full CI** last ran green on {self.run_on[:9]} (a day, on the Omen, 1190 s). When it runs, who runs it\n")
        self.commit("the run is recorded")
        self.land_game(3)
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

    def rev(self, name):
        return subprocess.run(["git", "rev-parse", name], capture_output=True, text=True, check=True).stdout.strip()

    def land_game(self, times):
        """Game-code commits on the branch checked out, each its own file."""
        for _ in range(times):
            self.landed = getattr(self, "landed", 0) + 1
            self.write(JAVA + f"old/Old{self.landed}.java", f"class Old{self.landed} {{}}\n")
            self.commit(f"old {self.landed}")

    def settle(self):
        """What a test has set up so far is main as a full run left it: the run is recorded on it, and three game-code commits follow."""
        ran = self.rev("HEAD")
        self.write("HANDOFF.md", f"**Full CI** last ran green on {ran[:9]} (a day, on the Omen, 1190 s). When it runs, who runs it\n")
        self.commit("the run is recorded")
        self.land_game(3)
        self.git("branch", "-f", "base")

    def run_tool(self, *args, later=0):
        """The tool's line for HEAD onto "base", and HANDOFF.md, which it must never write. `later`: seconds from now."""
        before = pathlib.Path("HANDOFF.md").read_text()
        env = dict(os.environ, VR_CI_DUE_NOW=str(int(__import__("time").time()) + later))
        done = subprocess.run([sys.executable, str(TOOL), *args, "base"], capture_output=True, text=True, check=True, env=env)
        self.assertEqual(before, pathlib.Path("HANDOFF.md").read_text(), "the tool wrote HANDOFF.md")
        return done.stdout.strip(), before

    def status(self, main="main", later=0):
        env = dict(os.environ, VR_CI_DUE_NOW=str(int(__import__("time").time()) + later))
        return subprocess.run([sys.executable, str(TOOL), "--status", main], capture_output=True, text=True, check=True, env=env).stdout.strip()

    def test_game_code_counts_and_is_not_due_before_ten(self):
        self.write(JAVA + "body/Body.java", "class Body { int speed; }\n")
        self.commit("code")
        line, handoff = self.run_tool("--bump")
        self.assertIn("not due: 4 of 10", line)

    def test_without_bump_the_counter_stays(self):
        self.write(JAVA + "body/Body.java", "class Body { int speed; }\n")
        self.commit("code")
        line, handoff = self.run_tool()
        self.assertIn("4 of 10", line)

    def test_running_twice_counts_once(self):
        self.write(JAVA + "body/Body.java", "class Body { int speed; }\n")
        self.commit("code")
        self.run_tool("--bump")
        line, _ = self.run_tool("--bump")
        self.assertIn("not due: 4 of 10", line)

    def test_tests_tools_and_docs_do_not_count(self):
        self.write(JAVA + "gametest/BodyGameTests.java", "class BodyGameTests {}\n")
        self.write("src/main/resources/gametest_pack/x.json", "{}\n")
        self.write("tools/x.sh", "true\n")
        self.write("docs/x.md", "x\n")
        self.write(JAVA + "space/hold/CLAUDE.md", "# Held bodies\n")
        self.commit("not code")
        line, handoff = self.run_tool("--bump")
        self.assertIn("not due: no game code changed (3 of 10", line)

    def test_a_branch_that_records_a_full_run_says_the_count_since_that_run(self):
        # The run was on the commit that had two of the three game-code commits; one has landed since.
        ran = self.rev("HEAD~1")
        self.write("HANDOFF.md", f"**Full CI** last ran green on {ran[:9]} (today, on the Omen, 1194 s). When it runs, who runs it\n")
        self.commit("the full CI is green")
        line, _ = self.run_tool()
        self.assertIn(f"not due: this merge records the run on {ran[:9]}; 1 of 10 game-code merges since.", line)

    def test_a_branch_from_before_the_last_run_counts_from_mains_run(self):
        # The branch began before main recorded a newer run, so its HANDOFF.md still names the older run: that is not a run it
        # records, and the line counts from main's run as for any branch (12-02: six landings read "13 of 10 since, not due").
        self.git("branch", "early")
        self.settle()
        self.git("checkout", "-q", "early")
        self.write(JAVA + "body/Body.java", "class Body { int speed; }\n")
        self.commit("code")
        line, _ = self.run_tool()
        self.assertNotIn("records the run", line)
        self.assertIn("not due: 4 of 10 game-code merges", line)

    def test_the_tenth_is_due(self):
        self.land_game(6)
        self.git("branch", "-f", "base")
        self.write(JAVA + "body/Body.java", "class Body { int speed; }\n")
        self.commit("code")
        line, _ = self.run_tool("--bump")
        self.assertIn("due now: 10 of 10 game-code merges. Record the green GitHub run that holds them (python3 tools/ci_gh.py --record); after an hour or five more game-code merges it is overdue", line)

    def test_help_prints_the_usage_and_an_unknown_flag_is_refused(self):
        done = subprocess.run([sys.executable, str(TOOL), "-h"], capture_output=True, text=True)
        self.assertEqual(0, done.returncode, done.stderr)
        self.assertIn("--status [MAIN]", done.stdout)
        done = subprocess.run([sys.executable, str(TOOL), "--nope"], capture_output=True, text=True)
        self.assertEqual(2, done.returncode)
        self.assertIn("usage:", done.stderr)
        self.assertNotIn("Traceback", done.stderr)

    def test_the_status_of_main_as_it_stands(self):
        self.assertEqual("Full CI: not due: 3 of 10 game-code merges, no saved-data, chunk or restart-test change.", self.status())
        self.land_game(7)
        self.assertIn("due now: 10 of 10", self.status())

    def test_with_no_run_named_nothing_is_counted(self):
        self.write("HANDOFF.md", "words\n")
        self.commit("no run")
        self.git("branch", "-f", "base")
        self.assertIn("names no last run", self.status())

    # A change to saved data, chunks or a restart test makes a run due soon, not at once, so two close together share a run.
    def saved(self, name="Save"):
        self.write(JAVA + f"body/{name}.java", f"class {name} {{ void save(CompoundTag tag) {{}} }}\n")
        self.commit(name)

    def test_a_saved_data_merge_is_due_soon_and_says_by_when(self):
        self.saved()
        line, _ = self.run_tool()
        self.assertRegex(line, r"due soon: this merge may touch saved data \(Save\.java: CompoundTag\): a run is due in 5 more game-code merges"
                               r" or at \d\d:\d\d, whichever comes first \(4 of 10 game-code merges\)\.$")

    def test_a_saved_data_merge_on_main_waits_for_five_more_or_an_hour(self):
        self.saved()
        short = self.rev("HEAD")[:9]
        self.land_game(1)
        self.git("branch", "-f", "base")
        self.assertRegex(self.status(), rf"due soon: {short} \(merged \d\d:\d\d\) may touch saved data \(Save\.java: CompoundTag\): a run is due in 4 more game-code merges")
        # A second such merge shares the run: the first one's clock stands.
        self.saved("Other")
        line, _ = self.run_tool()
        self.assertRegex(line, rf"due soon: {short} .* a run is due in 3 more game-code merges")
        # Docs do not move it.
        self.write("docs/x.md", "x\n")
        self.commit("docs")
        self.assertIn("in 3 more game-code merges", self.run_tool()[0])
        # Five game-code merges after it: due now.
        self.land_game(2)
        self.git("branch", "-f", "base")
        self.assertIn("in 1 more game-code merge or", self.status())
        self.land_game(1)
        line, _ = self.run_tool()
        self.assertRegex(line, rf"due now: {short} \(merged \d\d:\d\d\) may touch saved data \(Save\.java: CompoundTag\), and 5 game-code merges have landed since \(9 of 10 game-code merges\)\. Record the green GitHub run")

    def test_an_hour_after_a_saved_data_merge_a_run_is_due_now(self):
        self.saved()
        self.git("branch", "-f", "base")
        self.assertIn("due soon", self.status())
        self.assertIn("due soon", self.status(later=3500))
        self.assertRegex(self.status(later=3700), r"due now: \w{9} \(merged \d\d:\d\d\) may touch saved data .*, and an hour has passed \(4 of 10 game-code merges\)")
        # The next ship says so too, whatever it changes.
        self.write("docs/x.md", "x\n")
        self.commit("docs")
        self.assertIn("and an hour has passed", self.run_tool(later=3700)[0])

    # The ceiling: a run that is due and not run for an hour, or with five more game-code merges on top, is overdue.
    def test_a_due_run_is_overdue_after_an_hour_or_five_more_game_code_merges(self):
        self.land_game(7)
        self.assertIn("due now: 10 of 10", self.status())
        self.assertIn("due now: 10 of 10", self.status(later=3500))
        self.assertRegex(self.status(later=3700), r"overdue: 10 of 10 game-code merges\. Due since \d\d:\d\d, and that is over an hour: finish the ship in hand, then record the green GitHub run that holds them \(python3 tools/ci_gh.py --record\)")
        self.land_game(4)
        self.assertIn("due now: 14 of 10", self.status())
        self.land_game(1)
        self.assertRegex(self.status(), r"overdue: 15 of 10 game-code merges\. Due since \d\d:\d\d, and 5 more game-code merges have landed on top")
        # The ship that makes it the fifth is told so.
        self.git("branch", "-f", "base", "HEAD~1")
        self.assertIn("overdue: 15 of 10", self.run_tool()[0])

    def test_a_saved_data_merge_is_overdue_two_hours_on_or_ten_merges_on(self):
        self.saved()
        self.git("branch", "-f", "base")
        self.assertIn("due now", self.status(later=3700))
        self.assertRegex(self.status(later=7300), r"overdue: \w{9} \(merged \d\d:\d\d\) may touch saved data .*and an hour has passed \(4 of 10 game-code merges\)\. Due since \d\d:\d\d, and that is over an hour")
        self.land_game(5)
        self.assertIn("due now", self.status())
        self.assertIn("5 game-code merges have landed since (9 of 10", self.status())

    def test_a_recorded_run_clears_what_waited(self):
        self.saved()
        ran = self.rev("HEAD")
        self.land_game(1)
        self.write("HANDOFF.md", f"**Full CI** last ran green on {ran[:9]} (today, on the Omen, 1194 s). When it runs, who runs it\n")
        self.commit("the full CI is green")
        self.assertEqual("Full CI: not due: 1 of 10 game-code merges, no saved-data, chunk or restart-test change.", self.status(later=7200))

    def test_saved_data_is_due_now_and_named(self):
        self.write(JAVA + "body/Body.java", "class Body { void save(CompoundTag tag) {} }\n")
        self.commit("save")
        line, handoff = self.run_tool("--bump")
        self.assertIn("due soon: this merge may touch saved data (Body.java: CompoundTag)", line)
        self.assertTrue(line.endswith("(4 of 10 game-code merges)."), line)

    def test_a_codec_field_is_saved_data(self):
        self.write(JAVA + "replicator/Job.java", "class Job { Codec<Job> C = r.group(Codec.INT.optionalFieldOf(\"id\", 0).forGetter(Job::id)); }\n")
        self.commit("a field")
        line, handoff = self.run_tool("--bump")
        self.assertIn("due soon: this merge may touch saved data (Job.java: optionalFieldOf)", line)
        self.settle()
        self.write(JAVA + "replicator/Order.java", "class Order { Codec<Order> C = r.group(Codec.INT.fieldOf(\"id\").forGetter(Order::id)); }\n")
        self.commit("a required field")
        line, _ = self.run_tool()
        self.assertIn("may touch saved data (Order.java: fieldOf)", line)

    def test_a_key_a_hand_written_save_writes_or_reads_is_saved_data(self):
        # As ShipSpeeds' tick and kept went in on 2026-11-29: no type name on the changed lines.
        self.write(JAVA + "ship/motion/Rows.java", "class Rows { void save(T tag, R s) { tag.putLong(\"tick\", s.tick()); } }\n")
        self.commit("a saved key")
        line, _ = self.run_tool("--bump")
        self.assertIn("may touch saved data (Rows.java: putLong)", line)
        self.settle()
        self.write(JAVA + "ship/motion/Load.java", "class Load { long t(T tag) { return tag.contains(\"tick\", Tag.TAG_LONG) ? 1 : 0; } }\n")
        self.commit("a read key")
        line, _ = self.run_tool()
        self.assertIn("may touch saved data (Load.java: TAG_LONG)", line)

    def test_a_key_a_payload_writes_is_not_saved_data(self):
        self.write(JAVA + "network/SyncPayload.java", "class SyncPayload { void w(T tag) { tag.putBoolean(\"lit\", true); } }\n")
        self.commit("payload")
        line, _ = self.run_tool()
        self.assertIn("not due", line)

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

    def test_a_stored_word_in_a_payload_is_still_saved_data(self):
        self.write(JAVA + "network/SavePayload.java", "class SavePayload { void handle() { new SavedData(); } }\n")
        self.commit("a payload that stores")
        line, _ = self.run_tool()
        self.assertIn("may touch saved data (SavePayload.java: SavedData)", line)

    def test_a_restart_test_line_says_the_count(self):
        self.write(JAVA + "gametest/RestartGameTests.java", "class RestartGameTests {}\n")
        self.write(JAVA + "body/Body.java", "class Body { int mass; }\n")
        self.commit("restart and code")
        line, _ = self.run_tool()
        self.assertTrue(line.endswith("(4 of 10 game-code merges)."), line)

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
        self.assertIn("due soon: this merge changes a restart test (RestartGameTests.java)", line)

    def test_a_restart_test_in_an_area_folder_is_due_now(self):
        # GameTest classes may sit in area folders since gametest-walk-recursive (2026-12-04).
        self.write(JAVA + "gametest/ships/RestartShipGameTests.java", "class RestartShipGameTests {}\n")
        self.commit("restart in a folder")
        line, _ = self.run_tool("--bump")
        self.assertIn("due soon: this merge changes a restart test (RestartShipGameTests.java)", line)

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
        self.settle()

    def test_a_restart_pair_in_another_class_is_due_now(self):
        self.write(JAVA + "gametest/ShipGameTests.java", "class ShipGameTests {\n"
                   "    public static void aShipKeepsItsSpeedBeforeRestart(GameTestHelper helper) {\n"
                   "    }\n"
                   "}\n")
        self.commit("restart pair")
        line, handoff = self.run_tool("--bump")
        self.assertIn("due soon: this merge changes a restart test (ShipGameTests.java)", line)

    def test_a_change_inside_a_restart_tests_body_is_due_now(self):
        self.ship_tests()
        self.write(JAVA + "gametest/ShipGameTests.java", self.SHIP_TESTS.replace("        int speed = 1;\n    }\n}", "        int speed = 2;\n    }\n}"))
        self.commit("restart body")
        line, _ = self.run_tool()
        self.assertIn("due soon: this merge changes a restart test (ShipGameTests.java)", line)

    def test_a_change_beside_a_restart_test_is_not_due(self):
        self.ship_tests()
        self.write(JAVA + "gametest/ShipGameTests.java", self.SHIP_TESTS.replace("        int speed = 1;\n    }\n\n", "        int speed = 2;\n    }\n\n", 1))
        self.commit("other test")
        line, _ = self.run_tool()
        self.assertIn("not due: no game code changed", line)

    def test_a_restart_test_listed_in_the_workflow_is_due_now(self):
        self.write(".github/workflows/build.yml", "jobs:\n  restart:\n    strategy:\n      matrix:\n        test:\n          - aLinkOutlivesACrash\n")
        self.commit("workflow")
        self.settle()
        self.write(".github/workflows/build.yml", "jobs:\n  restart:\n    strategy:\n      matrix:\n        test:\n          - aLinkOutlivesACrash\n          - aShipKeepsItsSpeed\n")
        self.commit("listed")
        line, _ = self.run_tool()
        self.assertIn("due soon: this merge changes a restart test (build.yml)", line)
        self.settle()
        self.write(".github/workflows/build.yml", "jobs:\n  restart:\n    # Each on its own machine.\n    strategy:\n      matrix:\n        test:\n          - aLinkOutlivesACrash\n          - aShipKeepsItsSpeed\n")
        self.commit("a comment")
        line, _ = self.run_tool()
        self.assertIn("not due", line)

    def test_a_save_word_in_a_gametest_is_not_saved_data(self):
        self.write(JAVA + "gametest/BodyGameTests.java", "class BodyGameTests { CompoundTag tag; }\n")
        self.commit("test")
        line, _ = self.run_tool()
        self.assertIn("not due", line)

    # --land: the count is read from git, so the merge tree is never changed; the line is said again when main moved.
    def landing(self, moved):
        self.git("checkout", "-q", "-b", "other")
        if moved:
            self.write(JAVA + "body/Other.java", "class Other {}\n")
            self.commit("other")
        self.git("checkout", "-q", "main")
        self.write(JAVA + "body/Body.java", "class Body { int speed; }\n")
        self.commit("mine")
        tree = subprocess.run(["git", "merge-tree", "--write-tree", "other", "main"], capture_output=True, text=True, check=True).stdout.strip()
        done = subprocess.run([sys.executable, str(TOOL), "--land", tree, "main", "other"], capture_output=True, text=True, check=True)
        lines = done.stdout.strip().splitlines()
        return tree, lines[0], lines[1] if len(lines) > 1 else None

    def test_a_landing_onto_a_main_that_moved_counts_both_and_keeps_the_tree(self):
        merged, tree, line = self.landing(moved=True)
        self.assertEqual(merged, tree)
        self.assertIn("not due: 5 of 10 game-code merges", line)
        self.assertIn("Counted again at the landing: main moved during the checks.", line)

    def test_a_landing_onto_the_main_it_was_checked_on_says_nothing_more(self):
        merged, tree, line = self.landing(moved=False)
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
        self.settle()

    def test_a_new_getUpdateTag_is_not_saved_data(self):
        self.chamber("class Chamber {\n    int n;\n}\n")
        self.write(JAVA + "machine/Chamber.java", "class Chamber {\n    int n;\n\n    @Override\n    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {\n        return saveCustomOnly(registries);\n    }\n}\n")
        self.commit("sync it")
        line, handoff = self.run_tool("--bump")
        self.assertIn("not due: 4 of 10 game-code merges", line)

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

    def test_a_big_change_starts_git_a_few_times_not_once_a_line(self):
        # A model's file with no save word, and a sync method with many: the first must not be read at all, the second once a side.
        self.chamber("class Chamber {\n    int n;\n}\n")
        self.write("src/main/resources/assets/void_reclaimer/geo/big.geo.json", "".join(f'"cube_{i}": {i},\n' for i in range(400)))
        puts = "".join(f"        CompoundTag t{i} = new CompoundTag();\n" for i in range(400))
        self.write(JAVA + "machine/Chamber.java", "class Chamber {\n    int n;\n\n    public CompoundTag getUpdateTag(HolderLookup.Provider r) {\n" + puts + "        return t0;\n    }\n}\n")
        self.commit("a model and a long sync method")
        real = shutil.which("git")
        with tempfile.TemporaryDirectory() as shim:
            log = pathlib.Path(shim) / "starts"
            wrapper = pathlib.Path(shim) / "git"
            wrapper.write_text(f'#!/bin/sh\necho "$*" >> "{log}"\nexec "{real}" "$@"\n')
            wrapper.chmod(0o755)
            path, os.environ["PATH"] = os.environ["PATH"], shim + os.pathsep + os.environ["PATH"]
            try:
                line, _ = self.run_tool()
            finally:
                os.environ["PATH"] = path
            starts = log.read_text().splitlines()
        self.assertIn("not due: 4 of 10 game-code merges", line)
        self.assertLess(len(starts), 80, f"{len(starts)} git starts for one branch")
        self.assertEqual([], [s for s in starts if s.startswith("show ") and "big.geo.json" in s])


if __name__ == "__main__":
    unittest.main()
