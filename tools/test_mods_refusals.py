#!/usr/bin/env python3
"""tools/mods_refusals.py on a throwaway repository: python3 tools/test_mods_refusals.py"""
import json
import os
import pathlib
import subprocess
import sys
import tempfile
import unittest

TOOL = pathlib.Path(__file__).resolve().parent / "mods_refusals.py"
MOD = "tools/claude-mods/guard/"
TEST = "test('a', () => {})\n// refusals:begin\ntest('every listed refusal still refuses', () => { for (const entry of refusals) check(entry) })\n// refusals:end\n"


def listed(*entries):
    return "// words\nexport const refusals: Refusal[] = " + json.dumps(list(entries), indent=1) + "\n"


PUSH = {"id": "push-main", "call": {"tool": "Bash", "command": "git push origin main"}, "deny": "main moves only"}
PKILL = {"id": "pkill-f", "call": {"tool": "Bash", "command": "pkill -f x"}, "deny": "matches the shell"}


class Refusals(unittest.TestCase):
    def setUp(self):
        self.dir = tempfile.TemporaryDirectory()
        self.cwd = os.getcwd()
        os.chdir(self.dir.name)
        self.git("init", "-q", "-b", "main")
        self.write(MOD + ".claude-plugin/plugin.json", '{"name": "guard", "version": "0.1.0"}\n')
        self.write(MOD + "tests/refusals.ts", listed(PUSH, PKILL))
        self.write(MOD + "tests/guard.test.ts", TEST)
        self.commit("base")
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

    def run_tool(self):
        done = subprocess.run([sys.executable, str(TOOL), "base"], capture_output=True, text=True)
        return done.returncode, done.stdout

    def test_nothing_changed_and_a_new_refusal_pass(self):
        self.assertEqual((0, "ok  2 refusals held\n"), self.run_tool())
        self.write(MOD + "tests/refusals.ts", listed(PUSH, PKILL, {"id": "new-rule", "call": {"tool": "Bash", "command": "x"}, "deny": "no"}))
        self.write(MOD + "tests/guard.test.ts", "test('b', () => {})\n" + TEST)
        self.assertEqual((0, "ok  3 refusals held\n"), self.run_tool())

    def test_a_refusal_taken_out_fails_until_a_row_approves_it(self):
        self.write(MOD + "tests/refusals.ts", listed(PUSH))
        code, out = self.run_tool()
        self.assertEqual(1, code)
        self.assertIn("WEAKENED  guard/pkill-f: taken out.", out)
        self.assertIn("waits for the owner's Keep", out)
        self.write("tools/claude-mods/approved-weakenings.md", "# Approved\n\n- n1128b-guard-drop-pkill: guard/pkill-f\n")
        self.assertEqual((0, "ok  1 refusals held; 1 weakening approved by a row\n"), self.run_tool())
        # A line with no row id, or naming another refusal, approves nothing.
        self.write("tools/claude-mods/approved-weakenings.md", "- yes: guard/pkill-f\n- n1128b-guard-drop-pkill: guard/push-main\n")
        self.assertEqual(1, self.run_tool()[0])

    def test_a_refusal_changed_fails(self):
        for looser in (dict(PUSH, deny="."), dict(PUSH, call={"tool": "Bash", "command": "git push origin main --dry-run"})):
            self.write(MOD + "tests/refusals.ts", listed(looser, PKILL))
            code, out = self.run_tool()
            self.assertEqual(1, code, looser)
            self.assertIn("WEAKENED  guard/push-main: changed.", out)

    def test_the_test_that_holds_the_list_changed_or_gone_fails(self):
        self.write(MOD + "tests/guard.test.ts", TEST.replace("check(entry)", "void entry"))
        code, out = self.run_tool()
        self.assertEqual(1, code)
        self.assertIn("WEAKENED  guard/the-test-that-holds-the-list: changed or gone.", out)
        self.write(MOD + "tests/guard.test.ts", "test('a', () => {})\n")
        self.assertEqual(1, self.run_tool()[0])

    def test_a_list_gone_or_unreadable_or_a_mod_removed_fails(self):
        os.remove(MOD + "tests/refusals.ts")
        code, out = self.run_tool()
        self.assertEqual(1, code)
        self.assertIn("WEAKENED  guard/push-main: its list is gone or cannot be read.", out)
        self.write(MOD + "tests/refusals.ts", "export const refusals: Refusal[] = [ {broken\n")
        self.assertEqual(1, self.run_tool()[0])
        subprocess.run(["rm", "-rf", "tools/claude-mods/guard"], check=True)
        self.assertEqual(1, self.run_tool()[0])

    def test_a_mod_that_is_new_holds_nothing_yet(self):
        self.write("tools/claude-mods/solo/.claude-plugin/plugin.json", '{"name": "solo", "version": "0.1.0"}\n')
        self.write("tools/claude-mods/solo/tests/refusals.ts", listed({"id": "install-check", "deny": "No stretch"}))
        self.assertEqual((0, "ok  3 refusals held\n"), self.run_tool())

    # The hidden forms (tests/hidden.ts): an entry gone or changed is a weakening, a limit added or changed is one too, and a
    # limit taken away is not.
    def hidden(self, *rows):
        self.write(MOD + "tests/hidden.ts", "// forms\nexport const hidden: Hidden[] = " + json.dumps(list(rows), indent=1) + "\n")

    def held_hidden(self):
        self.write(MOD + "tests/guard.test.ts", TEST + "// hidden:begin\ntest('hidden', () => { for (const v of hidden) check(v) })\n// hidden:end\n")

    def test_a_hidden_form_taken_out_changed_or_given_a_limit_fails_and_a_limit_taken_away_passes(self):
        PUSH_DQ = {"id": "pushes-3", "command": 'echo "$(git push origin main)"', "world": "worktree", "runs": True}
        HELD = {"id": "pushes-9", "command": "$(echo git) push origin main", "world": "worktree", "runs": True, "limit": "built at run time"}
        self.hidden(PUSH_DQ, HELD)
        self.held_hidden()
        self.commit("hidden forms")
        self.git("branch", "-f", "base")
        self.assertEqual((0, "ok  2 refusals held, 2 hidden forms held\n"), self.run_tool())
        # A limit taken away: the guard now refuses it, and nothing is asked.
        self.hidden(PUSH_DQ, {k: v for k, v in HELD.items() if k != "limit"})
        self.assertEqual(0, self.run_tool()[0])
        # A limit added.
        self.hidden(dict(PUSH_DQ, limit="not read"), HELD)
        code, out = self.run_tool()
        self.assertEqual(1, code)
        self.assertIn("WEAKENED  guard/pushes-3: limit added or widened.", out)
        # A limit reworded counts as widened.
        self.hidden(PUSH_DQ, dict(HELD, limit="anything built"))
        self.assertIn("WEAKENED  guard/pushes-9: limit added or widened.", self.run_tool()[1])
        # Taken out, or changed in what it holds.
        self.hidden(HELD)
        self.assertIn("WEAKENED  guard/pushes-3: taken out.", self.run_tool()[1])
        self.hidden(dict(PUSH_DQ, runs=False), HELD)
        self.assertIn("WEAKENED  guard/pushes-3: changed.", self.run_tool()[1])
        # The test that holds the hidden forms, changed.
        self.hidden(PUSH_DQ, HELD)
        self.write(MOD + "tests/guard.test.ts", TEST + "// hidden:begin\ntest('hidden', () => {})\n// hidden:end\n")
        self.assertIn("WEAKENED  guard/the-test-that-holds-the-hidden-list: changed or gone.", self.run_tool()[1])


if __name__ == "__main__":
    unittest.main()
