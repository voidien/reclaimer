#!/usr/bin/env python3
"""Counts how much of a PR plan has landed on main (the owner, 2026-12-03, n1203s-i-plan-progress): one line for every plan given,
in place of a count made by hand in each report.

    python3 tools/plan_progress.py [--list] [--ref REF] PLAN.json [NAME=PLAN.json ...]
        prints "Control Panel 6/64, kit 3 2/22": for each plan, its slugs that have landed out of all its slugs.
        --list  also prints each plan's slugs still to land, in the plan's order, one a line: "  7 control-back-to-tab".
        --ref   the branch read, origin/main by default. It is read as it is: run `git fetch` first for the forge's latest.

A plan is a JSON file holding a list of PRs, either the file itself or its "prs" list; each PR has a "slug" and may have an
"order" (the plan's PR number: the list is sorted by it when every PR has one, else kept in the file's order). read_prs (used by Mission Control) reads
the rest whole: title, kind, dependsOn or depends_on, the files from create, change or files, and the player text from playerText or
clientLook; the command line reads only slugs and order. A plan's name is its "title" field, else its "name", else the file's name
without ".json"; NAME=PLAN.json names it on the command line instead.

A slug has landed when a merge on REF's first-parent line has the subject "Merge <slug>: ..." (how tools/land.sh merges a
branch), the slug whole: "vkit-base-2" does not land "vkit-base". A merge reached only through a branch's own history (a
"Merge main" or a branch merged into another before it landed) does not count, and neither does a commit that only names a slug.

Exit status: 0 after printing, 2 for a bad argument, a plan that cannot be read or one with no slugs, or a REF git cannot read.
"""
import json
import pathlib
import re
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
MERGE = re.compile(r"^Merge ([A-Za-z0-9._/-]+): ")


class PlanError(Exception):
    pass


def landed(cwd, ref="origin/main"):
    """The slugs merged onto REF's first-parent line, from the merges' subjects."""
    run = subprocess.run(["git", "log", ref, "--first-parent", "--merges", "--format=%s", "--"], cwd=cwd,
                         capture_output=True, text=True)
    if run.returncode != 0:
        raise PlanError("git cannot read %s: %s" % (ref, run.stderr.strip().splitlines()[-1] if run.stderr.strip() else "?"))
    slugs = set()
    for subject in run.stdout.splitlines():
        match = MERGE.match(subject)
        if match:
            slugs.add(match.group(1))
    return slugs


def load_prs(arg):
    """(name or None, the plan's data, [its PR dicts with a slug, in the plan's order], the path) for one argument: PLAN.json or
    NAME=PLAN.json. What read_plan and read_prs both start from."""
    name = None
    path = pathlib.Path(arg)
    if "=" in arg and not path.is_file():
        name, _, rest = arg.partition("=")
        path = pathlib.Path(rest)
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, ValueError) as error:
        raise PlanError("cannot read the plan %s: %s" % (path, error))
    prs = data.get("prs") if isinstance(data, dict) else data
    if not isinstance(prs, list):
        raise PlanError("%s has no list of PRs (the file itself, or its \"prs\")" % path)
    prs = [pr for pr in prs if isinstance(pr, dict) and isinstance(pr.get("slug"), str) and pr["slug"]]
    if not prs:
        raise PlanError("%s lists no PR with a slug" % path)
    if all(isinstance(pr.get("order"), (int, float)) for pr in prs):
        prs = sorted(prs, key=lambda pr: pr["order"])
    return name, data, prs, path


def read_plan(arg):
    """(name, [slugs in order]) for one command-line argument: PLAN.json or NAME=PLAN.json."""
    name, data, prs, path = load_prs(arg)
    if not name and isinstance(data, dict):
        name = next((data[key] for key in ("title", "name") if isinstance(data.get(key), str) and data[key].strip()), None)
    if not name:
        name = path.name[:-5] if path.name.endswith(".json") else path.name
    slugs = []
    for pr in prs:
        if pr["slug"] not in slugs:
            slugs.append(pr["slug"])
    orders = {pr["slug"]: pr.get("order") for pr in reversed(prs)}
    return name.strip(), slugs, orders


