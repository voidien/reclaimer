#!/usr/bin/env python3
"""tools/plan_progress.py (n1203s-i-plan-progress) on a scratch git repository and small fixture plans, never the live ones: a slug
counts only by a "Merge <slug>: " merge on the branch's first-parent line, whole; the plan's name comes from its title, else the
file's name, else NAME=; --list prints the slugs left in the plan's order.

    python3 tools/test_plan_progress.py
"""
import contextlib
import io
import json
import os
import pathlib
import shutil
import subprocess
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import plan_progress  # noqa: E402


def git(repo, *args):
    subprocess.run(["git", *args], cwd=repo, check=True, capture_output=True)


def land(repo, branch, subject, extra=None):
    """A branch with one commit, merged onto main the way tools/land.sh does: --no-ff with SUBJECT."""
    git(repo, "checkout", "-q", "-b", branch, "main")
    git(repo, "commit", "-q", "--allow-empty", "-m", branch + ": work")
    if extra:
        extra()
    git(repo, "checkout", "-q", "main")
    git(repo, "merge", "-q", "--no-ff", "-m", subject, branch)


class PlanProgress(unittest.TestCase):
    def setUp(self):
        self.repo = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.repo, True)
        git(self.repo, "init", "-q", "-b", "main")
        git(self.repo, "config", "user.email", "t@t")
        git(self.repo, "config", "user.name", "t")
        git(self.repo, "commit", "-q", "--allow-empty", "-m", "start")
        land(self.repo, "alpha", "Merge alpha: alpha: the first step")
        # Landed with a longer slug only: "beta" itself has not landed.
        land(self.repo, "beta-2", "Merge beta-2: beta-2: a later fix")

        def side():
            # Merged into this branch before it landed: on main, but not on its first-parent line.
            git(self.repo, "checkout", "-q", "-b", "delta", "main")
            git(self.repo, "commit", "-q", "--allow-empty", "-m", "delta: work")
            git(self.repo, "checkout", "-q", "gamma")
            git(self.repo, "merge", "-q", "--no-ff", "-m", "Merge delta: delta: only into gamma", "delta")
        land(self.repo, "gamma", "Merge gamma: gamma: the third step", side)
        # A commit that only names a slug, straight on main.
        git(self.repo, "commit", "-q", "--allow-empty", "-m", "Merge epsilon: not a merge commit")
        git(self.repo, "update-ref", "refs/remotes/origin/main", "main")
        self.plans = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.plans, True)

    def plan(self, name, data):
        path = pathlib.Path(self.plans, name)
        path.write_text(json.dumps(data))
        return str(path)

    def run_tool(self, *args):
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = plan_progress.main(list(args), cwd=self.repo)
        return code, out.getvalue(), err.getvalue()

    def five(self):
        # Out of order in the file, so --list must sort by "order".
        return {"title": "Fixture Plan", "prs": [
            {"order": 5, "slug": "epsilon", "kind": "client", "dependsOn": []},
            {"order": 3, "slug": "gamma", "kind": "client", "dependsOn": ["alpha"]},
            {"order": 1, "slug": "alpha", "kind": "server", "dependsOn": []},
            {"order": 2, "slug": "beta", "kind": "client", "dependsOn": []},
            {"order": 4, "slug": "delta", "kind": "client", "dependsOn": []}]}

    def test_only_first_parent_merges_count_whole(self):
        code, out, _ = self.run_tool(self.plan("five.json", self.five()))
        self.assertEqual(0, code)
        self.assertEqual("Fixture Plan 2/5\n", out)

    def test_list_gives_the_slugs_left_in_order(self):
        code, out, _ = self.run_tool("--list", self.plan("five.json", self.five()))
        self.assertEqual(0, code)
        self.assertEqual("Fixture Plan 2/5\nFixture Plan, 3 left:\n  2 beta\n  4 delta\n  5 epsilon\n", out)

    def test_names_from_title_file_or_argument_on_one_line(self):
        bare = self.plan("bare-plan.json", [{"slug": "zeta"}, {"slug": "alpha"}])
        named = self.plan("named.json", {"prs": [{"slug": "gamma"}]})
        code, out, _ = self.run_tool(self.plan("five.json", self.five()), bare, "Short=" + named, "--list")
        self.assertEqual(0, code)
        lines = out.splitlines()
        self.assertEqual("Fixture Plan 2/5, bare-plan 1/2, Short 1/1", lines[0])
        # With no order, a plan keeps the file's order.
        self.assertIn("bare-plan, 1 left:\n  - zeta\nShort, 0 left:", out)

    def test_another_ref_is_read_when_asked(self):
        git(self.repo, "branch", "old", "main~3")
        code, out, _ = self.run_tool("--ref", "old", self.plan("five.json", self.five()))
        self.assertEqual(0, code)
        self.assertEqual("Fixture Plan 1/5\n", out)

    def test_bad_input_exits_two(self):
        good = self.plan("five.json", self.five())
        for args in ([], ["--what", good], [self.plan("empty.json", {"prs": [{"kind": "x"}]})],
                     [str(pathlib.Path(self.plans, "missing.json"))], ["--ref", "no-such-ref", good]):
            code, out, err = self.run_tool(*args)
            self.assertEqual(2, code, args)
            self.assertEqual("", out, args)
            self.assertIn("plan_progress.py:", err, args)

    def test_read_prs_splits_the_path_from_its_comment_and_reads_both_schemas(self):
        cp = {"slug": "control-tab", "order": 4, "title": " A tab ", "kind": "client", "dependsOn": ["a", "b"],
              "create": ["src/A.java (a plain Screen, 320 x 236)", "src/B.java"], "change": ["src/A.java (again)", "docs/ui.md (line 14)"],
              "playerText": ['tab.control = "Control"']}
        vk = {"slug": "vkit-labels", "order": 3, "depends_on": ["vkit-base"], "files": ["tools/x.py (the lot)", "  "],
              "clientLook": ["/vrphoto screen vanilla_chest 6: the title reads light"]}
        prs, warnings = plan_progress.read_prs(self.plan("two.json", {"prs": [cp, vk, {"slug": "control-tab"}, {"slug": "bare"}]}))
        self.assertEqual([pr["slug"] for pr in prs], ["control-tab", "vkit-labels", "bare"])
        first, second, bare = prs
        self.assertEqual(first["paths"], ["src/A.java", "src/B.java", "docs/ui.md"], "the comment is cut and a path counts once")
        self.assertEqual((first["depends_on"], first["title"], first["kind"], first["order"]), (["a", "b"], "A tab", "client", 4))
        self.assertEqual(first["player_text"], ['tab.control = "Control"'])
        self.assertEqual((second["paths"], second["depends_on"]), (["tools/x.py"], ["vkit-base"]), "the files field and the depends_on spelling")
        self.assertEqual(second["player_text"], ["/vrphoto screen vanilla_chest 6: the title reads light"])
        self.assertEqual((bare["paths"], bare["depends_on"], bare["player_text"], bare["title"], bare["order"]), ([], [], [], None, None))
        self.assertEqual(warnings, [])

    def test_a_plan_with_neither_player_text_field_gives_a_warning(self):
        prs, warnings = plan_progress.read_prs(self.plan("none.json", [{"slug": "a", "files": ["x.py"]}]))
        self.assertEqual(len(prs), 1)
        self.assertEqual(len(warnings), 1)
        self.assertIn("player-text field", warnings[0])
        # an empty field still counts as the schema having one
        self.assertEqual(plan_progress.read_prs(self.plan("empty.json", [{"slug": "a", "playerText": []}]))[1], [])
        self.assertEqual(plan_progress.read_prs(self.plan("look.json", [{"slug": "a", "clientLook": []}]))[1], [])

    def test_read_prs_fails_like_read_plan_on_a_bad_file(self):
        with self.assertRaises(plan_progress.PlanError):
            plan_progress.read_prs(str(pathlib.Path(self.plans, "missing.json")))
        with self.assertRaises(plan_progress.PlanError):
            plan_progress.read_prs(self.plan("nope.json", {"prs": [{"kind": "x"}]}))


if __name__ == "__main__":
    unittest.main()