def strings(value):
    """A field as a list of non-empty strings: a list's strings, or a lone string as one."""
    if isinstance(value, str):
        value = [value]
    return [item.strip() for item in value if isinstance(item, str) and item.strip()] if isinstance(value, list) else []


def read_prs(arg):
    """(prs, warnings) for one plan argument: every PR whole, as {slug, order, title, kind, depends_on, paths, player_text}, in the plan's
    order, a slug once (its first entry).
      depends_on   "dependsOn" or "depends_on" (the two schemas the plans use).
      paths        the files the PR creates or changes: the items of "create", "change" and "files", each cut at its first " (" (the
                   comment after the path), a path once.
      player_text  the lines a player reads, from "playerText" or "clientLook" (the two schemas): [] when the PR has none.
    `warnings` are plain sentences about the plan itself: today, that no PR has either player-text field, so nothing can say which PRs
    need a look in a client."""
    _, _, prs, _ = load_prs(arg)
    out, seen = [], set()
    for pr in prs:
        if pr["slug"] in seen:
            continue
        seen.add(pr["slug"])
        paths = []
        for field in ("create", "change", "files"):
            for item in strings(pr.get(field)):
                path = item.split(" (")[0].strip()
                if path and path not in paths:
                    paths.append(path)
        depends = []
        for field in ("dependsOn", "depends_on"):
            for item in strings(pr.get(field)):
                if item not in depends:
                    depends.append(item)
        order = pr.get("order")
        title = pr.get("title")
        kind = pr.get("kind")
        out.append({"slug": pr["slug"], "order": order if isinstance(order, (int, float)) and not isinstance(order, bool) else None,
                    "title": title.strip() if isinstance(title, str) and title.strip() else None,
                    "kind": kind.strip() if isinstance(kind, str) and kind.strip() else None,
                    "depends_on": depends, "paths": paths,
                    "player_text": strings(pr.get("playerText")) + strings(pr.get("clientLook"))})
    warnings = []
    if not any("playerText" in pr or "clientLook" in pr for pr in prs):
        warnings.append("The plan has no player-text field (playerText or clientLook), so it cannot say which PRs need a look in a client.")
    return out, warnings


def main(argv=None, cwd=ROOT):
    args = list(sys.argv[1:] if argv is None else argv)
    if any(arg in ("-h", "--help") for arg in args):
        print(__doc__.strip())
        return 0
    show = "--list" in args
    args = [arg for arg in args if arg != "--list"]
    ref = "origin/main"
    if "--ref" in args:
        at = args.index("--ref")
        if at + 1 >= len(args):
            print("plan_progress.py: --ref takes a branch", file=sys.stderr)
            return 2
        ref = args[at + 1]
        del args[at:at + 2]
    unknown = [arg for arg in args if arg.startswith("-")]
    if unknown or not args:
        print("plan_progress.py: usage: [--list] [--ref REF] PLAN.json [NAME=PLAN.json ...]%s"
              % (" (unknown: %s)" % " ".join(unknown) if unknown else ""), file=sys.stderr)
        return 2
    try:
        plans = [read_plan(arg) for arg in args]
        done = landed(cwd, ref)
    except PlanError as error:
        print("plan_progress.py: %s" % error, file=sys.stderr)
        return 2
    print(", ".join("%s %d/%d" % (name, sum(1 for slug in slugs if slug in done), len(slugs)) for name, slugs, _ in plans))
    if show:
        for name, slugs, orders in plans:
            left = [slug for slug in slugs if slug not in done]
            print("%s, %d left:" % (name, len(left)))
            for slug in left:
                order = orders.get(slug)
                print("  %s %s" % ("-" if order is None else ("%g" % order), slug))
    return 0


if __name__ == "__main__":
    sys.exit(main())
