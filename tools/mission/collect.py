#!/usr/bin/env python3
"""Mission Control's collector (the owner's go, 2026-12-03): one snapshot of the mod's development, read from files already on disk.

    python3 tools/mission/collect.py [--hours N] [--json]
    python3 tools/mission/collect.py --overnight [--since handoff|6h|24h|HH:MM] [--json]   (the overnight report as text)

It costs no model tokens: it never asks a Claude session anything, and it never writes what it reads. Python standard library only.
The snapshot is a dict printed as JSON (--json) or as a short text table:

  agents    one card for each workflow agent and Agent-tool subagent whose transcript changed in the last N hours (default 24): run
            and workflow name, label and its tier tag, the model of its last turn (the real one), phase, state (started, finished,
            failed), worktree and branch the label or the prompt names, the last tool and its first 80 characters, last activity and
            idle seconds, the context size (the last turn's input + cache read + cache creation), output tokens so far, and for a
            finished agent the result's merged, mergeHash and first problem.
  sessions  one line for each main-session transcript changed in the window: model, context size, last activity.
  pipeline  the last 15 first-parent merges of origin/main, worktrees holding work (commits not on main or changed files, each with its
            changed files, also a tree on main with changed tracked files), tools/ci_due.py's line, the last full CI run, the progress
            of each PR plan found, the newest handoff files.
  live_work the trees that hold work, each with its changed files, the agents working in it, whether it is live now and a plain label.
  queue     the heavy lock's holder and the waiters, from tools/heavy.sh --queue.
  timeline  events newest first, each with time, kind and one line (workflow and agent started or finished, a handoff written, a merge on
            main, a full CI run, a heavy job's end with its exit, and the events another machine posted to the inbox, inbox.py); and
            overnight_report(), the counts and lists of what happened since a time (the server's /api/overnight).
  sections  for each section of the map (sections.json) the merges of the last 30 days placed in it, the live work and the plan PRs
            not built (mission-sections-collect), and its open problems, approved ideas and ideas from the docs at origin/main and
            the Running page's file (collect_section_notes, mission-section-ideas), and its older merges by week, then by month
            (section_history, mission-section-history); glance.sections is its slim view.
  glance    what the page shows first (tools/mission/glance.py, 2026-12-04): right now, needs you, health, the last 12 hours, the work
            by lane with one line per PR, and the problems worth a look apart from the routine ones.

Transcripts are large, so only files changed in the window are opened, and a big one only at its tail (its output-token count is
then a lower bound: "output_partial"). The file reading is at the edges (collect_*), everything else is a pure function of lines.
"""
import argparse
import concurrent.futures
import datetime
import glob
import hashlib
import json
import math
import os
import re
import subprocess
import sys
import threading
import time

sys.dont_write_bytecode = True  # it writes nothing, not even a .pyc of plan_progress (a stale .pyc reruns old code)

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
THRESHOLDS_FILE = os.path.join(HERE, "thresholds.json")  # the alert limits (glance.read_limits says which keys)
PROJECTS = os.path.expanduser("~/.claude/projects/-home-void-Projects-reclaimer")
AUDIT = os.path.expanduser("~/Projects/reclaimer-audit")
if os.path.join(ROOT, "tools") not in sys.path:
    sys.path.insert(0, os.path.join(ROOT, "tools"))
if HERE not in sys.path:
    sys.path.insert(0, HERE)
import glance  # noqa: E402  (pure functions over a snapshot: the page's summary and lanes)
import progress_fold  # noqa: E402  (the fold's own Closes: pattern, read here and never copied)
import sections  # noqa: E402  (a merge subject made into the plain title the owner reads)
import ci_due  # noqa: E402  (LAST_RUN: the line of HANDOFF.md that names the last green full run; imported, never copied)
import cost  # noqa: E402  (what an agent probably cost: its transcript's token counts times prices.json)


def project_names(base, tree_paths):
    """The transcript folder names (beside `base`) that belong to the paths in `tree_paths`. Claude names a session's folder after its
    working directory with every character that is not a letter or digit turned into a dash, so a worktree
    /home/void/Projects/reclaimer-w21 keeps its sessions in -home-void-Projects-reclaimer-w21. The sibling rule is taken too (the base
    folder's name with its last word swapped for the work folder's name), so a test home of the same shape works."""
    stem = os.path.basename(base.rstrip(os.sep)).rsplit("-", 1)
    names = []
    for path in tree_paths:
        names.append(re.sub(r"[^A-Za-z0-9]", "-", path))
        leaf = os.path.basename(path.rstrip(os.sep))
        if len(stem) == 2 and leaf.startswith(stem[1] + "-"):
            names.append(stem[0] + "-" + leaf)
    return names


def project_dirs(repo=None, base=None, tree_paths=None):
    """Every folder of session transcripts to read: the base folder, then one for each worktree git lists whose folder is there (the
    owner, 2026-12-04: a session started inside a worktree keeps its records in that worktree's own folder). A folder that is not a
    worktree (reclaimer-audit) is left out, and a removed worktree's sessions leave Mission with it. `tree_paths` stands in for git's
    list (tests); when git cannot be asked, only the base folder is read."""
    base = base or PROJECTS
    if tree_paths is None:
        text, error = git_checked(repo or ROOT, "worktree", "list", "--porcelain")
        tree_paths = [] if error else [entry["path"] for entry in parse_worktrees(text)]
    found = [base]
    parent = os.path.dirname(base.rstrip(os.sep))
    for name in project_names(base, tree_paths):
        folder = os.path.join(parent, name)
        if folder not in found and os.path.isdir(folder):
            found.append(folder)
    return found


def as_dirs(projects):
    """The folders a reader takes: one path (the base folder) or a list of them; None means the live list."""
    if projects is None:
        return project_dirs()
    return [projects] if isinstance(projects, str) else list(projects)


def owner_dir(folders, path):
    """The folder of `folders` that holds `path`."""
    for folder in folders:
        if path.startswith(folder.rstrip(os.sep) + os.sep):
            return folder
    return folders[0]


def globs(folders, *parts):
    """The files matching os.path.join(folder, *parts) in every folder."""
    found = []
    for folder in folders:
        found += glob.glob(os.path.join(glob.escape(folder), *parts))
    return found

FULL_MAX = 1_500_000      # a transcript up to this size is read whole (exact output tokens)
TAIL_BYTES = 262_144      # else only this much of its end
HEAD_BYTES = 65_536       # the start of a transcript, where the prompt names the worktree
ASSISTANT = re.compile(rb'"type"\s*:\s*"assistant"')
TOOL_RESULT = re.compile(rb'"type"\s*:\s*"tool_result"')
TIER_LABEL = re.compile(r"^(?P<kind>[^\[:]*)\[(?P<tag>[^\]]*)\]:?(?P<slug>.*)$")
FIRST_STAMP = re.compile(r'"timestamp"\s*:\s*"([^"]+)"')
WORKTREE = re.compile(r"reclaimer-w\d+")
CHECKOUT = re.compile(r"checkout(?:\s+-[A-Za-z]+)*?\s+-B\s+([A-Za-z0-9][A-Za-z0-9._/-]*)")  # "checkout -q -B x" too
# Where a prompt says the agent works: "work only in .../reclaimer-w11", "cd .../reclaimer-w11", "git -C .../reclaimer-w11". A prompt
# also names other lanes' worktrees ("two workflows build in reclaimer-w5/-w6"), so a bare mention is only a fallback.
WORKTREE_HOME = re.compile(r"(?i)(?:\bwork(?:s|ing)?\s+only\s+in|\bcd|\s-C)\s+[`'\"]?[^\s`'\"]*?(reclaimer-w\d+)\b")
BRANCH = re.compile(r"on branch[ `\\\"']*([A-Za-z0-9][A-Za-z0-9._/-]*)")
SCRIPT = re.compile(r"^(?P<name>.*)-(?P<run>wf_[A-Za-z0-9-]+)\.js$")
SCRIPT_NAME = re.compile(r"""\bname\s*:\s*['"]([^'"]+)['"]""")
PLACEHOLDER = re.compile(r"^[A-Z][A-Z0-9_]*$")  # NAME, BRANCH: a quoted example in a prompt, never a real branch
# Calls an agent may sit in for a long while without writing: a command that waits its turn on a lock or runs a check, a monitor, a helper.
WAIT_COMMAND = re.compile(r"tools/(?:heavy|light|ship|verify|land|ci-local)\.sh|tools/fault\.py|gradlew")
WAIT_TOOLS = {"Monitor": "a monitor", "Agent": "a helper", "Task": "a helper"}
ENDING_TOOLS = ("StructuredOutput", "SubagentHandback")  # the tool an agent ends with: a workflow agent's answer, a subagent's handback
EFFORTS = ("low", "medium", "high", "xhigh", "max")
WRITING_TOOLS = ("Edit", "Write", "MultiEdit", "NotebookEdit")  # a call of these changes a file
# A Bash command that changes the tree or lands: a commit or other git step that moves a branch ("git -c user.name=x commit", "git -C
# dir merge"), the landing scripts (ship.sh commits inside), the fault tool (it edits and restores source), an in-place sed.
WRITE_COMMAND = re.compile(r"tools/(?:ship|land)\.sh|tools/fault\.py"
                           r"|\bgit(?:\s+(?:-[cC]\s+\S+|--\S+|-\w))*\s+(?:commit|merge|push|rebase|cherry-pick|am|reset|apply|stash)\b"
                           r"|\bsed\s+(?:-[A-Za-z]+\s+)*(?:-[A-Za-z]*i|--in-place)")


# ---- pure functions: lines and dicts in, dicts out ----------------------------------------------------------------------------

def parse_time(text):
    """Seconds since 1970 of an ISO time such as 2026-12-04T02:18:34.872Z, or None."""
    if not isinstance(text, str):
        return None
    try:
        return datetime.datetime.fromisoformat(text.replace("Z", "+00:00")).timestamp()
    except ValueError:
        return None


def iso(seconds):
    if seconds is None:
        return None
    return datetime.datetime.fromtimestamp(seconds, datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def first_time(text):
    """Seconds since 1970 of the first "timestamp" in the head of a transcript (when the agent started), or None."""
    found = FIRST_STAMP.search(text) if isinstance(text, str) else None
    return parse_time(found.group(1)) if found else None


def parse_label(label):
    """A workflow label "build[sonnet-high]:slug" as {kind, tier_tag, model_hint, effort, slug}; a label with no tag keeps its text."""
    out = {"kind": None, "tier_tag": None, "model_hint": None, "effort": None, "slug": label}
    if not isinstance(label, str):
        return out
    match = TIER_LABEL.match(label)
    if not match:
        out["kind"], _, rest = label.partition(":")
        out["slug"] = rest if rest else label
        return out
    tag = match.group("tag").strip()
    out["kind"] = match.group("kind").strip() or None
    out["tier_tag"] = tag or None
    out["slug"] = match.group("slug").strip()
    words = tag.split("-")
    if words and words[-1] in EFFORTS:
        out["effort"] = words[-1]
        words = words[:-1]
    out["model_hint"] = "-".join(words) or None
    return out


def as_int(value):
    """A token count as an int; anything odd (a string, a list) counts 0, so one strange line never stops the snapshot."""
    if isinstance(value, bool):
        return 0
    if isinstance(value, (int, float)):
        return int(value)
    return 0


def context_tokens(usage):
    """The size of one turn's context: input + cache read + cache creation (None with no usage)."""
    if not isinstance(usage, dict):
        return None
    return sum(as_int(usage.get(key)) for key in ("input_tokens", "cache_read_input_tokens", "cache_creation_input_tokens"))


def tool_summary(block, limit=80):
    """(name, first 80 characters of what it was given) for a tool_use block."""
    arg = block.get("input")
    if isinstance(arg, dict):
        for key in ("command", "file_path", "path", "pattern", "query", "skill", "description", "prompt"):
            if isinstance(arg.get(key), str):
                arg = arg[key]
                break
        else:
            arg = json.dumps(arg, ensure_ascii=False)
    elif not isinstance(arg, str):
        arg = "" if arg is None else str(arg)
    return block.get("name"), " ".join(arg.split())[:limit]


def pending_wait(name, arg):
    """Why a call that is still running is a known wait ("a command that waits its turn", "a monitor", "a helper"), else None. `arg` is the
    call's input: the whole command is read here, not the 80 characters tool_summary keeps."""
    if name == "Bash" and isinstance(arg, dict) and isinstance(arg.get("command"), str) and WAIT_COMMAND.search(arg["command"]):
        return "a command that waits its turn"
    return WAIT_TOOLS.get(name)


def call_timeout_s(arg):
    """The seconds a call says it may run before its tool stops it (Bash and a monitor name it in milliseconds), else None: a call that
    names none has no timeout Mission Control can hold it to."""
    if isinstance(arg, dict):
        for key in ("timeout", "timeout_ms"):
            value = arg.get(key)
            if isinstance(value, (int, float)) and not isinstance(value, bool) and value > 0:
                return value / 1000.0
    return None


def writes(block):
    """Whether a tool_use block changes a file (Edit, Write) or the tree (a Bash call WRITE_COMMAND matches: a commit, a merge, a landing)."""
    if block.get("name") in WRITING_TOOLS:
        return True
    arg = block.get("input")
    return block.get("name") == "Bash" and isinstance(arg, dict) and isinstance(arg.get("command"), str) and bool(WRITE_COMMAND.search(arg["command"]))


def summarize_transcript(records, partial=False):
    """What one agent or session transcript says, from its parsed lines (any lines; only the assistant ones count):
    model and context size of the last turn, the last tool, the last time, output tokens (a message split over several lines counts
    once), the stop reason of the last turn. `partial` marks records that are only the file's tail. User records count too, for the ids of
    the tool results: `pending_tool` is the last call (tool, arg, since, timeout_s, wait) that has no result yet, or None. `wrote` is whether
    it ever called a tool that changes a file or ran `git commit` (in the lines given: a partial read may miss an early one)."""
    out = {"model": None, "context_tokens": None, "last_ts": None, "last_tool": None, "last_tool_arg": None,
           "output_tokens": 0, "output_partial": partial, "stop_reason": None, "turns": 0, "cwd": None, "git_branch": None,
           "structured": None, "pending_tool": None, "wrote": False}
    by_message = {}
    answered = set()
    calls = []
    anon = 0
    for record in records:
        if not isinstance(record, dict):
            continue
        stamp = parse_time(record.get("timestamp"))
        if stamp is not None and (out["last_ts"] is None or stamp > out["last_ts"]):
            out["last_ts"] = stamp
        if record.get("type") == "user":
            user = record.get("message")
            for block in (user.get("content") if isinstance(user, dict) else None) or ():
                if isinstance(block, dict) and block.get("type") == "tool_result" and isinstance(block.get("tool_use_id"), str):
                    answered.add(block["tool_use_id"])
            continue
        if record.get("type") != "assistant":
            continue
        message = record.get("message")
        if not isinstance(message, dict):
            message = {}
        out["turns"] += 1
        usage = message.get("usage")
        if isinstance(message.get("model"), str) and message["model"] and message["model"] != "<synthetic>":
            out["model"] = message["model"]
        if isinstance(usage, dict):
            out["context_tokens"] = context_tokens(usage)
            key = message.get("id")
            if not isinstance(key, str):
                anon += 1
                key = "anon%d" % anon
            by_message[key] = max(by_message.get(key, 0), as_int(usage.get("output_tokens")))
        if isinstance(message.get("stop_reason"), str):
            out["stop_reason"] = message["stop_reason"]
        if isinstance(record.get("cwd"), str):
            out["cwd"] = record["cwd"]
        if isinstance(record.get("gitBranch"), str):
            out["git_branch"] = record["gitBranch"]
        content = message.get("content")
        if isinstance(content, list):
            for block in content:
                if isinstance(block, dict) and block.get("type") == "tool_use":
                    out["last_tool"], out["last_tool_arg"] = tool_summary(block)
                    if writes(block):
                        out["wrote"] = True
                    # The structured answer is an agent's last act: it ended with it, whatever the journal says.
                    out["structured"] = block.get("input") if block.get("name") in ENDING_TOOLS else None
                    if isinstance(block.get("id"), str) and block.get("name") not in ENDING_TOOLS:
                        calls.append((block["id"], block, stamp))
    for call_id, block, stamp in reversed(calls):
        if call_id not in answered:
            name, arg = tool_summary(block)
            out["pending_tool"] = {"tool": name, "arg": arg, "since": stamp, "timeout_s": call_timeout_s(block.get("input")),
                                   "wait": pending_wait(name, block.get("input"))}
            break
    out["output_tokens"] = sum(by_message.values())
    return out


def parse_journal(lines):
    """{agentId: {label, phase, state, result, problem}} from a workflow journal. A result line makes an agent finished, unless it
    says error, is empty or is neither a dict nor text, or the journal has a failed/error/aborted line for the agent: then failed. An
    agent with no schema hands back plain text, and that text is its answer, not an error."""
    agents = {}
    for line in lines:
        try:
            record = json.loads(line)
        except ValueError:
            continue
        if not isinstance(record, dict) or not isinstance(record.get("agentId"), str) or not record["agentId"]:
            continue
        card = agents.setdefault(record["agentId"], {"label": None, "phase": None, "state": "started", "result": None, "error": None})
        kind = record.get("type")
        if kind == "started":
            card["label"] = record.get("label")
            card["phase"] = record.get("phase")
        elif kind == "result":
            result = record.get("result")
            card["result"] = result
            answered = isinstance(result, str) and bool(result.strip())
            if not answered and (not isinstance(result, dict) or result.get("error")):
                card["state"] = "failed"
                card["error"] = str(result.get("error") if isinstance(result, dict) else result or "empty result")[:200]
            elif card["state"] != "failed":
                card["state"] = "finished"
        elif kind in ("failed", "error", "aborted", "cancelled"):
            card["state"] = "failed"
            card["error"] = str(record.get("error") or record.get("message") or kind)[:200]
    return agents


def result_summary(result):
    """merged, mergeHash and the first problem of a finished agent's structured result (what it has of them). A plain-text answer
    keeps its text as the summary."""
    if isinstance(result, str) and result.strip():
        return {"merged": None, "mergeHash": None, "commit": None, "first_problem": None, "problems": [],
                "summary": " ".join(result.split())[:160], "keys": []}
    if not isinstance(result, dict):
        return None
    problems = result.get("problems")
    first = None
    if isinstance(problems, list) and problems:
        first = glance.problem_text(problems[0])[:200]
    elif isinstance(problems, str) and problems:
        first = problems[:200]
    text = result.get("summary") or result.get("message") or result.get("verdict")
    lines = [problems] if isinstance(problems, str) else problems if isinstance(problems, list) else []
    return {"merged": result.get("merged"), "mergeHash": result.get("mergeHash"), "commit": result.get("commit"),
            "first_problem": first, "problems": [glance.problem_text(line)[:300] for line in lines if line][:10], "summary": " ".join(text.split())[:160] if isinstance(text, str) else None,
            "keys": sorted(result)[:12]}


def named_branch(text):
    """The first branch a text names (`checkout -B X` before `on branch X`), skipping placeholders such as NAME in quoted text."""
    for pattern in (CHECKOUT, BRANCH):
        for found in pattern.finditer(text):
            name = found.group(1).rstrip(".-/")
            if name and not PLACEHOLDER.match(name):
                return name
    return None


def worktree_and_branch(*texts):
    """The reclaimer-wN folder and the branch named by the label or the head of the prompt (None for what they do not name)."""
    branch = None
    homes, mentions = [], []
    for text in texts:
        if not isinstance(text, str):
            continue
        homes += [found.group(1) for found in WORKTREE_HOME.finditer(text)]
        mentions.append(sorted(set(WORKTREE.findall(text))))
        branch = branch or named_branch(text)
    # The first worktree the text says the agent works in; else the one a text names alone (a prompt that names several, none as
    # the agent's own, names none: a wrong worktree is worse than none).
    worktree = homes[0] if homes else next((found[0] for found in mentions if len(found) == 1), None)
    return worktree, branch


def fill_waits(cards, queue):
    """A working agent whose worktree holds the heavy queue or waits on it is in a wait, whatever it was last seen doing: its job is the
    one the queue is running or holding for it. `queue` is parse_queue's dict (None: not known)."""
    folders = set()
    for entry in [(queue or {}).get("holder")] + list((queue or {}).get("waiters") or []):
        if isinstance(entry, dict) and isinstance(entry.get("folder"), str):
            folders.update(part for part in entry["folder"].split("/") if part.startswith("reclaimer"))
    for card in cards:
        if card.get("state") == "started" and not card.get("wait") and card.get("worktree") and os.path.basename(card["worktree"]) in folders:
            card["wait"] = "the heavy queue"
    return cards


def fill_branches(cards, worktree_branches, landed=()):
    """A card whose prompt names no branch: a working agent gets the branch now checked out in its worktree ({"reclaimer-w4": "x"});
    a finished one the branch of its slug's merge on main (`landed` names the slugs merged), else none, since its worktree has
    moved on to other work (the vanilla kit 3 lane's cards once all read "control-back-to-tab"). branch_from says which: "prompt",
    "worktree", "merge" or None."""
    for card in cards:
        if card.get("branch"):
            card["branch_from"] = "prompt"
        elif card.get("state") == "started" and card.get("worktree") and worktree_branches.get(card["worktree"]):
            card["branch"], card["branch_from"] = worktree_branches[card["worktree"]], "worktree"
        elif card.get("state") != "started" and card.get("slug") in landed:
            card["branch"], card["branch_from"] = card["slug"], "merge"
        else:
            card["branch_from"] = None
    return cards


def unreadable_card(source, agent_id, path, error, now, mtime=None, run=None, session=None, project=None):
    """The card of a transcript that could not be read: its path and the error, so one odd file never takes the snapshot down."""
    return {"id": agent_id, "source": source, "run": run, "workflow": None, "session": session, "label": os.path.basename(path),
            "kind": None, "slug": None, "tier_tag": None, "model_hint": None, "model": None, "effort": None, "phase": None,
            "state": "unreadable", "started": None, "worktree": None, "branch": None, "last_tool": None, "last_tool_arg": None,
            "last_activity": iso(mtime), "idle_s": None if mtime is None else max(0, int(now - mtime)), "context_tokens": None,
            "output_tokens": 0, "output_partial": False, "turns": 0, "cost": None, "result": None, "path": path, "project": project,
            "error": ("%s: %s" % (type(error).__name__, error))[:200]}


def is_reader(label, kind, meta, summary):
    """Whether an agent only reads, by what it did and not what it is called: its kind is a reading one (read, plan, a checker's, or
    agentType explorer) and its transcript has no Edit or Write call and no WRITE_COMMAND (a commit, a merge, ship.sh, land.sh,
    fault.py, sed -i). A transcript read only in part (a long one)
    may hide an early write, so it proves nothing: its agent keeps its worktree."""
    word = glance.stage_of({"kind": kind, "label": label})
    reading = word in ("read", "plan", "check") or (meta or {}).get("agentType") == "explorer"
    return bool(reading and not summary.get("wrote") and not summary.get("output_partial"))


def agent_card(source, agent_id, journal, summary, head, now, meta=None, run=None, workflow=None, session=None, mtime=None, usage_cost=None,
               live_sessions=None, project=None):
    """One agent's card from its journal entry (None for an Agent-tool subagent), the transcript summary, the head of the prompt, and
    `usage_cost` (priced_agent: what it probably cost over every copy of its transcript, the messages inside the window, or None). `pending_tool` is the call it is still in
    ({tool, arg, age_s, timeout_s, wait}: `wait` says why it is a known wait), only while it is working. `live_sessions` is the ids of the
    sessions that are running (None: not known): a working agent whose session is not among them has `session_ended`, a workflow
    agent with a "started" journal too (a workflow resumed in a live session has its newest copy there, and that is the one read)."""
    label = (journal or {}).get("label") or (meta or {}).get("description") or agent_id
    parts = parse_label(label)
    worktree, branch = worktree_and_branch(label, head)
    reader = is_reader(label, parts["kind"], meta, summary)
    read_tree = None
    if reader:
        # A reader looks at a folder and changes nothing: the folder its prompt named is no worktree it holds (behind details).
        worktree, read_tree = None, worktree
    last = summary["last_ts"] if summary["last_ts"] is not None else mtime
    result = (journal or {}).get("result")
    if journal and journal["state"] != "started":
        state = journal["state"]
    elif isinstance(summary.get("structured"), dict):
        # No result in the journal (a resumed run keeps its journal elsewhere), but the agent's last act was its structured answer.
        state, result = "finished", summary["structured"]
    elif journal:
        state = journal["state"]
    else:
        # An Agent-tool subagent has no journal: it is finished once its last turn ended without a tool call.
        state = "finished" if summary["stop_reason"] == "end_turn" else "started"
    card = {
        "id": agent_id, "source": source, "run": run, "workflow": workflow, "session": session,
        "label": label, "kind": parts["kind"] or (meta or {}).get("agentType"), "slug": parts["slug"],
        "tier_tag": parts["tier_tag"], "model_hint": parts["model_hint"], "model": summary["model"],
        "effort": parts["effort"], "phase": (journal or {}).get("phase") or (meta or {}).get("workflowPhase"),
        "state": state, "worktree": worktree, "branch": branch, "reader": reader, "read_tree": read_tree,
        "last_tool": summary["last_tool"], "last_tool_arg": summary["last_tool_arg"],
        "started": iso(first_time(head)), "last_activity": iso(last), "idle_s": None if last is None else max(0, int(now - last)),
        "context_tokens": summary["context_tokens"], "output_tokens": summary["output_tokens"],
        "output_partial": summary["output_partial"], "turns": summary["turns"], "cost": usage_cost,
        "result": result_summary(result) if state == "finished" else None,
        "error": (journal or {}).get("error"), "project": project,  # the transcript folder's name (behind a card's details)
    }
    if state == "failed" and card["result"] is None:
        card["result"] = result_summary(result)
    pending = summary.get("pending_tool") if state == "started" else None
    if pending:
        since = pending["since"] if pending.get("since") is not None else last
        pending = {"tool": pending["tool"], "arg": pending["arg"], "timeout_s": pending["timeout_s"], "wait": pending["wait"],
                   "age_s": None if since is None else max(0, int(now - since))}
    card["pending_tool"] = pending
    card["wait"] = pending["wait"] if pending else None
    card["session_ended"] = bool(state == "started" and live_sessions is not None and session and session not in live_sessions)
    return card


def session_line(session_id, summary, now, mtime):
    last = summary["last_ts"] if summary["last_ts"] is not None else mtime
    return {"id": session_id, "model": summary["model"], "context_tokens": summary["context_tokens"],
            "last_activity": iso(last), "idle_s": None if last is None else max(0, int(now - last)),
            "cwd": summary["cwd"], "git_branch": summary["git_branch"], "last_tool": summary["last_tool"],
            "last_tool_arg": summary["last_tool_arg"]}


def parse_merges(text):
    """[{sha, time, subject}] from `git log --format=%h<TAB>%cI<TAB>%s`."""
    merges = []
    for line in text.splitlines():
        parts = line.split("\t", 2)
        if len(parts) == 3:
            merges.append({"sha": parts[0], "time": parts[1], "subject": parts[2]})
    return merges


def parse_worktrees(text):
    """[{path, head, branch}] from `git worktree list --porcelain` (branch None when detached or bare)."""
    entries = []
    current = None
    for line in text.splitlines():
        if line.startswith("worktree "):
            current = {"path": line[9:], "head": None, "branch": None}
            entries.append(current)
        elif current is not None and line.startswith("HEAD "):
            current["head"] = line[5:13]
        elif current is not None and line.startswith("branch "):
            current["branch"] = line[7:].removeprefix("refs/heads/")
    return entries


def parse_queue(text):
    """The holder and the waiters from the text of `tools/heavy.sh --queue`; the raw lines stay for what the parse misses."""
    holder = None
    waiters = []
    lines = [line.rstrip() for line in text.splitlines() if line.strip()]
    for line in lines:
        held = re.match(r"lock:\s+HELD \(.*?\) by pid (\d+) (?:for (\S+?)|\(.*?\)),\s+in (\S+): (.*)$", line)
        if held:
            holder = {"pid": int(held.group(1)), "held_for": held.group(2), "folder": held.group(3), "command": held.group(4)}
            continue
        if re.match(r"lock:\s+HELD", line):
            holder = {"pid": int((re.search(r"pid (\d+)", line) or [0, 0])[1]), "held_for": None, "folder": None, "command": None}
            continue
        wait = re.match(r"\s*\d+\.\s+pid (\d+) waiting, asked (\S+) ago.*?, in (\S+): (.*)$", line)
        if wait:
            waiters.append({"pid": int(wait.group(1)), "asked_ago": wait.group(2), "folder": wait.group(3), "command": wait.group(4)})
    free = any(line.startswith("lock:") and "free" in line for line in lines)
    return {"held": holder is not None, "free": free, "holder": holder, "waiters": waiters, "lines": lines}


def last_ci(lines):
    """The newest full-CI record (tool ci, suite all) among run-log lines, trimmed to the fields a dashboard shows."""
    for line in reversed(lines):
        try:
            record = json.loads(line)
        except ValueError:
            continue
        if isinstance(record, dict) and record.get("tool") == "ci" and record.get("suite") == "all":
            return {key: record.get(key) for key in ("time", "sha", "result", "seconds", "seed", "machine", "failing")}
    return None


# ---- the timeline: events from what the sources already say -------------------------------------------------------------------

INBOX_NAME = "void-reclaimer-events.jsonl"
SUMMARIES_NAME = "void-reclaimer-summaries"   # the written summaries' folder in the git common dir (summaries.py writes it, never this file)
REFUSAL_WORDS = {"cite": "it cited a record that is not there", "date": "it gave a date no record has", "negated": "it said what is absent",
                 "number": "it gave a number the records do not", "percent": "it gave a percent", "plain": "it was not plain English",
                 "section": "it named no known part", "shape": "it was not in the right shape", "status": "a status word the records do not back",
                 "time": "it used a relative time", "words": "it used a judgement word", "writer": "there was no record of who wrote it"}
REFUSAL_FIRST_DAYS = 7   # a refused first paragraph (no older one to fall back on) is named in Sources for this many days
EVENT_CAP = 1000        # events kept in a snapshot (the server sends the page fewer)
HEAVY_CAP = 400         # of them at most this many heavy-job ends (the newest; the report's heavy count is exact below it)
VERIFY_CAP = 400        # ...and this many verify results (a busy day has over a hundred)
CLIP = 160              # characters of one line of text
DEFAULT_OVERNIGHT_HOURS = 12.0


def make_event(ts, kind, text, tone="info", machine=None, hash=None, **extra):  # noqa: A002
    """One timeline event: when (seconds and ISO), kind, tone (ok, warn, bad, info), one line of text, and the machine and commit hash
    when it has them. `extra` carries what the overnight report counts (the agent's result, the posted kind)."""
    return dict({"time": iso(ts), "ts": ts, "kind": kind, "tone": tone, "text": " ".join(str(text).split())[:CLIP], "machine": machine,
                 "hash": hash}, **extra)


def is_unshipped(result):
    """A finished agent that built something and did not merge it: merged is False and it names a commit."""
    return isinstance(result, dict) and result.get("merged") is False and bool(result.get("commit"))


MERGE_SLUG = re.compile(r"^Merge ([\w.+-]+(?:/[\w.+-]+)*):")


def landed_slugs(merges):
    """The branch slugs main's first-parent merges name ("Merge <slug>: ..."), as tools/land.sh writes them."""
    return {match.group(1) for match in (MERGE_SLUG.match(merge.get("subject") or "") for merge in merges) if match}


def card_keys(card):
    """What can tie a card to a landing: its slug, the branch its prompt names (not one guessed from the worktree) and its commit."""
    result = card.get("result") if isinstance(card.get("result"), dict) else {}
    keys = {card.get("slug"), result.get("commit") or None}
    if card.get("branch_from") != "worktree":
        keys.add(card.get("branch"))
    return {key for key in keys if isinstance(key, str) and key}


def agent_events(cards, landed=()):
    """Started and finished or failed events of the agent cards. A finished one carries `agent` for the overnight report. Work handed back
    unmerged is not unshipped when it landed after all: `landed` names landed slugs or commits (a merge on main, a commit main holds),
    and another card with the same slug that merged counts too (a builder hands back, a checker lands)."""
    landed = set(landed)
    for card in cards:
        if isinstance(card.get("result"), dict) and card["result"].get("merged"):
            landed.update(key for key in (card.get("slug"), card.get("branch") if card.get("branch_from") != "worktree" else None) if key)
    events = []
    for card in cards:
        label = card.get("label") or card.get("id")
        where = os.path.basename(card["worktree"]) if card.get("worktree") else None
        started = parse_time(card.get("started"))
        if started is not None:
            events.append(make_event(started, "agent-started", "%s started%s" % (label, " in " + where if where else "")))
        ended = parse_time(card.get("last_activity"))
        if card.get("state") not in ("finished", "failed") or ended is None:
            continue
        result = card.get("result") or {}
        built = is_unshipped(result)
        later = built and bool(card_keys(card) & landed)
        agent = {"label": label, "state": card["state"], "slug": card.get("slug"),
                 "branch": card.get("branch") if card.get("branch_from") != "worktree" else None, "merged": result.get("merged"),
                 "mergeHash": result.get("mergeHash"), "commit": result.get("commit"), "problems": result.get("problems") or [],
                 "error": card.get("error"), "unshipped": built and not later, "landed_later": later}
        if card["state"] == "failed":
            events.append(make_event(ended, "agent-finished", "%s failed: %s" % (label, card.get("error") or "no reason given"), "bad",
                                     agent=agent))
            continue
        if result.get("merged"):
            text, tone = "%s finished, merged %s" % (label, result.get("mergeHash") or ""), "ok"
        elif agent["unshipped"]:
            text, tone = "%s finished, not merged, commit %s" % (label, result["commit"]), "warn"
        elif later:
            text, tone = "%s finished, handed back commit %s, landed later" % (label, result["commit"]), "info"
        else:
            text, tone = "%s finished" % label, "info"
        if agent["problems"]:
            text += ", %d problem%s" % (len(agent["problems"]), "" if len(agent["problems"]) == 1 else "s")
            tone = "warn" if tone == "ok" else tone
        events.append(make_event(ended, "agent-finished", text, tone, hash=result.get("mergeHash") or result.get("commit") or None, agent=agent))
    return events


def workflow_events(cards):
    """One started and (once no agent of the run is still going) one finished event for each workflow run the cards name."""
    runs = {}
    for card in cards:
        if card.get("source") == "workflow" and card.get("run"):
            runs.setdefault(card["run"], []).append(card)
    events = []
    for run, members in runs.items():
        name = members[0].get("workflow") or run
        starts = [t for t in (parse_time(card.get("started")) for card in members) if t is not None]
        if starts:
            events.append(make_event(min(starts), "workflow-started", "workflow %s started (%s)" % (name, run)))
        if any(card.get("state") in ("started", "unreadable") for card in members):
            continue
        ends = [t for t in (parse_time(card.get("last_activity")) for card in members) if t is not None]
        if not ends:
            continue
        merged = sum(1 for card in members if (card.get("result") or {}).get("merged"))
        failed = sum(1 for card in members if card.get("state") == "failed")
        text = "workflow %s finished: %d agent%s, %d merged, %d failed" % (name, len(members), "" if len(members) == 1 else "s", merged, failed)
        events.append(make_event(max(ends), "workflow-finished", text, "bad" if failed else "info"))
    return events


def merge_events(merges):
    events = []
    for merge in merges:
        ts = parse_time(merge.get("time"))
        if ts is not None:
            events.append(make_event(ts, "merge", merge.get("subject") or "", "ok", hash=merge.get("sha")))
    return events


def ci_events(lines):
    """A full-CI run (tool ci, suite all) as green or red."""
    events = []
    for line in lines:
        try:
            record = json.loads(line)
        except (ValueError, RecursionError):
            continue
        if not isinstance(record, dict) or record.get("tool") != "ci" or record.get("suite") != "all":
            continue
        ts = parse_time(record.get("time"))
        if ts is None:
            continue
        green = record.get("result") == "ok"
        failing = record.get("failing") if isinstance(record.get("failing"), list) else []
        text = "full CI %s on %s in %ss" % ("green" if green else "RED", record.get("sha"), record.get("seconds"))
        if failing:
            text += ", failing: " + ", ".join(str(name) for name in failing[:3])
        events.append(make_event(ts, "ci", text, "ok" if green else "bad", machine=record.get("machine"), hash=record.get("sha")))
    return events


def verify_events(lines):
    """A tools/verify.sh run (tool verify, suite all: the line verify.sh writes once for the whole run, as it writes one for each suite)
    as passed or failed, with its branch, commit, time taken and machine. Read from the run log that is already kept: no new state."""
    events = []
    for line in lines:
        try:
            record = json.loads(line)
        except (ValueError, RecursionError):
            continue
        if not isinstance(record, dict) or record.get("tool") != "verify" or record.get("suite") != "all":
            continue
        ts = parse_time(record.get("time"))
        if ts is None:
            continue
        passed = record.get("result") == "ok"
        seconds = record.get("seconds")
        text = "verify %s%s%s%s" % ("passed" if passed else "FAILED", " on %s" % record["branch"] if record.get("branch") else "",
                                    " (%s)" % glance.short(record["sha"]) if record.get("sha") else "",
                                    " in %s" % span(seconds) if isinstance(seconds, (int, float)) and not isinstance(seconds, bool) else "")
        failing = record.get("failing") if isinstance(record.get("failing"), list) else []
        if failing:
            text += ", failing: " + ", ".join(str(name) for name in failing[:3])
        events.append(make_event(ts, "verify", text, "ok" if passed else "bad", machine=record.get("machine"), hash=record.get("sha")))
    return events


def heavy_events(lines):
    """The end of a heavy job from the job log's tab-separated lines (asked, started, ended, exit, folder, command)."""
    events = []
    for line in lines:
        parts = line.rstrip("\n").split("\t")
        if len(parts) < 6:
            continue
        try:
            started, ended = float(parts[1]), float(parts[2])
        except ValueError:
            continue
        if not (math.isfinite(started) and math.isfinite(ended) and 0 <= started <= ended < 1e11):
            continue  # a bad number on one line must not take the snapshot down
        status = parts[3]
        tone = "ok" if status == "0" else "warn" if status == "killed" else "bad"
        text = "heavy job %s after %s in %s: %s" % ("exit " + status if status != "killed" else "killed", span(int(max(0, ended - started))),
                                                   os.path.basename(parts[4]) or parts[4], parts[5])
        events.append(make_event(ended, "heavy", text, tone, status=status))
    return events


HANDOFF_NAME = re.compile(r"^(\d{4})-(\d\d)-(\d\d)-(\d\d)(\d\d)")


def handoff_time(name, mtime):
    """When a handoff was written: the local time its name starts with (YYYY-MM-DD-HHMM), else its modification time (a handoff is
    edited later, so the time it was changed says little)."""
    match = HANDOFF_NAME.match(name)
    if match:
        try:
            return datetime.datetime(*(int(part) for part in match.groups())).timestamp()
        except ValueError:
            pass
    return mtime


def handoff_events(items):
    """Handoff files written: [(file name, mtime seconds)], at the time their name gives."""
    return [make_event(handoff_time(name, mtime), "handoff", "handoff written: %s" % name, "info", file=name) for name, mtime in items]


CI_POST_KINDS = ("full-ci", "ci-partial")   # what tools/ci_post.py posts; its text is a sentence that says "passed" or "failed"


def posted_tone(kind, text):
    """The tone of a posted event. A tools/ci_post.py kind takes it from its text ("passed" or an older leading "green" is ok, "failed"
    or "red" bad); any other kind ends in -green or -ok for good news and -red or -fail for bad."""
    if kind in CI_POST_KINDS:
        word = re.search(r"\b(passed|failed)\b", text) or re.match(r"\s*(green|red)\b", text)
        return "info" if not word else "ok" if word.group(1) in ("passed", "green") else "bad"
    return "ok" if kind.endswith(("-green", "-ok")) else "bad" if kind.endswith(("-red", "-fail")) else "info"


def inbox_events(lines):
    """Events the other machine posted (inbox.py's lines). A line that does not parse is skipped. The tone: posted_tone. The text shows
    "[kind] " first, except for the kinds of tools/ci_post.py, whose text already says what it is."""
    events = []
    for line in lines:
        try:
            record = json.loads(line)
        except (ValueError, RecursionError):
            continue
        if not isinstance(record, dict):
            continue
        ts = parse_time(record.get("time"))
        if ts is None or not isinstance(record.get("text"), str):
            continue
        sub = str(record.get("kind") or "note")
        tone = posted_tone(sub, record["text"])
        machine = str(record.get("machine") or "?")
        shown = record["text"] if sub in CI_POST_KINDS else "[%s] %s" % (sub, record["text"])
        events.append(make_event(ts, "inbox", shown, tone, machine=machine,
                                 hash=record.get("hash") if isinstance(record.get("hash"), str) else None, posted_kind=sub))
    return events


def build_timeline(parts, cutoff):
    """All events of the lists in `parts` since `cutoff`, newest first: at most HEAVY_CAP heavy-job ends and VERIFY_CAP verify results
    (the newest of each) and EVENT_CAP in all."""
    events = [event for part in parts for event in part if event["ts"] >= cutoff]
    events.sort(key=lambda event: -event["ts"])
    kept, seen = [], {"heavy": 0, "verify": 0}
    caps = {"heavy": HEAVY_CAP, "verify": VERIFY_CAP}
    for event in events:
        if event["kind"] in caps:
            seen[event["kind"]] += 1
            if seen[event["kind"]] > caps[event["kind"]]:
                continue
        kept.append(event)
    return kept[:EVENT_CAP]


def is_ci_event(event):
    posted = str(event.get("posted_kind", ""))
    return event["kind"] == "ci" or (event["kind"] == "inbox" and (posted in CI_POST_KINDS or posted.startswith("ci")))


def resolve_since(param, now, hours, events):
    """(seconds, source, label, clamped) of where an overnight report starts. `param` is None (the last 12 h), "handoff" (the newest handoff
    in the events, else the last 12 h), "HH:MM" (the latest such time that is not in the future, local time), or "12h" / "6.5h" (that long ago).
    The start is never earlier than the window the collector read (clamped says it was moved up to it). A param that is none of these is a ValueError."""
    floor = now - hours * 3600
    handoffs = [event for event in events if event["kind"] == "handoff" and floor <= event["ts"] <= now]
    param = (param or "").strip()
    if param in ("", "handoff"):
        if handoffs and param == "handoff":
            newest = max(handoffs, key=lambda event: event["ts"])
            return newest["ts"], "handoff", "the newest handoff, %s" % newest.get("file"), False
        since, source, label = now - DEFAULT_OVERNIGHT_HOURS * 3600, "hours", "the last %g h" % DEFAULT_OVERNIGHT_HOURS
    else:
        clock = re.fullmatch(r"([01]?\d|2[0-3]):([0-5]\d)", param)
        length = re.fullmatch(r"(\d+(?:\.\d+)?)h", param)
        if clock:
            local = datetime.datetime.fromtimestamp(now).replace(hour=int(clock.group(1)), minute=int(clock.group(2)), second=0, microsecond=0)
            since = local.timestamp()
            if since > now:
                since = (local - datetime.timedelta(days=1)).timestamp()
            source, label = "time", "%02d:%s local time" % (int(clock.group(1)), clock.group(2))
        elif length and float(length.group(1)) > 0:
            since, source, label = now - float(length.group(1)) * 3600, "hours", "the last %s h" % length.group(1)
        else:
            raise ValueError("since must be HH:MM, a number of hours such as 12h, or handoff")
    return max(since, floor), source, label, since < floor


def overnight_report(snap, param=None):
    """What happened since a time, from a snapshot's timeline: counts of merges, agents finished, failed and stopped with work unshipped,
    CI runs (green and red), heavy jobs, the problems the finished agents listed, and the events newest first. Raises ValueError for a
    bad `param` (see resolve_since)."""
    now = parse_time(snap.get("generated")) or time.time()
    hours = snap.get("hours") or 24.0
    events = snap.get("timeline") or []
    since, source, label, clamped = resolve_since(param, now, hours, events)
    inside = [event for event in events if since <= event["ts"] <= now]
    agents = [event["agent"] for event in inside if event["kind"] == "agent-finished" and event.get("agent")]
    ci = [event for event in inside if is_ci_event(event)]
    heavy = [event for event in inside if event["kind"] == "heavy"]
    verify = [event for event in inside if event["kind"] == "verify"]
    problems = [{"label": event["agent"]["label"], "text": line, "time": event["time"]} for event in inside
                if event["kind"] == "agent-finished" and event.get("agent") for line in event["agent"]["problems"]]
    shown = [event for event in inside if event["kind"] not in ("heavy", "verify") or event["tone"] != "ok"]
    return {
        "generated": snap.get("generated"), "since": iso(since), "since_source": source, "since_label": label,
        "clamped": clamped,
        "counts": {"merges": sum(1 for event in inside if event["kind"] == "merge"),
                   "agents_finished": sum(1 for agent in agents if agent["state"] == "finished"),
                   "agents_failed": sum(1 for agent in agents if agent["state"] == "failed"),
                   "agents_unshipped": sum(1 for agent in agents if agent["unshipped"]),
                   "ci_runs": len(ci), "ci_green": sum(1 for event in ci if event["tone"] == "ok"),
                   "ci_red": sum(1 for event in ci if event["tone"] == "bad"),
                   "heavy_jobs": len(heavy), "heavy_failed": sum(1 for event in heavy if event["tone"] == "bad"),
                   "verify_runs": len(verify), "verify_failed": sum(1 for event in verify if event["tone"] == "bad"),
                   "problems": len(problems), "events": len(inside)},
        # the timeline keeps HEAVY_CAP heavy jobs: at the cap the counts are lower bounds
        "heavy_capped": sum(1 for event in events if event["kind"] == "heavy") >= HEAVY_CAP,
        "verify_capped": sum(1 for event in events if event["kind"] == "verify") >= VERIFY_CAP,
        "unshipped": [{"label": agent["label"], "commit": agent["commit"], "branch": agent["branch"], "slug": agent.get("slug")}
                      for agent in agents if agent["unshipped"]],
        "failed": [{"label": agent["label"], "error": agent["error"]} for agent in agents if agent["state"] == "failed"],
        "problems": problems,
        "events": shown,
    }


# ---- the edges: files and commands --------------------------------------------------------------------------------------------

def read_lines(path, tail_bytes=None):
    """The lines of a file as bytes; with tail_bytes only those of its end (its first, cut, line dropped)."""
    try:
        with open(path, "rb") as handle:
            if tail_bytes is not None:
                size = os.fstat(handle.fileno()).st_size
                if size > tail_bytes:
                    handle.seek(size - tail_bytes)
                    return handle.read().split(b"\n")[1:]
            return handle.read().split(b"\n")
    except OSError:
        return []


def parse_assistant_lines(lines, results=False):
    """The assistant records of a transcript's lines; with `results` also the user records that carry a tool result (they say which
    calls have ended)."""
    records = []
    for line in lines:
        if not (ASSISTANT.search(line) or results and TOOL_RESULT.search(line)):
            continue
        try:
            records.append(json.loads(line))
        except ValueError:
            continue
    return records


def read_transcript(path):
    """The summary of one transcript: whole when it is small, else its tail (output_partial)."""
    try:
        size = os.path.getsize(path)
    except OSError:
        return summarize_transcript([], True)
    partial = size > FULL_MAX
    lines = read_lines(path, TAIL_BYTES if partial else None)
    records = parse_assistant_lines(lines, True)
    if partial and not any(record.get("type") == "assistant" for record in records if isinstance(record, dict)):
        records = parse_assistant_lines(read_lines(path, TAIL_BYTES * 8), True)
    # A user line that is not a tool result is never parsed but also carries the time of the last activity: read the last line's stamp.
    summary = summarize_transcript(records, partial)
    for line in reversed(lines):
        found = re.search(rb'"timestamp"\s*:\s*"([^"]+)"', line)
        if found:
            stamp = parse_time(found.group(1).decode("ascii", "replace"))
            if stamp is not None and (summary["last_ts"] is None or stamp > summary["last_ts"]):
                summary["last_ts"] = stamp
            break
    return summary


AGENT_ID = re.compile(r"^[A-Za-z0-9_-]{1,80}$")  # what an agent id may be: a transcript's name is found by listing, never built from it
TOOL_CALLS = 10          # how many of an agent's last tool calls its detail view shows
TOOL_ARG = 120           # characters of a call's argument it keeps
TOOL_TAILS = (TAIL_BYTES, 8 * TAIL_BYTES, 64 * TAIL_BYTES)  # how much of a transcript's end is read, widening until the calls are found


def find_agent_transcript(projects, agent_id):
    """The newest transcript of the agent with this id (a resumed run leaves copies), or None. It lists the agent transcripts and compares
    names: the id from a request is never put into a path."""
    if not isinstance(agent_id, str) or not AGENT_ID.fullmatch(agent_id):
        return None
    name = "agent-%s.jsonl" % agent_id
    folders = as_dirs(projects)
    paths = globs(folders, "*", "subagents", "workflows", "*", "agent-*.jsonl") + globs(folders, "*", "subagents", "agent-*.jsonl")
    best = None
    for path in paths:
        if os.path.basename(path) != name:
            continue
        try:
            mtime = os.path.getmtime(path)
        except OSError:
            continue
        if best is None or mtime > best[1]:
            best = (path, mtime)
    return best[0] if best else None


def tool_calls(records, count=TOOL_CALLS):
    """The last `count` tool calls in the assistant records, newest first: [{ts, time, tool, arg}]. A message written over several lines
    is read once per tool_use block it holds, each block once (by its id)."""
    calls, seen = [], set()
    for record in records:
        if not isinstance(record, dict) or record.get("type") != "assistant":
            continue
        message = record.get("message")
        content = message.get("content") if isinstance(message, dict) else None
        if not isinstance(content, list):
            continue
        stamp = parse_time(record.get("timestamp"))
        for block in content:
            if not isinstance(block, dict) or block.get("type") != "tool_use":
                continue
            key = block.get("id")
            if isinstance(key, str):
                if key in seen:
                    continue
                seen.add(key)
            name, arg = tool_summary(block, TOOL_ARG)
            calls.append({"ts": stamp, "time": iso(stamp) if stamp is not None else None, "tool": name, "arg": arg})
    return calls[-count:][::-1]


def agent_tools(projects, agent_id, count=TOOL_CALLS):
    """What the agent detail view shows: {id, calls, partial} (the last `count` tool calls of the agent, newest first; `partial`: the file
    is longer than what was read), or None when no transcript has that id. Only the end of the file is read, wider until enough calls are in it."""
    path = find_agent_transcript(projects, agent_id)
    if path is None:
        return None
    try:
        size = os.path.getsize(path)
    except OSError:
        return None
    calls, partial = [], False
    for tail in TOOL_TAILS:  # the widest is 16 MB: a transcript longer than that is never read whole
        partial = size > tail
        calls = tool_calls(parse_assistant_lines(read_lines(path, tail)), count)
        if len(calls) >= count or not partial:
            break
    return {"id": agent_id, "calls": calls, "partial": partial and len(calls) < count}


def read_head(path, size=HEAD_BYTES):
    try:
        with open(path, "rb") as handle:
            return handle.read(size).decode("utf-8", "replace")
    except OSError:
        return ""


def read_json(path):
    try:
        with open(path, encoding="utf-8") as handle:
            return json.load(handle)
    except (OSError, ValueError):
        return None


def recent(paths, now, hours):
    """The paths changed in the last `hours`, newest first, with their modification times."""
    found = []
    for path in paths:
        try:
            mtime = os.path.getmtime(path)
        except OSError:
            continue
        if now - mtime <= hours * 3600:
            found.append((path, mtime))
    return sorted(found, key=lambda pair: -pair[1])


def script_names(folders, runs):
    """{run id: workflow name} for the runs asked, from their workflow scripts: the meta name, else the file's name."""
    names = {}
    for run in runs:
        for path in globs(folders, "*", "workflows", "scripts", "*-%s.js" % glob.escape(run)):
            match = SCRIPT.match(os.path.basename(path))
            if match and match.group("run") == run:
                break
        else:
            continue
        head = read_head(path, 4096)
        found = SCRIPT_NAME.search(head)
        names[match.group("run")] = found.group(1) if found else match.group("name")
    return names


def run_journal(folders, run, cache):
    """The journal of a run, its copies in every session folder merged (a resumed run keeps its journal in one of them): an agent's
    entry with a result beats one without."""
    if run not in cache:
        merged = {}
        for path in globs(folders, "*", "subagents", "workflows", glob.escape(run), "journal.jsonl"):
            lines = [line.decode("utf-8", "replace") for line in read_lines(path) if line.strip()]
            for agent_id, entry in parse_journal(lines).items():
                if agent_id not in merged or (entry["state"] != "started" and merged[agent_id]["state"] == "started"):
                    merged[agent_id] = entry
        cache[run] = merged
    return cache[run]


def newest_copies(paths, now, hours, key):
    """The newest copy of each agent in the window: a resumed run leaves its agents' transcripts in more than one session folder."""
    best = {}
    for path, mtime in recent(paths, now, hours):
        name = key(path)
        if name not in best or mtime > best[name][1]:
            best[name] = (path, mtime)
    return list(best.values())


def agent_copies(paths, now, hours, key):
    """Every copy of each agent touched in the window, by the same name newest_copies uses: {name: [paths]}. A card prices all of them."""
    copies = {}
    for path, _ in recent(paths, now, hours):
        copies.setdefault(key(path), []).append(path)
    return copies


def priced_agent(paths, now, hours, prices):
    """cost.cost_of of the messages written inside the window across `paths` (every copy of one agent's transcript, or every agent's): each
    message id once, as the main sessions are priced. The one home of the agents' pricing, for a card and for the spend block's Agents line,
    so a lane's cards add up to that line."""
    return cost.cost_of(cost.main_usage(paths, now - hours * 3600), prices)


def sibling_meta(folders, path):
    """The agent's meta.json beside this copy of its transcript, else beside any other copy (another session folder of the run)."""
    name = os.path.basename(path)[:-len(".jsonl")] + ".meta.json"
    meta = read_json(os.path.join(os.path.dirname(path), name))
    if not isinstance(meta, dict):
        meta = None
        run = os.path.basename(os.path.dirname(path))
        for other in globs(folders, "*", "subagents", "workflows", glob.escape(run), glob.escape(name)):
            found = read_json(other)
            if isinstance(found, dict):
                meta = found
                break
    return meta


READ = object()  # collect_agents' prices when its caller has not read them: it reads the file itself


class Sources:
    """What each part of a snapshot was read from (the owner, 2026-12-04, "which data is old or missing"): name -> {ok, as_of, error,
    detail, label}. `as_of` is a timestamp (when the source last changed) or None, `error` says what went wrong when ok is False,
    `detail` is one short plain line, and `label` is the plain name the page shows. One recorder is made for each snapshot and passed
    down; nothing is kept between snapshots. A part that reads nothing for lack of a recorder is left out (collect_* take None)."""

    def __init__(self):
        self.items = {}
        self.lock = threading.Lock()

    def put(self, name, label, ok=True, as_of=None, error=None, detail=None, **extra):
        with self.lock:
            self.items[name] = dict({"ok": bool(ok), "as_of": iso(as_of), "error": None if ok else (error or "could not be read"),
                                     "detail": detail, "label": label}, **extra)  # extra: a source's own facts (the checkout's behind and amber)

    def good(self, name, label, as_of=None, detail=None, **extra):
        self.put(name, label, True, as_of, None, detail, **extra)

    def bad(self, name, label, error, as_of=None, detail=None):
        self.put(name, label, False, as_of, error, detail)

    def file(self, name, label, path):
        """A file or folder: absent is fine (as_of None, nothing wrote it yet); there but unreadable is a failure."""
        if not path:
            self.good(name, label, None, "not set up on this machine")
        elif not os.path.exists(path):
            self.good(name, label, None, "nothing written yet")
        elif not os.access(path, os.R_OK):
            self.bad(name, label, "it is there but not readable", mtime_of(path))
        else:
            self.good(name, label, mtime_of(path))

    def as_dict(self):
        with self.lock:
            return {name: dict(self.items[name]) for name in sorted(self.items)}


def mtime_of(path):
    try:
        return os.path.getmtime(path)
    except OSError:
        return None


def fetch_time(common):
    """When origin/main last moved on this machine, as seconds: the newer of FETCH_HEAD's and refs/remotes/origin/main's change times,
    else packed-refs' (a fresh clone keeps its refs there), else None (nothing fetched yet is not an error)."""
    if not common:
        return None
    found = [t for t in (mtime_of(os.path.join(common, "FETCH_HEAD")), mtime_of(os.path.join(common, "refs", "remotes", "origin", "main")))
             if t is not None]
    if not found:
        packed = mtime_of(os.path.join(common, "packed-refs"))
        found = [packed] if packed is not None else []
    return max(found) if found else None


def load_limits(path=THRESHOLDS_FILE, sources=None):
    """thresholds.json as (its dict, []), or (None, [one plain line]) when it cannot be read: glance then uses every default."""
    label = "the alert limits"
    try:
        with open(path, encoding="utf-8") as handle:
            raw = json.load(handle)
    except (OSError, ValueError) as error:
        if sources is not None:
            sources.bad("thresholds", label, "it could not be read (%s)" % error)
        return None, ["the limits file %s could not be read (%s), so every limit is its default" % (os.path.basename(path), error)]
    if sources is not None:
        sources.good("thresholds", label, mtime_of(path))
    return raw, []


def read_prices(sources=None):
    """The prices file, or None when it is broken (a broken prices file costs nothing else: the cards just have no cost)."""
    label = "the model price list"
    try:
        prices = cost.load_prices()
    except ValueError as error:
        if sources is not None:
            sources.bad("prices", label, str(error))
        return None
    if sources is not None:
        sources.good("prices", label, mtime_of(cost.PRICES_FILE))
    return prices


def read_live_sessions(projects):
    """The ids of the Claude sessions whose process is still running, from the session files beside the projects folder
    (~/.claude/sessions/*.json: pid and sessionId); None when that folder is not there to read, so no session is called ended unread."""
    folder = os.path.join(os.path.dirname(os.path.dirname(projects.rstrip(os.sep))), "sessions")
    try:
        names = [name for name in os.listdir(folder) if name.endswith(".json")]
    except OSError:
        return None
    live = set()
    for name in names:
        record = read_json(os.path.join(folder, name))
        if not isinstance(record, dict) or not isinstance(record.get("sessionId"), str):
            continue
        pid = record.get("pid")
        if isinstance(pid, int) and not isinstance(pid, bool) and pid > 0:
            try:
                os.kill(pid, 0)
            except ProcessLookupError:
                continue
            except OSError:
                pass  # alive but not ours to signal
        live.add(record["sessionId"])
    return live


def collect_agents(projects, now, hours, prices=READ):
    folders = as_dirs(projects)
    cards = []
    live = read_live_sessions(folders[0])
    journals = {}
    if prices is READ:
        prices = read_prices()
    workflow_paths = globs(folders, "*", "subagents", "workflows", "*", "agent-*.jsonl")
    workflow_key = lambda p: (os.path.basename(os.path.dirname(p)), os.path.basename(p))  # noqa: E731
    workflow_copies = newest_copies(workflow_paths, now, hours, workflow_key)
    workflow_all = agent_copies(workflow_paths, now, hours, workflow_key)
    names = script_names(folders, sorted({os.path.basename(os.path.dirname(path)) for path, _ in workflow_copies}))
    for path, mtime in workflow_copies:
        run = os.path.basename(os.path.dirname(path))
        agent_id = os.path.basename(path)[len("agent-"):-len(".jsonl")]
        folder = owner_dir(folders, path)
        session = os.path.relpath(path, folder).split(os.sep)[0]
        try:
            meta = sibling_meta(folders, path)
            cards.append(agent_card("workflow", agent_id, run_journal(folders, run, journals).get(agent_id), read_transcript(path),
                                    read_head(path), now, meta=meta, run=run, workflow=names.get(run), session=session, mtime=mtime,
                                    usage_cost=priced_agent(workflow_all.get(workflow_key(path), [path]), now, hours, prices),
                                    live_sessions=live, project=os.path.basename(folder)))
        except Exception as error:  # one odd file shows as unreadable, the rest of the snapshot stands
            cards.append(unreadable_card("workflow", agent_id, path, error, now, mtime, run, session, os.path.basename(folder)))
    subagent_paths = globs(folders, "*", "subagents", "agent-*.jsonl")
    subagent_all = agent_copies(subagent_paths, now, hours, os.path.basename)
    for path, mtime in newest_copies(subagent_paths, now, hours, os.path.basename):
        agent_id = os.path.basename(path)[len("agent-"):-len(".jsonl")]
        folder = owner_dir(folders, path)
        session = os.path.relpath(path, folder).split(os.sep)[0]
        try:
            meta = read_json(path[:-len(".jsonl")] + ".meta.json")
            cards.append(agent_card("subagent", agent_id, None, read_transcript(path), read_head(path), now,
                                    meta=meta if isinstance(meta, dict) else None, session=session, mtime=mtime,
                                    usage_cost=priced_agent(subagent_all.get(os.path.basename(path), [path]), now, hours, prices),
                                    live_sessions=live, project=os.path.basename(folder)))
        except Exception as error:
            cards.append(unreadable_card("subagent", agent_id, path, error, now, mtime, None, session, os.path.basename(folder)))
    order = {"started": 0, "unreadable": 1, "failed": 2, "finished": 3}
    cards.sort(key=lambda card: (order.get(card["state"], 3), card["idle_s"] if card["idle_s"] is not None else 10 ** 9))
    return cards


def agent_transcripts(folders):
    """Every copy of every agent's transcript (workflow agents and subagents) under the project folders."""
    return globs(folders, "*", "subagents", "workflows", "*", "agent-*.jsonl") + globs(folders, "*", "subagents", "agent-*.jsonl")


def collect_agent_cost(projects, now, hours, prices, cards):
    """What the agents probably cost in the window, for the spend block: priced_agent over every copy of every agent transcript touched in
    the window, each message id once and only the messages written inside the window, the same pricing a card uses for its own agent. So a
    lane's cards add up to this line. `agents` is the number of cards with a cost. None without prices or without a priced card."""
    count = sum(1 for card in cards if isinstance(card.get("cost"), dict))
    if prices is None or not count:
        return None
    folders = as_dirs(projects)
    out = priced_agent([path for path, _ in recent(agent_transcripts(folders), now, hours)], now, hours, prices)
    out["agents"] = count
    return out


def collect_main_cost(projects, now, hours, prices):
    """What the main sessions probably cost in the window (cost.cost_of of cost.main_usage, with `sessions`), or None without prices. The
    files are the top-level session transcripts collect_sessions lists (read only); a message an agent's transcript already counted
    is left out, so a subagent is never counted twice."""
    if prices is None:
        return None
    folders = as_dirs(projects)
    paths, seen = [], set()
    for path, _ in recent(globs(folders, "*.jsonl"), now, hours):
        if os.path.basename(path) not in seen:  # the same session in two folders is read once (its messages would dedupe anyway)
            seen.add(os.path.basename(path))
            paths.append(path)
    counted = set()  # the message ids of every agent transcript in the window (each copy of a resumed run), from the usage reads' cache
    for path, _ in recent(agent_transcripts(folders), now, hours):
        counted |= cost.read_usage(path).get("ids", set())
    usage = cost.main_usage(paths, now - hours * 3600, counted)
    out = cost.cost_of(usage, prices)
    out["sessions"] = usage["sessions"]
    return out


def collect_sessions(projects, now, hours):
    lines = []
    folders = as_dirs(projects)
    seen = set()  # the same session id in two folders is one session: the newest copy comes first
    for path, mtime in recent(globs(folders, "*.jsonl"), now, hours):
        session_id = os.path.basename(path)[:-len(".jsonl")]
        if session_id in seen:
            continue
        seen.add(session_id)
        project = os.path.basename(owner_dir(folders, path))
        try:
            lines.append(dict(session_line(session_id, read_transcript(path), now, mtime), project=project))
        except Exception as error:
            lines.append({"id": session_id, "model": None, "context_tokens": None, "last_activity": iso(mtime),
                          "idle_s": max(0, int(now - mtime)), "cwd": None, "git_branch": None, "last_tool": None, "last_tool_arg": None,
                          "project": project, "error": ("%s: %s" % (type(error).__name__, error))[:200]})
    return lines


def run_command_checked(args, cwd=ROOT, timeout=15):
    """(stdout, None) when the command ran and exited 0, else ("", one plain line that says why): so a failure can be shown, not hidden."""
    try:
        run = subprocess.run(args, cwd=cwd, capture_output=True, text=True, timeout=timeout)
    except subprocess.TimeoutExpired:
        return "", "it did not answer within %d seconds" % timeout
    except (OSError, subprocess.SubprocessError) as error:
        return "", "it could not run (%s)" % (str(error) or type(error).__name__)[:120]
    if run.returncode != 0:
        said = (run.stderr or "").strip().splitlines()
        return "", "it stopped with exit code %d%s" % (run.returncode, ": " + said[-1][:120] if said else "")
    return run.stdout, None


def run_command(args, cwd=ROOT, timeout=15):
    return run_command_checked(args, cwd, timeout)[0]


def git_checked(repo, *args):
    return run_command_checked(["git", "--no-optional-locks", "-C", repo, *args], timeout=15)


def git(repo, *args):
    return git_checked(repo, *args)[0]


FILES_CAP = 200          # the changed files one tree lists; the rest are counted in files_more
_COMMITTED = {}          # (head, origin/main's sha) -> the committed files; both fix the answer, so it is read once


def porcelain_paths(text):
    """The paths of `git status --porcelain` lines ("R  old -> new" is its new path; a quoted path loses its quotes)."""
    out = []
    for line in text.splitlines():
        path = line[3:].split(" -> ")[-1].strip()
        if len(path) >= 2 and path[0] == path[-1] == '"':
            path = path[1:-1]
        if path:
            out.append(path)
    return out


def committed_files(path, head, origin):
    """The files a tree's commits change against main (git diff origin/main...HEAD), cached by (head, origin sha)."""
    key = (head, origin)
    if key not in _COMMITTED:
        if len(_COMMITTED) > 500:
            _COMMITTED.clear()
        _COMMITTED[key] = [name for name in git(path, "diff", "--name-only", "origin/main...HEAD").splitlines() if name]
    return _COMMITTED[key]


def collect_worktrees(repo):
    """The worktrees that hold work: those with commits not on main or changed files, and those on main with changed tracked files
    (a session editing in the main checkout; untracked files are only counted off main). Each lists its changed files (`files`, at most
    FILES_CAP, `files_more` for the rest): its commits' part is cached, its working part is read on every call."""
    origin = git(repo, "rev-parse", "origin/main").strip()
    off_main = []
    for entry in parse_worktrees(git(repo, "worktree", "list", "--porcelain")):
        if not entry["head"]:
            continue
        ref = entry["branch"] or "HEAD"
        probe = subprocess.run(["git", "-C", entry["path"], "merge-base", "--is-ancestor", ref, "origin/main"], capture_output=True)
        on_main = probe.returncode == 0
        changed = porcelain_paths(git(entry["path"], "status", "--porcelain", *(["-uno"] if on_main else [])))
        if on_main and not changed:
            continue
        ahead = "0" if on_main else git(entry["path"], "rev-list", "--count", "origin/main..HEAD").strip()
        newest = git(entry["path"], "log", "-1", "--format=%ct").strip()  # when its newest commit was made: an old parked branch is not news
        committed = [] if on_main else committed_files(entry["path"], entry["head"], origin)
        seen = set(committed)
        files = committed + [name for name in changed if name not in seen]
        off_main.append({"path": entry["path"], "branch": entry["branch"] or "(detached)", "head": entry["head"],
                         "ahead": int(ahead) if ahead.isdigit() else None, "dirty_files": len(changed), "on_main": on_main,
                         "last_commit_ts": int(newest) if newest.isdigit() else None,
                         "files": files[:FILES_CAP], "files_more": max(0, len(files) - FILES_CAP), "stacked_on": []})
    stack_trees(repo, off_main)
    return off_main


def stack_trees(repo, trees):
    """Marks each tree off main whose head is above another's (a branch stacked on one that has not landed): its `stacked_on` lists the
    folder names of the trees below it. Only trees that share a file are asked, each pair once (is_ancestor caches the answer)."""
    off = [tree for tree in trees if not tree["on_main"] and tree["head"]]
    for upper in off:
        for lower in off:
            if lower is upper or lower["head"] == upper["head"] or not set(lower["files"]) & set(upper["files"]):
                continue
            if is_ancestor(repo, lower["head"], upper["head"]):
                upper["stacked_on"].append(os.path.basename(lower["path"].rstrip("/")))


def checkout_words(behind, on_main):
    """The main checkout's line as the page shows it after "The main checkout is": where it stands against main, in plain words."""
    where = "" if on_main else "on a branch that is not on main, "
    if behind == 0:
        return where + "level with main"
    return "%s%d change%s behind main, so a session reading it sees older docs; Mission itself reads main" % (where, behind, "" if behind == 1 else "s")


def checkout_amber(behind, oldest, now, limits):
    """True when the checkout is more than checkout_behind_max changes behind main and has been for longer than checkout_behind_min minutes
    (`oldest`: when the first change it lacks reached main, as seconds; None when it lacks none)."""
    limits = glance.read_limits(limits)[0]
    return bool(behind > limits["checkout_behind_max"] and oldest is not None and now - oldest > limits["checkout_behind_min"] * 60)


def collect_checkout(path, sources, now, limits=None):
    """The main checkout against main (the owner, 2026-12-04, "is the checkout a session reads behind?"): how many of main's merges it lacks
    (`behind`), and `amber` once that is over the limit for long enough. It never fails the snapshot: unreadable is a failed source."""
    label = "the main checkout"
    text, error = git_checked(path, "rev-list", "--count", "--first-parent", "HEAD..origin/main")
    if error or not text.strip().isdigit():
        sources.bad("checkout", label, "its place against main could not be read (%s)" % (error or "no count came back"))
        return
    behind = int(text.strip())
    stamps = git(path, "log", "--first-parent", "--format=%ct", "HEAD..origin/main").split()
    oldest = int(stamps[-1]) if stamps and stamps[-1].isdigit() else None
    on_main = git_checked(path, "merge-base", "--is-ancestor", "HEAD", "origin/main")[1] is None  # a detached HEAD on main is fine
    branch = git(path, "symbolic-ref", "--quiet", "--short", "HEAD").strip() or None
    sources.good("checkout", label, None, checkout_words(behind, on_main), behind=behind, amber=checkout_amber(behind, oldest, now, limits),
                 branch=branch, on_main=on_main)


def plan_titles(path):
    """{slug: title} of a plan file's PRs (read_plan has checked the file; an odd entry is skipped)."""
    try:
        with open(path, encoding="utf-8") as handle:
            data = json.load(handle)
    except (OSError, ValueError):
        return {}
    prs = data.get("prs") if isinstance(data, dict) else data
    return {pr["slug"]: pr["title"].strip() for pr in prs or [] if isinstance(pr, dict) and isinstance(pr.get("slug"), str)
            and isinstance(pr.get("title"), str) and pr["title"].strip()}


PLAN_STAGES = ("planned", "in_lane", "landed", "ci", "looked")   # the order a PR goes through; Health counts the PRs that reached each


def plan_key(path):
    """A plan's key: the stem of its folder ("control-panel-plan-1203"), so two plans never share one and a rename of the display name keeps it."""
    return os.path.basename(os.path.dirname(os.path.abspath(path)))


def stage_prs(repo, prs, done, green=None):
    """Each plan PR (plan_progress.read_prs) as the snapshot carries it: slug, order, title, kind, depends_on, paths (a count), files (the paths themselves, only until it lands: glance's plan_overlap reads them), player_text (whether),
    and its evidence: landed (sha, time), ci ('green', 'waiting', 'unknown'; None until it lands), look ('seen', 'not seen', 'missing', 'n/a';
    None until it lands), needs_look (it has player text, by the plan or by its merge's files) and stages {planned, in_lane, landed, ci,
    looked} as booleans: looked is a look seen, or a landed PR that needs none. in_lane is True once it landed; glance.plan_health adds
    the PRs a live lane works on now. A merge of any age keeps its sha and stages: the whole log of main is read, not the page's last 15."""
    log = merge_log(repo)
    covered = ci_sets(repo, green["sha"], log["tip"]) if green and log["tip"] else None
    out = []
    for pr in prs:
        landed = pr["slug"] in done
        row = log["by_slug"].get(pr["slug"]) if landed else None
        ci = None if not landed else ci_stage(covered, row["sha"]) if row else "unknown"
        look = looked(repo, row, row["slug"]) if row else None
        # A client look is owed only by a PR with player text: the plan's word, or what its merge changed (ship.sh's file rules).
        needs_look = bool(pr["player_text"]) or bool(row and player_text(changed_in(repo, row["sha"])))
        out.append({"slug": pr["slug"], "order": pr["order"], "title": pr["title"], "kind": pr["kind"], "depends_on": pr["depends_on"],
                    "paths": len(pr["paths"]), "files": [] if landed else list(pr["paths"]), "player_text": bool(pr["player_text"]), "landed": landed,
                    "sha": row["sha"][:9] if row else None, "landed_at": iso(row["time"]) if row else None, "ci": ci, "look": look,
                    "needs_look": needs_look,
                    "stages": {"planned": True, "in_lane": landed, "landed": landed, "ci": ci == "green",
                               "looked": look == "seen" or (landed and not needs_look)}})
    return out


def restage_ci(repo, plans, green):
    """Sets each landed plan PR's ci stage from the last green full run (known only after the plans are read). Read-only on git."""
    log = merge_log(repo)
    covered = ci_sets(repo, green["sha"], log["tip"]) if green and log["tip"] else None
    for plan in plans:
        for pr in plan.get("prs") or []:
            if pr["landed"]:
                row = log["by_slug"].get(pr["slug"])
                pr["ci"] = ci_stage(covered, row["sha"]) if row else "unknown"
                pr["stages"]["ci"] = pr["ci"] == "green"


def collect_plans(repo, audit, sources=None, green=None):
    """Every plan under `audit` with its PRs and their stages (stage_prs), keyed by its folder stem. `green` is the last green full run
    (collect_last_green), which the snapshot only knows afterwards: it calls restage_ci then."""
    sources = sources if sources is not None else Sources()
    try:
        import plan_progress  # tools/ is on sys.path once, from the top of this file
    except ImportError:
        sources.bad("plans", "the progress of the plans", "the plan reader is missing")
        return []
    plans = []
    try:
        done = plan_progress.landed(repo, "origin/main")
    except Exception as error:  # not a git folder, no origin/main: no plans rather than no snapshot
        sources.bad("plans", "the progress of the plans", "the list of landed work could not be read (%s)" % (str(error) or type(error).__name__)[:120])
        return []
    paths = sorted(glob.glob(os.path.join(audit, "*", "*-plan-final.json")))
    if not paths:
        sources.good("plans", "the progress of the plans", None, "no plan files found")
    for path in paths:
        # The plan's name as Health draws it (glance.plan_name, from its folder), so two plans never read alike
        named = glance.plan_name({"file": path})
        named += "" if named.lower().endswith("plan") else " plan"
        key, label = "plan:" + os.path.relpath(path, audit), "the progress of the %s" % (named[:1].lower() + named[1:])
        try:
            name, slugs, _ = plan_progress.read_plan(path)
            prs, warnings = plan_progress.read_prs(path)
            staged = stage_prs(repo, prs, done, green)
        except plan_progress.PlanError as error:
            sources.bad(key, label, "the plan file is broken or could not be read", mtime_of(path), str(error)[:200])  # the path stays in the detail
            continue
        plans.append({"name": name, "key": plan_key(path), "file": path, "landed": sum(1 for slug in slugs if slug in done), "total": len(slugs),
                      "titles": plan_titles(path), "prs": staged, "warnings": warnings})
        sources.good(key, label, mtime_of(path),
                     " ".join(["%d of %d PRs landed." % (plans[-1]["landed"], len(slugs))] + warnings))
    return plans


def common_dir(repo):
    return git(repo, "rev-parse", "--path-format=absolute", "--git-common-dir").strip()


def collect_handoffs(repo, count=3, hours=24 * 3650, sources=None):
    common = common_dir(repo)
    base = os.path.dirname(common) if common.endswith(".git") else repo
    found = recent(glob.glob(os.path.join(base, ".claude", "handoffs", "*.md")), time.time(), hours)
    if sources is not None:
        folder = os.path.join(base, ".claude", "handoffs")
        if not os.path.isdir(folder):
            sources.good("handoffs", "the handoff notes", None, "no handoff folder yet")
        elif not os.access(folder, os.R_OK):
            sources.bad("handoffs", "the handoff notes", "the folder is there but not readable")
        else:
            sources.good("handoffs", "the handoff notes", found[0][1] if found else mtime_of(folder), "%d notes" % len(found))
    return [{"file": os.path.basename(path), "time": iso(handoff_time(os.path.basename(path), mtime))} for path, mtime in found[:count]]


def collect_last_ci(repo, sources=None):
    """The newest full-CI record from the run log's tail, else from the whole file (a long stretch with no full CI pushes it out of the
    tail). It may be red; the last green run, from every source, is collect_last_green's. It records no source (that one does)."""
    common = common_dir(repo)
    if not common:
        return None
    path = os.path.join(common, "void-reclaimer-runs.jsonl")
    for tail in (262_144, None):
        found = last_ci([line.decode("utf-8", "replace") for line in read_lines(path, tail)])
        if found:
            return found
    return None


def summaries_source(folder, sources, labels=None, now=None):
    """The written summaries in Sources (mission-summary-page): how many sections have one and when the newest was kept, and, drawn amber,
    a refusal the page hides. A refusal newer than the paragraph it would have replaced (a section's after its kept file, or a whole
    batch's after the newest kept file) leaves the older paragraph showing; a refusal of a section's first paragraph (or of a whole batch
    while none is kept) leaves it with none, and is named only for REFUSAL_FIRST_DAYS. A refusal naming a section not in `labels` (the
    'section' rule: a part the model made up) replaced nothing and is left out. Read only."""
    label = "the written summaries"
    if not folder:
        return sources.good("summaries", label, None, "not set up on this machine")
    if not os.path.isdir(folder):
        return sources.good("summaries", label, None, "none written yet")
    kept, newest = {}, None
    for path in glob.glob(os.path.join(folder, "*.json")):
        try:
            with open(path, encoding="utf-8") as handle:
                data = json.load(handle)
        except (OSError, ValueError):
            return sources.bad("summaries", label, "a summary file could not be read", mtime_of(path), os.path.basename(path))
        stamp = parse_time(data.get("written_at")) if isinstance(data, dict) else None
        if stamp is not None:
            kept[os.path.basename(path)[:-len(".json")]] = stamp
            newest = stamp if newest is None else max(newest, stamp)
    labels = labels or {}
    cutoff = (time.time() if now is None else now) - REFUSAL_FIRST_DAYS * 86400
    late, first = {}, {}
    try:
        with open(os.path.join(folder, "refusals.jsonl"), encoding="utf-8") as handle:
            lines = handle.read().splitlines()
    except OSError:
        lines = []
    for text in lines:
        try:
            row = json.loads(text)
        except ValueError:
            continue
        stamp = parse_time(row.get("time")) if isinstance(row, dict) else None
        if stamp is None:
            continue
        sid = row.get("section") if isinstance(row.get("section"), str) else None
        if sid is not None and sid not in labels:
            continue   # no such part: its refusal replaced no paragraph
        after = kept.get(sid) if sid else newest
        if after is not None:
            if stamp > after:
                late[sid] = row.get("rule")   # the newest refusal of each section wins (the log is oldest first)
                first.pop(sid, None)
        elif stamp >= cutoff:
            first[sid] = row.get("rule")
    detail = "%d %s" % (len(kept), "section has one" if len(kept) == 1 else "sections have one")
    if None in first:   # a whole batch refused while no paragraph is kept at all
        detail += "; the first batch was refused because %s, so none shows yet" % REFUSAL_WORDS.get(first.pop(None), "it broke a rule")
        amber_first = True
    else:
        amber_first = bool(first)
    for found, one, many in ((first, "a first one for %s was refused because %s, so it has none yet",
                              "first ones for %s and %s were refused, so they have none yet"),
                             (late, "a newer one for %s was refused because %s, so the older one still shows",
                              "newer ones for %s and %s were refused, so the older ones still show")):
        named = [(labels.get(sid) if sid else "a whole batch", rule)
                 for sid, rule in sorted(found.items(), key=lambda pair: (pair[0] is None, str(pair[0])))]
        if len(named) == 1:
            detail += "; " + one % (named[0][0], REFUSAL_WORDS.get(named[0][1], "it broke a rule"))
        elif named:
            names = [name for name, _rule in named[:3]] + (["%d more" % (len(named) - 3)] if len(named) > 3 else [])
            detail += "; " + many % (", ".join(names[:-1]), names[-1])
    return sources.good("summaries", label, newest, detail, amber=bool(late) or amber_first)


def inbox_path(repo):
    """Where the other machine's posted events are kept: in the repository's git common dir, shared by every worktree (None with no repo)."""
    common = common_dir(repo)
    return os.path.join(common, INBOX_NAME) if common else None


def jobs_path():
    """The heavy job log (tools/heavy.sh): VR_HEAVY_JOBLOG when set, else the one beside the machine's lock."""
    if "VR_HEAVY_JOBLOG" in os.environ:
        return os.environ["VR_HEAVY_JOBLOG"] or None
    lock = os.environ.get("VR_HEAVY_LOCK", "/tmp/void-reclaimer-heavy.lock")
    return (lock[:-len(".lock")] if lock.endswith(".lock") else lock) + "-jobs.log"


def lines_since(path, cutoff, stamp):
    """The lines of a log file (as text) from `cutoff` on, newest end read first: tails of 256 KB, 1 MB, 4 MB, then the whole file, until
    the first line of the tail is older than the cutoff. `stamp(line)` gives a line's seconds since 1970, or None."""
    if not path:
        return []
    lines = []
    for tail in (262_144, 1_048_576, 4_194_304, None):
        lines = [line.decode("utf-8", "replace") for line in read_lines(path, tail) if line.strip()]
        first = next((t for t in (stamp(line) for line in lines) if t is not None), None)
        if tail is None or first is None or first < cutoff:
            break
        try:
            if os.path.getsize(path) <= tail:
                break
        except OSError:
            break
    return lines


def json_stamp(line):
    try:
        record = json.loads(line)
    except (ValueError, RecursionError):
        return None
    return parse_time(record.get("time")) if isinstance(record, dict) else None


def jobs_stamp(line):
    parts = line.split("\t")
    try:
        return float(parts[2])
    except (IndexError, ValueError):
        return None


def landed_commits(repo, cards):
    """The commits handed back unmerged that origin/main holds (a lander merged them as they were); a few git calls at most."""
    found = set()
    for card in cards:
        result = card.get("result") if isinstance(card.get("result"), dict) else {}
        commit = result.get("commit")
        if is_unshipped(result) and isinstance(commit, str) and re.fullmatch(r"[0-9a-f]{7,40}", commit):
            try:
                probe = subprocess.run(["git", "--no-optional-locks", "-C", repo, "merge-base", "--is-ancestor", commit, "origin/main"],
                                       capture_output=True, timeout=5)
            except (OSError, subprocess.SubprocessError):
                continue
            if probe.returncode == 0:
                found.add(commit)
    return found


def main_history(repo, sources=None):
    """main's last 300 first-parent merges, newest first ([{sha, time, subject}]). With a recorder it also says how old the fetch is."""
    text, error = git_checked(repo, "log", "origin/main", "--first-parent", "-300", "--format=%h%x09%cI%x09%s")
    if sources is not None:
        label, when = "the list of merges on main", fetch_time(common_dir(repo))
        if error:
            sources.bad("origin_main", label, "the merge list could not be read (%s)" % error, when)
        else:
            sources.good("origin_main", label, when, None if when is not None else "nothing fetched here yet")
    return parse_merges(text)


# ---- merge evidence: every merge on main, the last green full run, and each merge's test and client-look proof ---------------------
# (Mission Control round 3, mission-merge-evidence; the reading side of the full run's posted result, ci-post-result)

CLIENT_LOOK_SINCE = parse_time("2026-11-13T00:00:00Z")   # the owner's rule of looking at player text in a client starts here (CLAUDE.md, Tests)
LOOK_LINE = re.compile(r"Client look:|Not seen in a client:")
# What tools/ship.sh calls player text, by file: a lang file or lang provider, and HUD, hold and screen code (its lines 76-86 and 169-185).
PLAYER_TEXT = re.compile(r"(?:^|/)lang/en_us\.json$|LangProvider[^/]*\.java$|^src/main/java/.+/client/(?:hud|hold|screen)/.+\.java$")
ANCESTOR_TRIES = 25      # the run records one source is asked about before it gives up (a record of a commit not on main is skipped)
_MERGE_LOG = {}          # repo -> (origin/main's sha, the log); the log is read again only when main moves
_HANDOFF_RUN = {}        # repo -> (origin/main's sha, the commit HANDOFF.md names)
_CI_SETS = {}            # repo -> (green sha, origin/main's sha, the sets)
_LOOKED = {}             # (repo, merge sha) -> the evidence
_CHANGED = {}            # (repo, merge sha) -> the files the merge brought to main
_ANCESTOR = {}           # (repo, commit, tip) -> whether commit is an ancestor of tip (the answer never changes)


def full_sha(repo, rev):
    """The full commit hash a name or short hash stands for, or None."""
    if not isinstance(rev, str) or not re.fullmatch(r"[0-9A-Za-z./_-]{4,80}", rev):
        return None
    out = git(repo, "rev-parse", "--verify", "-q", rev + "^{commit}").strip()
    return out if re.fullmatch(r"[0-9a-f]{40}", out) else None


def is_ancestor(repo, commit, tip):
    key = (repo, commit, tip)
    if key not in _ANCESTOR:
        try:
            probe = subprocess.run(["git", "--no-optional-locks", "-C", repo, "merge-base", "--is-ancestor", commit, tip],
                                   capture_output=True, timeout=10)
        except (OSError, subprocess.SubprocessError):
            return False
        _ANCESTOR[key] = probe.returncode == 0
    return _ANCESTOR[key]


def merge_log(repo):
    """Every merge on origin/main's first-parent line, newest first, read once for each sha of origin/main:
    {tip, merges: [{sha, time (seconds), subject, slug, title}], by_slug: {slug: merge (the newest of it)}, slugs: set, error}.
    The title is sections.title_of's plain one, with every slug the log names known to it. main_history stays the timeline's shorter list."""
    tip = full_sha(repo, "origin/main")
    if tip is None:
        return {"tip": None, "merges": [], "by_slug": {}, "slugs": set(), "error": "origin/main could not be read"}
    held = _MERGE_LOG.get(repo)
    if held and held[0] == tip:
        return held[1]
    text, error = git_checked(repo, "log", tip, "--first-parent", "--merges", "--format=%H%x09%ct%x09%s")
    if error:
        return {"tip": tip, "merges": [], "by_slug": {}, "slugs": set(), "error": error}
    rows = []
    for line in text.splitlines():
        parts = line.split("\t", 2)
        if len(parts) == 3 and parts[1].isdigit():
            rows.append({"sha": parts[0], "time": int(parts[1]), "subject": parts[2], "slug": sections.slug_of(parts[2])})
    slugs = {row["slug"] for row in rows if row["slug"]}
    by_slug = {}
    for row in rows:
        row["title"] = sections.title_of(row["subject"], known_slugs=slugs)
        if row["slug"] and row["slug"] not in by_slug:
            by_slug[row["slug"]] = row
    log = {"tip": tip, "merges": rows, "by_slug": by_slug, "slugs": slugs, "error": None}
    _MERGE_LOG[repo] = (tip, log)
    return log


def commit_time(repo, sha):
    text = git(repo, "show", "-s", "--format=%ct", sha).strip()
    return int(text) if text.isdigit() else None


def handoff_run(repo, tip):
    """The commit HANDOFF.md at origin/main names as the last green full run (ci_due.LAST_RUN), or None; read once for each sha of main."""
    held = _HANDOFF_RUN.get(repo)
    if held and held[0] == tip:
        return held[1]
    found = ci_due.LAST_RUN.search(git(repo, "show", "origin/main:HANDOFF.md"))
    commit = full_sha(repo, found.group(1)) if found else None
    _HANDOFF_RUN[repo] = (tip, commit)
    return commit


def full_runs(run_lines, inbox_lines):
    """The full-scope runs the run log and the inbox record, newest first within each source: [{source, ok, sha, ts, time}]. A run log
    record counts when tool is ci and suite is all (a run that skipped the restart tests is all-no-restart and never counts); an inbox
    event when its kind is full-ci (ci_post.py posts a partial run as ci-partial) and it carries a hash; its tone says passed or failed."""
    out = {"run log": [], "inbox": []}
    for line in run_lines:
        try:
            record = json.loads(line)
        except (ValueError, RecursionError, TypeError):
            continue
        if isinstance(record, dict) and record.get("tool") == "ci" and record.get("suite") == "all" and record.get("result") in ("ok", "fail"):
            ts = parse_time(record.get("time"))
            if ts is not None and isinstance(record.get("sha"), str):
                out["run log"].append({"source": "run log", "ok": record["result"] == "ok", "sha": record["sha"], "ts": ts, "time": record["time"]})
    for line in inbox_lines:
        try:
            record = json.loads(line)
        except (ValueError, RecursionError, TypeError):
            continue
        if isinstance(record, dict) and record.get("kind") == "full-ci" and isinstance(record.get("text"), str) \
                and isinstance(record.get("hash"), str):
            tone = posted_tone("full-ci", record["text"])
            ts = parse_time(record.get("time"))
            if tone in ("ok", "bad") and ts is not None:
                out["inbox"].append({"source": "inbox", "ok": tone == "ok", "sha": record["hash"], "ts": ts, "time": record["time"]})
    for runs in out.values():
        runs.sort(key=lambda run: run["ts"], reverse=True)
    return out


def newest_on_main(repo, ok, runs, tip):
    """The newest run of `runs` whose outcome is `ok` and whose commit is an ancestor of origin/main, with its commit in full, or None."""
    tries = 0
    for run in runs:
        if run["ok"] != ok:
            continue
        sha = full_sha(repo, run["sha"])
        tries += 1
        if sha and is_ancestor(repo, sha, tip):
            return dict(run, sha=sha)
        if tries >= ANCESTOR_TRIES:
            break
    return None


def newer_run(repo, a, b):
    """Whether run a is of a newer commit than run b: by ancestry when one holds the other, else by the commit's time."""
    if a["sha"] == b["sha"]:
        return False
    if is_ancestor(repo, b["sha"], a["sha"]):
        return True
    if is_ancestor(repo, a["sha"], b["sha"]):
        return False
    return (commit_time(repo, a["sha"]) or 0) > (commit_time(repo, b["sha"]) or 0)


def last_green_ci(repo, run_lines, inbox_lines):
    """The last green full test run of main, from the newest by ancestry of three sources, each a candidate only when its commit is an
    ancestor of origin/main: the run log (tool ci, suite all, ok), HANDOFF.md at origin/main (ci_due.LAST_RUN) and the inbox (a full-ci
    event that passed and names a hash). Returns {sha, time, source, last_red} or None; last_red is a newer failed full run
    ({sha, time, source}) or None."""
    tip = full_sha(repo, "origin/main")
    if tip is None:
        return None
    runs = full_runs(run_lines, inbox_lines)
    candidates = [newest_on_main(repo, True, runs["run log"], tip)]
    handed = handoff_run(repo, tip)
    if handed and is_ancestor(repo, handed, tip):
        stamp = commit_time(repo, handed)
        candidates.append({"source": "handoff", "ok": True, "sha": handed, "ts": stamp or 0, "time": iso(stamp)})
    candidates.append(newest_on_main(repo, True, runs["inbox"], tip))
    best = None
    for candidate in candidates:
        if candidate and (best is None or newer_run(repo, candidate, best)):
            best = candidate
    if best is None:
        return None
    reds = [newest_on_main(repo, False, runs[name], tip) for name in ("run log", "inbox")]
    red = None
    for candidate in reds:
        if candidate and candidate["ts"] > best["ts"] and (red is None or candidate["ts"] > red["ts"]):
            red = candidate
    return {"sha": best["sha"], "time": best["time"], "source": best["source"],
            "last_red": {"sha": red["sha"], "time": red["time"], "source": red["source"]} if red else None}


def ci_sets(repo, green, tip):
    """What the last green run covers: {green: the first-parent merges up to it, waiting: the merges after it up to origin/main, newest
    first}, as sets and lists of full hashes; read once for each pair of green sha and origin/main's sha."""
    held = _CI_SETS.get(repo)
    if held and held[0] == (green, tip):
        return held[1]
    done, _ = git_checked(repo, "rev-list", "--first-parent", "--merges", green)
    after, _ = git_checked(repo, "rev-list", "--first-parent", "--merges", "%s..%s" % (green, tip))
    found = {"green": set(done.split()), "waiting": after.split(), "waiting_set": set(after.split())}
    _CI_SETS[repo] = ((green, tip), found)
    return found


def player_text(files):
    """Whether a merge's changed files hold what a player reads, by tools/ship.sh's rules: a lang file or lang provider, and the HUD, hold
    and screen code of the client."""
    return any(PLAYER_TEXT.search(name) for name in files)


def look_line(text):
    """'seen' for a note with a 'Client look:' line, 'not seen' for one with only 'Not seen in a client:', else None."""
    found = {match.group(0) for match in LOOK_LINE.finditer(text or "")}
    return "seen" if "Client look:" in found else "not seen" if found else None


def note_text(repo, rev, path):
    text, error = git_checked(repo, "show", "%s:%s" % (rev, path))
    return None if error else text


def fold_lines(repo, merge_sha, slug):
    """What the merge adds to PROGRESS.md under the heading that names the slug ('## Title (date, slug)'): the fold's copy of a note."""
    text, _ = git_checked(repo, "diff", "-U0", "%s^1" % merge_sha, merge_sha, "--", "PROGRESS.md")
    return fold_lines_in(text, slug)


def fold_lines_in(text, slug):
    """The lines a `git diff -U0` of PROGRESS.md adds under the heading that names the slug."""
    inside, kept = False, []
    for line in text.splitlines():
        if line.startswith("+## ") or line.startswith("+# "):
            inside = bool(re.search(r"[(,]\s*%s\)\s*$" % re.escape(slug), line[1:].strip()))
        elif inside and line.startswith("+") and not line.startswith("+++"):
            kept.append(line[1:])
    return "\n".join(kept)


def looked(repo, merge, slug, files=None):
    """The merge's client-look evidence: 'seen', 'not seen', 'missing' (it changes player text and says neither) or 'n/a' (a merge before the
    rule, 2026-11-13, or one with no player text and no look line). The line is searched in the note at the merge's branch tip
    (docs/progress/SLUG.md), else the note's last version on the branch (a fold deletes it), else the lines the merge adds to PROGRESS.md
    under the slug's heading. Read once for each merge."""
    key = (repo, merge["sha"])
    if key in _LOOKED:
        return _LOOKED[key]
    state = "n/a"
    if merge.get("time", 0) >= CLIENT_LOOK_SINCE and slug:
        name = slug.split("/")[-1]
        path = "docs/progress/%s.md" % name
        text = note_text(repo, merge["sha"] + "^2", path)
        if text is None:
            log, _ = git_checked(repo, "log", "--format=%H", "%s^1..%s^2" % (merge["sha"], merge["sha"]), "--", path)
            for commit in log.split():
                text = note_text(repo, commit, path) or note_text(repo, commit + "^", path)
                if text is not None:
                    break
        found = look_line(text)
        if found is None:
            found = look_line(fold_lines(repo, merge["sha"], name))
        if found is None and (player_text(changed_in(repo, merge["sha"])) if files is None else player_text(files)):
            found = "missing"
        state = found or "n/a"
    _LOOKED[key] = state
    return state


def changed_in(repo, sha):
    """The files a merge brought to main (added or modified against its first parent). Read once for each merge: they never change."""
    key = (repo, sha)
    if key not in _CHANGED:
        text, error = git_checked(repo, "diff", "--name-only", "--diff-filter=AM", "--no-renames", "%s^1" % sha, sha)
        if error:
            return []
        _CHANGED[key] = [line for line in text.splitlines() if line]
    return _CHANGED[key]


def day_words(ts):
    """A time as a day the owner reads: '4 December'."""
    when = datetime.datetime.fromtimestamp(ts)
    return "%d %s" % (when.day, when.strftime("%B"))


def collect_last_green(repo, sources=None, inbox=None):
    """The last green full run and the merges waiting for the next one, read from the run log, HANDOFF.md and the inbox:
    {sha, time, source, text, last_red, last_red_text, waiting: {count, merges}} or None. The winning source is recorded as
    sources.last_full_ci in a plain line."""
    label = "the last full test run"
    common = common_dir(repo)
    paths = [os.path.join(common, "void-reclaimer-runs.jsonl") if common else None,
             inbox if inbox is not None else os.path.join(common, INBOX_NAME) if common else None]
    found = None
    for tail in (262_144, None):
        lines = [[line.decode("utf-8", "replace") for line in read_lines(path, tail) if line.strip()] if path else [] for path in paths]
        found = last_green_ci(repo, lines[0], lines[1])
        if found or tail is None:
            break
    if not found:
        if sources is not None:
            sources.good("last_full_ci", label, None, "no full test run is recorded as passed on main yet")
        return None
    tip = full_sha(repo, "origin/main")
    found["waiting"] = {"count": 0, "merges": []}
    if tip:
        found["waiting"] = {"count": len(ci_sets(repo, found["sha"], tip)["waiting"]), "merges": ci_sets(repo, found["sha"], tip)["waiting"]}
    ts = parse_time(found["time"])
    say = {"run log": "the run log", "handoff": "the handoff notes", "inbox": "a result the other machine posted"}[found["source"]]
    found["text"] = "The last full test run passed%s (from %s)" % (" on " + day_words(ts) if ts else "", say)
    red_ts = parse_time(found["last_red"]["time"]) if found["last_red"] else None
    found["last_red_text"] = "A newer full test run%s failed" % (" on " + day_words(red_ts) if red_ts else "") if found["last_red"] else None
    if sources is not None:
        sources.good("last_full_ci", label, ts, found["text"])
    return found


def ci_stage(covered, sha):
    """'green' when the last green full run covers the merge, 'waiting' when it came after, else 'unknown' (`covered`: ci_sets' answer, or
    None with no green run)."""
    if covered is None:
        return "unknown"
    return "waiting" if sha in covered["waiting_set"] else "green" if sha in covered["green"] else "unknown"


def collect_merge_evidence(repo, merges, green, limit=15):
    """Fills each of the first `limit` merges (collect.parse_merges rows, newest first) with its evidence: title, ci ('green' when the last
    green full run covers it, 'waiting' when it came after, 'unknown' with no green run), player_text and look. Read-only, cached by sha."""
    log = merge_log(repo)
    by_sha = {row["sha"]: row for row in log["merges"]}
    covered = ci_sets(repo, green["sha"], log["tip"]) if green and log["tip"] else None
    for merge in merges[:limit]:
        row = next((full for sha, full in by_sha.items() if sha.startswith(merge.get("sha") or "-")), None)
        if row is None:
            continue
        files = changed_in(repo, row["sha"])
        ci = ci_stage(covered, row["sha"])
        merge["evidence"] = {"title": row["title"], "slug": row["slug"], "ci": ci, "player_text": player_text(files),
                             "look": looked(repo, row, row["slug"], files)}


# ---- sections: what landed in each part of the mod and what is being worked on (Mission Control round 3, mission-sections-collect) ---------
# The reading side of the section map (sections.py, sections.json): every merge of the last SECTION_DAYS days placed in a section, the live work
# and the plan PRs not yet built placed the same way, and a count for each section. The page and the section panel read it (later PRs).

SECTION_DAYS = 30        # how far back the merge log reads: no cap on the number of merges, only on their age
SECTION_ROWS = 15        # the newest merges one section lists (its counts cover every merge of the window)
SECTION_RECENT_DAYS = 7  # the short window of landed_7d
_SECTION_LOG = {}        # repo -> {tip, rows: [{sha, time, subject, files}] newest first, reads}: read again only for the merges after the tip it holds
_SECTION_CLASS = {}      # (map stamp, merge sha) -> (primary, tags, how); a changed map starts it again


def section_rows(text):
    """Parses `git log --first-parent --merges --diff-merges=first-parent -M --name-status --format=%x1e%H%x1f%ct%x1f%s`: [{sha, time, subject,
    files: [(status, path)]}] in the log's order (newest first)."""
    rows = []
    for block in text.split("\x1e"):
        head, _sep, body = block.partition("\n")
        parts = head.split("\x1f")
        if len(parts) != 3 or not parts[1].isdigit():
            continue
        files = []
        for line in body.splitlines():
            cells = line.split("\t")
            if len(cells) >= 2 and cells[0]:
                files.append((cells[0], cells[-1]))
        rows.append({"sha": parts[0].strip(), "time": int(parts[1]), "subject": parts[2], "files": files})
    return rows


def merge_history(repo, tip):
    """Every merge on origin/main's first-parent line with the files each brought (renames found), newest first, as (rows, error). One
    git log, read once for each sha of origin/main: when main moved and the sha held is still an ancestor of the new one, only the merges
    after it are read and put in front (about 0.2 s for the whole of 3,100 merges)."""
    held = _SECTION_LOG.get(repo)
    flags = ["--first-parent", "--merges", "--diff-merges=first-parent", "-M", "--name-status", "--format=%x1e%H%x1f%ct%x1f%s"]
    if held and held["tip"] == tip:
        return held["rows"], None
    if held and is_ancestor(repo, held["tip"], tip):
        text, error = git_checked(repo, "log", "%s..%s" % (held["tip"], tip), *flags)
        rows = None if error else section_rows(text) + held["rows"]
    else:
        text, error = git_checked(repo, "log", tip, *flags)
        rows = None if error else section_rows(text)
    if error:
        return [], error
    _SECTION_LOG[repo] = {"tip": tip, "rows": rows}
    return rows, None


def section_log(repo, tip, now, days=SECTION_DAYS):
    """The merges of the last `days` days (merge_history, newest first), as (rows, error); no cap on how many."""
    since = int(now - days * 86400)
    rows, error = merge_history(repo, tip)
    if error:
        return [], error
    return [row for row in rows if row["time"] >= since], None


# ---- the history of each section: the Earlier fold, by week and then by month (mission-section-history) -------------------------------
HISTORY_WEEKS = 8        # the whole weeks before this one shown one by one (more when the oldest began its month later: no month is partial)
HISTORY_SHOWN = 50       # the merges one period's fetch lists; the rest are counted
_SECTION_HISTORY = {}    # repo -> (tip, map stamp, bounds, {sid: {(kind, key): [rows newest first]}})


def history_bounds(now, weeks=HISTORY_WEEKS):
    """(this week's Monday, the oldest Monday shown as a week) as dates in the local time zone. The oldest is the first Monday of the month
    of the Monday `weeks` weeks back, so every month older than the weeks is whole (a week belongs to the month of its Monday)."""
    today = datetime.date.fromtimestamp(now)
    current = today - datetime.timedelta(days=today.weekday())
    oldest = current - datetime.timedelta(weeks=weeks)
    first = oldest.replace(day=1)
    return current, first + datetime.timedelta(days=(7 - first.weekday()) % 7)


def history_period(ts, bounds):
    """The period of a merge made at `ts`: ('week', 'YYYY-MM-DD' of its Monday), ('month', 'YYYY-MM' of its Monday) or None in this week
    (the panel's 7-day line speaks of it), the days taken in the local time zone."""
    day = datetime.date.fromtimestamp(ts)
    monday = day - datetime.timedelta(days=day.weekday())
    current, first = bounds
    if monday >= current:
        return None
    if monday >= first:
        return ("week", monday.isoformat())
    return ("month", monday.strftime("%Y-%m"))


def section_history(repo, tip, smap, stamp, now):
    """Each section's merges before this week, by period: ({sid: {(kind, key): [rows newest first]}}, error). Merges that only moved files
    are left out; a merge counts in its own section and in each it is tagged for. Built once for each origin sha, map and week bounds."""
    bounds = history_bounds(now)
    held = _SECTION_HISTORY.get(repo)
    if held and held[:3] == (tip, stamp, bounds):
        return held[3], None
    rows, error = merge_history(repo, tip)
    if error:
        return {}, error
    out = {sid: {} for sid in smap.order}
    for row in rows:
        period = history_period(row["time"], bounds)
        if period is None:
            continue
        primary, tags, _how = place_merge(smap, stamp, row, ())
        if "moves" in tags:
            continue
        for sid in [primary] + [tag for tag in tags if tag != primary]:
            if sid in out:
                out[sid].setdefault(period, []).append(row)
    _SECTION_HISTORY[repo] = (tip, stamp, bounds, out)
    return out, None


def history_counts(periods):
    """{weeks: [{key, count}], months: [{key, count}]} newest first, periods with no merges left out."""
    found = {"weeks": [], "months": []}
    for (kind, key), rows in sorted(periods.items(), key=lambda item: item[0][1], reverse=True):
        found["weeks" if kind == "week" else "months"].append({"key": key, "count": len(rows)})
    return found


PERIOD_KEY = {"week": re.compile(r"^\d{4}-\d{2}-\d{2}$"), "month": re.compile(r"^\d{4}-\d{2}$")}


def section_period(repo, snap, sid, kind, key, now, map_path=None):
    """The merges of one section in one period of its Earlier fold (/api/section?id=ID&week=YYYY-MM-DD or &month=YYYY-MM): {id, kind, key,
    count, merges: [{title, time, ci}] newest first, at most HISTORY_SHOWN, more}, or None for a section or period it does not have."""
    data = (snap or {}).get("sections") or {}
    if kind not in PERIOD_KEY or not isinstance(key, str) or not PERIOD_KEY[kind].match(key) or not data.get("ok") or not data.get("tip"):
        return None
    smap = sections.load_map(map_path)
    if sid not in smap.by_id:
        return None
    path = map_path or sections.DEFAULT_MAP
    try:
        stat = os.stat(path)
        stamp = (stat.st_mtime_ns, stat.st_size)
    except OSError:
        stamp = (0, 0)
    found, error = section_history(repo, data["tip"], smap, stamp, now)
    rows = (found.get(sid) or {}).get((kind, key)) if not error else None
    if not rows:
        return None
    log = merge_log(repo)
    titles = {row["sha"]: row["title"] for row in log["merges"]}
    green = ((snap or {}).get("pipeline") or {}).get("green")
    covered = ci_sets(repo, green["sha"], data["tip"]) if green and green.get("sha") else None
    shown = [{"title": titles.get(row["sha"]) or sections.title_of(row["subject"], smap, None, log["slugs"]), "time": iso(row["time"]),
              "ci": ci_stage(covered, row["sha"])} for row in rows[:HISTORY_SHOWN]]
    return {"id": sid, "kind": kind, "key": key, "count": len(rows), "merges": shown, "more": max(0, len(rows) - HISTORY_SHOWN)}


def section_player_files(files):
    """The files of a merge that can carry new player text: added, changed or copied, and renamed with edits (a pure rename adds none)."""
    return [path for status, path in files if status[:1] in ("A", "M", "C") or (status[:1] == "R" and not status.startswith("R100"))]


def place_merge(smap, stamp, row, slugs):
    """(primary, tags, how) of a merge row, cached for each map stamp and sha."""
    key = (stamp, row["sha"])
    if key not in _SECTION_CLASS:
        if len(_SECTION_CLASS) > 20000:
            _SECTION_CLASS.clear()
        found = sections.classify_merge(row["subject"], row["files"], smap)
        _SECTION_CLASS[key] = (found["primary"], tuple(found["tags"]), found["how"])
    return _SECTION_CLASS[key]


def place_live(smap, live, plans):
    """Where each live work folder belongs, by the paths of the plan PR it carries (matched by slug) or else by its own changed files:
    ([{tree, branch, slug, label, agents, primary, tags, how}], [{tree, branch, slug, label, why}]). A folder with no changed file the map
    reads (nothing yet, or only ignored ones) is not placed: it is listed apart with the reason."""
    prs = {pr.get("slug"): pr for plan in plans or [] for pr in plan.get("prs") or [] if not pr.get("landed")}
    placed, unplaced = [], []
    for entry in live or []:
        if not isinstance(entry, dict) or not entry.get("live"):
            continue
        pr = prs.get(entry.get("slug"))
        files = list(pr.get("files") or []) if pr else list(entry.get("files") or [])
        read = [path for path in files if not smap.is_ignored(path)]
        base = {"tree": entry.get("tree"), "branch": entry.get("branch"), "slug": entry.get("slug"), "label": entry.get("label"),
                "agents": list(entry.get("agents") or [])}
        if not read:
            unplaced.append(dict(base, why="has changed nothing the map reads yet" if not files else "has changed only files the map ignores"))
            continue
        found = sections.classify_merge((pr or {}).get("title") or entry.get("label") or "", read, smap)
        placed.append(dict(base, primary=found["primary"], tags=[tag for tag in found["tags"] if tag != "moves"], how=found["how"]))
    return placed, unplaced


def place_planned(smap, plans, busy):
    """The plan PRs not built, each placed by its paths: [{slug, title, plan, order, ready, primary, tags, how}]. `ready`: every PR it
    depends on has landed. A PR a live folder carries (`busy`: their slugs) is the live work's, not planned."""
    landed = {pr.get("slug") for plan in plans or [] for pr in plan.get("prs") or [] if pr.get("landed")}
    out = []
    for plan in plans or []:
        for pr in plan.get("prs") or []:
            if pr.get("landed") or pr.get("slug") in busy:
                continue
            read = [path for path in pr.get("files") or [] if not smap.is_ignored(path)]
            title = sections.title_plain(pr.get("title") or pr["slug"])[0] or pr["slug"]
            found = sections.classify_merge(pr.get("title") or pr["slug"], read, smap)
            out.append({"slug": pr["slug"], "title": title, "plan": glance.plan_name(plan), "plan_key": glance.plan_key(plan),
                        "order": pr.get("order"), "ready": all(dep in landed for dep in pr.get("depends_on") or []),
                        "primary": found["primary"], "tags": [tag for tag in found["tags"] if tag != "moves"], "how": found["how"]})
    return out


# ---- the game tests of each section at the last green full run (mission-section-verified) ----------------------------------------------
GAMETEST_DIR = "src/main/java/com/voidreclaimer/gametest"
GAMETEST_GREP = (r"@GameTest(\(|$)|@GameTestGenerator|^[[:space:]]*((public|private|protected|static|final)[[:space:]]+)*void[[:space:]]+[A-Za-z0-9_]+[[:space:]]*\(")
GAMETEST_HIT = re.compile(r"^[0-9a-f]{40}:(.+?):(\d+):(.*)$")
GAMETEST_METHOD = re.compile(r"\bvoid\s+(\w+)\s*\(")
_GAMETESTS = {}  # (repo, sha) -> (the scan, None) or (None, error): the tree at a sha never changes


def gametest_scan(repo, sha):
    """Every @GameTest method of the gametest folder at `sha`, as ({path: {tests: [names], generated: bool}}, None) or (None, why). A line
    '@GameTest' alone or with '(' counts, never '@GameTestHolder' or '@GameTestGenerator'; each is paired with the next method line of its
    file. Read once for each sha."""
    key = (repo, sha)
    if key not in _GAMETESTS:
        if len(_GAMETESTS) > 8:
            _GAMETESTS.clear()
        text, error = git_checked(repo, "grep", "-nE", GAMETEST_GREP, sha, "--", GAMETEST_DIR)
        if error and not text and "exit code 1" in error:
            error = None  # git grep found nothing
        if error:
            _GAMETESTS[key] = (None, error)
        else:
            files, waiting, last = {}, False, None
            for raw in text.splitlines():
                hit = GAMETEST_HIT.match(raw)
                if not hit:
                    continue
                path, body = hit.group(1), hit.group(3)
                if path != last:
                    waiting, last = False, path
                entry = files.setdefault(path, {"tests": [], "generated": False})
                code = body.strip()
                if code.startswith("@GameTestGenerator"):
                    entry["generated"] = True
                elif re.match(r"@GameTest(\(|$)", code):
                    waiting = True
                elif waiting and GAMETEST_METHOD.search(body):
                    entry["tests"].append(GAMETEST_METHOD.search(body).group(1))
                    waiting = False
            _GAMETESTS[key] = (files, None)
    return _GAMETESTS[key]


def gametest_class_words(path):
    """A GameTest class file as the plain name the owner reads: 'ShipSpeedLimitGameTests' is 'Ship speed limit', 'CCRealGameTests' 'CC real'."""
    name = re.sub(r"(GameTests?|Tests?)$", "", os.path.basename(path)[:-5] if path.endswith(".java") else os.path.basename(path)) or os.path.basename(path)
    words = re.sub(r"(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])", " ", name).split()
    words = [word if word.isupper() and len(word) > 1 else word.lower() for word in words]
    out = " ".join(words)
    return out[:1].upper() + out[1:]


def gametest_counts(repo, sha, smap):
    """The game tests of each section at the commit `sha` (the last green full run): ({sid: {tests, restart_pairs, generated, classes}}, None) or
    (None, why). A method ending Bench is left out (a full run never registers it, GameTestFilter); a method ending BeforeRestart or
    AfterRestart is a restart pair, counted once for each name without the ending; a class with a @GameTestGenerator is only named. A class
    is placed by the section map's paths (sections.py), a class no path holds by 'other'. `classes`: [{name, tests, restart_pairs, generated}]."""
    files, error = gametest_scan(repo, sha)
    if error:
        return None, error
    out = {}
    for path in sorted(files):
        entry = files[path]
        sid = smap.path_section(path) or "other"
        group = out.setdefault(sid, {"tests": 0, "restart_pairs": 0, "generated": 0, "classes": []})
        normal, pairs = 0, set()
        for method in entry["tests"]:
            low = method.lower()
            if low.endswith("bench"):
                continue
            if low.endswith("beforerestart") or low.endswith("afterrestart"):
                pairs.add(low[:-len("beforerestart")] if low.endswith("beforerestart") else low[:-len("afterrestart")])
            else:
                normal += 1
        if not (normal or pairs or entry["generated"]):
            continue
        group["tests"] += normal
        group["restart_pairs"] += len(pairs)
        group["generated"] += 1 if entry["generated"] else 0
        group["classes"].append({"name": gametest_class_words(path), "tests": normal, "restart_pairs": len(pairs), "generated": entry["generated"]})
    return out, None


# ---- design notes that may be out of date (mission-section-fresh) ------------------------------------------------------------------
_DOC_TOUCH = {}  # (map stamp, sha) -> (is a code merge, the sections whose design notes the merge touched)


def doc_touch(smap, stamp, row):
    """(code, touched) of a merge row, cached for each map stamp and sha. `code`: the merge changed a file the map reads that is no note (not
    a .md file, nothing under docs/, nothing the map ignores); a merge of only notes and generated files is no code merge. `touched`: the ids
    of the sections whose design notes it changed: a file listed in the section's design_docs, or a CLAUDE.md the map places in the section."""
    key = (stamp, row["sha"])
    if key not in _DOC_TOUCH:
        if len(_DOC_TOUCH) > 20000:
            _DOC_TOUCH.clear()
        paths = [path for _status, path in row["files"]]
        code = any(not path.endswith(".md") and not path.startswith("docs/") and not smap.is_ignored(path) for path in paths)
        touched = set()
        for sid in smap.order:
            docs = smap.by_id[sid].get("design_docs") or []
            if any(path in docs or (os.path.basename(path) == "CLAUDE.md" and smap.path_section(path) == sid) for path in paths):
                touched.add(sid)
        _DOC_TOUCH[key] = (code, frozenset(touched))
    return _DOC_TOUCH[key]


def doc_check(seen, smap, sid, window, limit):
    """What a section's design notes lag by: {merges, untouched, window, limit, stale} from `seen` (for each of its code merges, newest first,
    whether it touched the notes; at most `window` kept), or None for a section with no design notes. stale: `limit` or more of those code
    merges did not touch them. A section with fewer code merges than `limit` can never be stale."""
    if not smap.by_id[sid].get("design_docs"):
        return None
    untouched = sum(1 for touched in seen if not touched)
    return {"merges": len(seen), "untouched": untouched, "window": window, "limit": limit, "stale": untouched >= limit}


def collect_sections(repo, pipe, live, now, sources=None, map_path=None, audit=None, limits=None):
    """What each section of the map has landed in the last 30 days and what is being worked on: {ok, error, tip, order, by_id, unplaced, rev}.
    `by_id[id]` holds label, group, world (its showcase world or 'none'), cuts_across, `landed` (its newest 15 merges: sha, time, title, how, tags, shared_with, ci, look), landed_7d,
    landed_30d, moves_30d (merges of pure renames, counted here and not in landed), last_landed_at, `live` and `planned` (lists),
    waiting_ci (merges after the last green full run), verified_recent (merges that run covers), ci_unknown (when no run is known; the three
    add up to landed_30d), not_looked (merges with player text and no client look seen), looked_seen (merges with player text and a client look seen), `gametests`
    ({ok, sha, tests, restart_pairs, generated, classes}: the game tests of the section's classes at the last green full run, gametest_counts; None with no
    green run), `doc_check` (doc_check: how many of its last doc_stale_window code merges did not touch its design notes; None with no notes) and
    other_count (merges placed by a guess: a keyword or nothing), `history` (history_counts: its merges before this week by week, then by
    month; section_period lists one period's).
    A merge counts in its own section and in each section it is tagged for. `unplaced` is the live work no section claims. Each entry's `notes`
    are its open problems, approved ideas and ideas ({broken, planned, ideas}, collect_section_notes, read from the docs at origin/main and the
    Running page's file in `audit`), and `notes` at the top holds the any-area problems, HANDOFF.md's Next list and the headings of the
    approved ideas it does not know. `rev` is a hash that changes only when the answer does: the origin sha, the map, the last green run, a
    newer failed one, the day, the plans' files, the live (tree, branch, files) and the Running page's file. The client-look state needs nothing more: it is read from the merges' own commits, which the sha covers.
    A map or a log that cannot be read gives ok False and nothing else, the reason in the 'sections' source."""
    label = "the map of sections"
    smap = sections.load_map(map_path)
    empty = {"ok": False, "error": None, "tip": None, "order": [], "by_id": {}, "unplaced": [], "rev": None}
    if not smap.ok:
        error = "; ".join(smap.errors) or "the map has no sections"
        if sources is not None:
            sources.bad("sections", label, "the map could not be used (%s)" % error[:160], mtime_of(map_path or sections.DEFAULT_MAP))
        return dict(empty, error=error)
    tip = full_sha(repo, "origin/main")
    rows, error = section_log(repo, tip, now) if tip else ([], "origin/main could not be read")
    if error:
        if sources is not None:
            sources.bad("sections", label, "the merge log could not be read (%s)" % error[:160])
        return dict(empty, error=error)
    path = map_path or sections.DEFAULT_MAP
    try:
        stat = os.stat(path)
        stamp = (stat.st_mtime_ns, stat.st_size)
    except OSError:
        stamp = (0, 0)
    log = merge_log(repo)
    green = (pipe or {}).get("green")
    covered = ci_sets(repo, green["sha"], tip) if green and green.get("sha") else None
    by_id = {sid: {"id": sid, "label": smap.by_id[sid].get("label") or sid, "group": smap.by_id[sid].get("group"),
                   "world": smap.by_id[sid].get("world") or "none",
                   "cuts_across": bool(smap.by_id[sid].get("cuts_across")), "landed": [], "landed_7d": 0, "landed_30d": 0,
                   "moves_30d": 0, "last_landed_at": None, "live": [], "planned": [], "waiting_ci": 0, "verified_recent": 0,
                   "ci_unknown": 0, "not_looked": 0, "looked_seen": 0, "other_count": 0, "gametests": None, "doc_check": None,
                   "history": None, "issue_trend": None} for sid in smap.order}
    limits = glance.read_limits(limits)[0]
    window, limit = int(limits["doc_stale_window"]), int(limits["doc_stale_untouched"])
    doc_seen = {sid: [] for sid in smap.order}
    titles = {row["sha"]: row["title"] for row in log["merges"]}
    recent = now - SECTION_RECENT_DAYS * 86400
    for row in rows:
        primary, tags, how = place_merge(smap, stamp, row, log["slugs"])
        code, touched = doc_touch(smap, stamp, row)
        shared = [primary] + [tag for tag in tags if tag != "moves" and tag != primary]
        for sid in shared:
            entry = by_id.get(sid)
            if entry is None:
                continue
            if "moves" in tags:
                entry["moves_30d"] += 1
                continue
            entry["landed_30d"] += 1
            if code and len(doc_seen[sid]) < window:
                doc_seen[sid].append(sid in touched)
            entry["landed_7d"] += 1 if row["time"] >= recent else 0
            if entry["last_landed_at"] is None:
                entry["last_landed_at"] = iso(row["time"])
            ci = ci_stage(covered, row["sha"])
            entry["waiting_ci" if ci == "waiting" else "verified_recent" if ci == "green" else "ci_unknown"] += 1
            entry["other_count"] += 1 if how in ("keyword", "other") else 0
            needs = player_text(section_player_files(row["files"]))
            seen = None
            if needs or len(entry["landed"]) < SECTION_ROWS:
                seen = looked(repo, {"sha": row["sha"], "time": row["time"]}, sections.slug_of(row["subject"]), section_player_files(row["files"]))
            if needs and seen in ("not seen", "missing"):
                entry["not_looked"] += 1
            if needs and seen == "seen":
                entry["looked_seen"] += 1
            if len(entry["landed"]) < SECTION_ROWS:
                entry["landed"].append({"sha": row["sha"][:9], "time": iso(row["time"]), "slug": sections.slug_of(row["subject"]),
                                        "title": titles.get(row["sha"]) or sections.title_of(row["subject"], smap, None, log["slugs"]),
                                        "primary": primary, "tags": list(tags), "how": how, "shared_with": [other for other in shared if other != sid],
                                        "ci": ci, "player_text": needs, "look": seen})
    for sid, entry in by_id.items():
        entry["doc_check"] = doc_check(doc_seen[sid], smap, sid, window, limit)
    history, why = section_history(repo, tip, smap, stamp, now)
    if why and sources is not None:
        sources.bad("section-history", "the history of each section", "it could not be read (%s)" % why[:160])
    for sid, entry in by_id.items():
        entry["history"] = history_counts(history.get(sid) or {}) if not why else None
    all_rows, why = merge_history(repo, tip)
    trend, why = ({}, why) if why else section_trend(repo, tip, smap, all_rows, now)   # no history is no count, never "none found"
    if why and sources is not None:
        sources.bad("issue-trend", "the problems found and fixed each week", "they could not be counted (%s)" % why[:160])
    for sid, entry in by_id.items():
        entry["issue_trend"] = trend.get(sid) if not why else None
    if green and green.get("sha"):  # the game tests of each section at the last green full run (that run is full scope)
        counted, why = gametest_counts(repo, green["sha"], smap)
        if why and sources is not None:
            sources.bad("gametests", "the game tests of each section", "they could not be counted (%s)" % why[:160])
        for sid, entry in by_id.items():
            entry["gametests"] = {"ok": counted is not None, "sha": green["sha"],
                                  **((counted or {}).get(sid) or {"tests": 0, "restart_pairs": 0, "generated": 0, "classes": []})}
    placed, unplaced = place_live(smap, live, (pipe or {}).get("plans"))
    for item in placed:
        for sid in [item["primary"]] + [tag for tag in item["tags"] if tag != item["primary"]]:
            if sid in by_id:
                by_id[sid]["live"].append({key: item[key] for key in ("tree", "branch", "slug", "label", "agents", "how")}
                                          | {"shared_with": [other for other in [item["primary"]] + item["tags"] if other != sid]})
    busy = {item.get("slug") for item in placed + unplaced}
    for item in place_planned(smap, (pipe or {}).get("plans"), busy):
        for sid in [item["primary"]] + [tag for tag in item["tags"] if tag != item["primary"]]:
            if sid in by_id:
                by_id[sid]["planned"].append({key: item[key] for key in ("slug", "title", "plan", "plan_key", "order", "ready", "how")}
                                             | {"shared_with": [other for other in [item["primary"]] + item["tags"] if other != sid]})
    plan_files = sorted((plan.get("key") or "", mtime_of(plan.get("file"))) for plan in (pipe or {}).get("plans") or [])
    work = sorted((str(item.get("tree")), str(item.get("branch")), sorted(item.get("files") or []))
                  for item in live or [] if isinstance(item, dict) and item.get("live"))
    red = (green or {}).get("last_red") or {}
    day = time.strftime("%Y-%m-%d", time.localtime(now))  # the 7- and 30-day windows move with the day
    running = newest_running(audit) if audit else None
    notes = collect_section_notes(repo, tip, smap, stamp, running, log["slugs"], sources, merge_closes(repo, rows, sources))
    for sid, entry in by_id.items():
        entry["notes"] = notes["by_id"].get(sid)
    running_stamp = [running, mtime_of(running)] if running else None
    rev = hashlib.sha1(json.dumps([tip, stamp, green.get("sha") if green else None, red.get("sha"), red.get("time"), day, plan_files, work,
                                   running_stamp, window, limit],
                                  default=str).encode()).hexdigest()[:16]
    if sources is not None:
        sources.good("sections", label, mtime_of(path), "%d merges in %d days placed, %d live folders, %d not placed" % (len(rows), SECTION_DAYS, len(placed), len(unplaced)))
    return {"ok": True, "error": None, "tip": tip, "order": list(smap.order), "by_id": by_id, "unplaced": unplaced, "rev": rev,
            "link_words": smap.link_words(),
            "notes": {"ok": notes["ok"], "any_area": notes["any_area"], "next": notes["next"], "stray_headings": notes["stray_headings"]}}


# ---- the known problems found and fixed each week (mission-issue-trend) ----------------------------------------------------------
TREND_WEEKS = 8          # the calendar weeks the fold lists, this one included
TREND_FILE = re.compile(r"^docs/known-issues/[^/_.][^/]*\.md$")   # a problem's file; _layout.md and dot files are not
_TREND_EVENTS = {}       # (repo, merge sha) -> [(kind, area, body)]: what the merge added ('found') and deleted ('fixed') of known-issue files


def trend_events(repo, rows):
    """{sha: [(kind, area, body)]} for the merges in `rows` (merge_history's): a file the merge adds ('A') is 'found', read from the merge
    itself; one it deletes ('D') is 'fixed', read from the first parent, so its area is the one it had when it went. An edit ('M') and a
    rename ('R') are neither. A file without an 'area:' line is left out. Read once for each merge sha. None when git cannot be run."""
    todo = [row for row in rows if (repo, row["sha"]) not in _TREND_EVENTS]
    if len(_TREND_EVENTS) > 20000:
        _TREND_EVENTS.clear()
    wanted = {row["sha"]: [(status[0], path) for status, path in row["files"] if status[:1] in ("A", "D") and TREND_FILE.match(path)] for row in todo}
    specs = ["%s%s:%s" % (sha, "^1" if status == "D" else "", path) for sha, each in wanted.items() for status, path in each]
    texts = read_specs(repo, specs)
    if texts is None:
        return None
    for row in todo:
        events = []
        for status, path in wanted[row["sha"]]:
            text = texts.get("%s%s:%s" % (row["sha"], "^1" if status == "D" else "", path), "")
            head, _sep, body = text.replace("\r\n", "\n").partition("\n")
            if head.startswith("area: ") and body.strip():
                events.append(("found" if status == "A" else "fixed", head[len("area: "):].strip(), " ".join(body.split())))
        _TREND_EVENTS[(repo, row["sha"])] = events
    return {row["sha"]: _TREND_EVENTS[(repo, row["sha"])] for row in rows}


def section_trend(repo, tip, smap, rows, now):
    """How many known problems each section had found and fixed lately, from the history of docs/known-issues/ on origin/main:
    ({sid: {found_7d, fixed_7d, weeks: [{key, found, fixed}] newest first}}, error). `rows` are merge_history's. The 7 days end now; the
    weeks are the calendar weeks (Monday keys) of the last TREND_WEEKS, this one included. A problem counts in the section its area
    places it in (classify_issue), as issue_rows does; a file of a 'Fixed since' area is a kept record and counts as neither."""
    current = datetime.date.fromtimestamp(now)
    current -= datetime.timedelta(days=current.weekday())
    oldest = current - datetime.timedelta(weeks=TREND_WEEKS - 1)
    start = time.mktime(oldest.timetuple())   # the oldest week begins before the 7 days do (8 weeks are more than 7 days)
    near = [row for row in rows if row["time"] >= start]
    events = trend_events(repo, near)
    if events is None:
        return {}, "git could not read the known-issue files"
    layout = read_blobs(repo, tip, [ISSUES_DIR + "_layout.md"])   # a tree with no layout has no kept records
    if layout is None:
        return {}, "git could not read the known-issue layout"
    fixed_set = fixed_areas(layout.get(ISSUES_DIR + "_layout.md", ""))
    out = {sid: {"found_7d": 0, "fixed_7d": 0, "weeks": {}} for sid in smap.order}
    for row in near:
        day = datetime.date.fromtimestamp(row["time"])
        monday = day - datetime.timedelta(days=day.weekday())
        for kind, area, body in events[row["sha"]]:
            if area in fixed_set:
                continue
            sid = sections.classify_issue(area, body, (), smap)[0]
            if sid not in out:
                continue
            if row["time"] >= now - 7 * 86400:
                out[sid][kind + "_7d"] += 1
            out[sid]["weeks"].setdefault(monday.isoformat(), {"found": 0, "fixed": 0})[kind] += 1
    for item in out.values():
        item["weeks"] = [{"key": key, **item["weeks"][key]} for key in sorted(item["weeks"], reverse=True)]
    return out, None


# ---- the ideas a landed note closes (mission-closes) ------------------------------------------------------------------------------
NOTE_PATH = re.compile(r"^docs/progress/[^/]+\.md$")
_CLOSES = {}             # (repo, merge sha) -> the ids its note closes; a merge never changes


def closes_ids(text):
    """The ids the 'Closes:' lines of a note name (the fold's own pattern, progress_fold.CLOSES; commas split several, backticks go)."""
    ids = []
    for raw in (text or "").splitlines():
        found = progress_fold.CLOSES.match(raw)
        if found:
            ids += [part.strip().strip("`") for part in found.group(2).split(",") if part.strip().strip("`")]
    return ids


def merge_closes(repo, rows, sources=None):
    """{id: {sha, time}} of the ideas the merges in `rows` (section_rows, newest first) close with a 'Closes: ID' line. The note is read
    from the merge's branch tip (SHA^2:docs/progress/NAME.md, every note the merge adds or changes); a merge that deletes its note into
    PROGRESS.md (SHIP_FOLD) is read from the lines it adds there under the note's heading (fold_lines). Read once for each merge sha; when
    git fails, nothing new is kept (a failure is not a merge that closes nothing), the ids read before are given and Sources names it."""
    todo = [row for row in rows if (repo, row["sha"]) not in _CLOSES]
    if len(_CLOSES) > 20000:
        _CLOSES.clear()
    specs = {row["sha"]: ["%s^2:%s" % (row["sha"], path) for status, path in row["files"] if NOTE_PATH.match(path) and not status.startswith("D")]
             for row in todo}
    texts = read_specs(repo, [spec for each in specs.values() for spec in each])
    failed = "the notes could not be read" if texts is None else None
    texts = texts or {}
    folded = [row for row in todo if not specs[row["sha"]] and any(path == "PROGRESS.md" for _status, path in row["files"])
              and sections.slug_of(row["subject"])]
    diffs = {}
    if folded:  # one git log for every fold, not a diff each: the merges' PROGRESS.md changes since the oldest
        text, error = git_checked(repo, "log", "--first-parent", "--merges", "--diff-merges=first-parent", "-p", "-U0", "--format=%x1e%H",
                                   "--since=@%d" % (min(row["time"] for row in folded) - 1), rows[0]["sha"], "--", "PROGRESS.md")
        if error:
            failed = failed or "the folded notes could not be read (%s)" % error[:120]
        for block in (text or "").split("\x1e"):
            head, _sep, body = block.partition("\n")
            diffs[head.strip()] = body
    if failed:
        if sources is not None:
            sources.bad("closes", "the ideas each merge closes", failed)
        todo = []
    for row in todo:
        found = []
        for spec in specs[row["sha"]]:
            found += closes_ids(texts.get(spec))
        if row in folded:
            found += closes_ids(fold_lines_in(diffs.get(row["sha"], ""), sections.slug_of(row["subject"])))
        _CLOSES[(repo, row["sha"])] = found
    out = {}
    for row in rows:
        for ident in _CLOSES.get((repo, row["sha"])) or []:
            out.setdefault(ident, {"sha": row["sha"], "time": row["time"]})
    return out


# ---- the section notes: what is broken, what is approved and which ideas wait (mission-section-ideas) -------------------------------
NOTES_SHOWN = 10         # the rows one list carries; the rest are counted in its total
TITLE_LIMIT = 80         # a row's title: the first clause, cut at a word boundary to at most this
LABEL_WORDS = 6          # a bold opening that ends with ':' and has fewer words is a label: the first clause after it is added
CLAUSE_WORDS = 4         # a first clause of fewer words runs on to the next ':' or ';' ("Earth: A crash ...", "CC: Tweaked ...")
ISSUES_DIR = "docs/known-issues/"
IDEAS_FILE = "docs/approved-ideas.md"
ANSWERED_FILE = "docs/history/running-decisions-answered.md"
BACKLOG_FILE = "docs/debug-tools-backlog.md"
APPROVED_HEADINGS = {"## Build it": "planned", "## Waiting on the owner": "planned", "## Later": "ideas"}  # matched exactly
BACKLOG_HEADINGS = ("## Next (the selector's order)", "## The rest, by size and risk")
RUNNING_NAME = re.compile(r"^running-(\d{4})([a-z]+)\.json$")   # running-1204b.json; a draft or a versioned copy is never read
SECTION_TAG = re.compile(r"\(section:\s*([\w -]+?)\s*\)\s*\.?\s*$")
ROW_ID = re.compile(r"^\(([\w-]+)\)\s*")
STRUCK = re.compile(r"\*\*(?:Built|Done|Closed)\b")
_NOTES = {}              # (repo, sha, map stamp, running name and stamp) -> the answer of collect_section_notes


def _clause(text):
    """Text up to its first ':' or ';' that is outside brackets and has CLAUSE_WORDS words or more before it (a shorter opening such as
    'Earth' or 'CC' runs on to the next one), else the whole text."""
    depth = 0
    for index, char in enumerate(text):
        if char in "([":
            depth += 1
        elif char in ")]":
            depth = max(0, depth - 1)
        elif char in ":;" and depth == 0 and (index + 1 == len(text) or text[index + 1].isspace()):
            if len(text[:index].split()) >= CLAUSE_WORDS:
                return text[:index]
    return text


def first_clause(text, known_slugs=()):
    """A row title from free text, at most TITLE_LIMIT characters: a leading '(id, ...)' goes; a bold opening ('**Title** ...') is the
    title, or, when it is a short label ('**Hazards:**'), the label and the first clause after it; else the first clause (_clause). It is
    made plain by sections.title_plain and cut at a word boundary with an ellipsis, a bracket left open by the cut taken off."""
    text = re.sub(r"<[^>]+>", "", str(text or "")).replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&").strip()
    text = re.sub(r"^\([^()]*\)\s*", "", text)
    bold = re.match(r"^\*\*(.+?)\*\*", text)
    if bold:
        head, rest = bold.group(1).strip().rstrip(" :."), text[bold.end():].lstrip(" :.")
        rest = re.sub(r"\*\*|~~", "", rest).strip()
        label = bold.group(1).rstrip().endswith(":") or text[bold.end():].lstrip().startswith(":")
        short = len(head.split()) < (LABEL_WORDS if label else CLAUSE_WORDS)
        clause = "%s: %s" % (head, _clause(rest)) if short and rest else head
    else:
        clause = _clause(re.sub(r"\*\*|~~", "", text))
    full = sections.title_plain(clause, known_slugs)[1].rstrip(" .")
    if len(full) > TITLE_LIMIT:
        cut = full[:TITLE_LIMIT - 1]
        space = cut.rfind(" ")
        if space >= TITLE_LIMIT // 2:
            cut = cut[:space]
        full = cut.rstrip(" ,;:-(.") + "…"
    if full.count("(") > full.count(")"):
        full = full[:full.rfind("(")].rstrip(" ,;:-.") + ("…" if full.endswith("…") else "")
    return full


def bullet_title(text, known_slugs=()):
    """A bullet's title (first_clause)."""
    return first_clause(text, known_slugs)


def bullets(lines):
    """The '- ' bullets of a list as whole texts: an indented line runs on the bullet above it. Yields (heading path, text) where the
    heading path is the ('## ', '### ') headings above it."""
    top, sub, current = None, None, None
    for raw in lines:
        if raw.startswith("## ") or raw.startswith("# "):
            if current:
                yield (top, sub), current
            current = None
            top, sub = (raw.rstrip() if raw.startswith("## ") else None), None
            continue
        if raw.startswith("### "):
            if current:
                yield (top, sub), current
            current, sub = None, raw[4:].strip()
            continue
        if raw.startswith("- "):
            if current:
                yield (top, sub), current
            current = raw[2:].strip()
        elif current is not None and raw.startswith((" ", "\t")) and raw.strip():
            current += " " + raw.strip()
        elif current is not None and not raw.strip():
            yield (top, sub), current
            current = None
    if current:
        yield (top, sub), current


def is_struck(text):
    """A bullet that is done: struck through at its start, or marked Built, Done or Closed."""
    return re.sub(r"^\([^()]*\)\s*", "", text.strip()).startswith("~~") or bool(STRUCK.search(text))


def tagged_section(smap, text):
    """The section a '(section: ID)' tag at a text's end names (an id, alias or retired id), or None."""
    match = SECTION_TAG.search(text)
    return smap.words.get(sections.norm(match.group(1))) if match else None


def note_row(smap, text, source, kind, ref=None, heading=None, exact=None, fallback=None, known_slugs=(), title=None):
    """One row: {title, text, source, ref, kind, section, how}. A '(section: ID)' tag or `exact` places it exactly; else the heading when the
    map lists it; else a guess from its words (the fallback when they name nothing)."""
    plain = re.sub(r"<[^>]+>", "", text)
    sid, how = tagged_section(smap, plain), "exact"
    if sid is None and exact:
        sid = exact
    if sid is None and heading:
        sid, how = sections.classify_heading(heading, smap)
        if how != "exact":
            sid = None
    if sid is None:
        sid, how = sections.classify_text(plain, (), smap)[0], "guessed"
        sid = sid or fallback
    return {"title": title or bullet_title(plain, known_slugs), "text": plain[:600], "source": source, "ref": ref, "kind": kind,
            "section": sid, "how": how}


def fixed_areas(layout):
    """The headings under 'Fixed since' in _layout.md's text: the areas whose files are kept records of a fix, not open problems."""
    fixed, under = set(), False
    for raw in layout.splitlines():
        match = re.match(r"^(#{2,3}) (.+)$", raw)
        if match:
            if match.group(1) == "##":
                under = match.group(2).strip().startswith("Fixed since")
            if under:
                fixed.add(match.group(2).strip())
    return fixed


def issue_rows(smap, layout, files, known_slugs=()):
    """The open known issues as rows, and the any-area ones apart: (rows, any_area rows). `files` are (name, text) of docs/known-issues/;
    a file whose area is a heading under 'Fixed since' in `layout` (_layout.md's text) is a kept record and left out."""
    fixed = fixed_areas(layout)
    rows, any_area = [], []
    for name, text in files:
        head, _sep, body = text.replace("\r\n", "\n").partition("\n")
        if not head.startswith("area: ") or not body.strip():
            continue
        area = head[len("area: "):].strip()
        if area in fixed:
            continue
        body = " ".join(body.split())
        sid, how = sections.classify_issue(area, body, (), smap)
        row = {"title": first_clause(body, known_slugs), "text": body[:600], "source": "known issue", "ref": name, "kind": "broken",
               "section": sid if sid in smap.by_id else None, "how": how, "area": area}
        if sections.is_any_area(area, smap):
            any_area.append(row)
        if row["section"]:
            rows.append(row)
    return rows, any_area


def approved_rows(smap, text, known_slugs=()):
    """The rows of docs/approved-ideas.md and the headings it holds that are none of the three it knows: (rows, stray headings). '## Build
    it' and '## Waiting on the owner' are approved, '## Later' is ideas, matched exactly; a line under any other heading is an idea placed
    by a guess. Struck and Built lines are left out."""
    rows, stray = [], []
    for (top, sub), body in bullets(text.splitlines()):
        if top is None or is_struck(body):
            continue
        kind = APPROVED_HEADINGS.get(top)
        if kind is None and top not in stray:
            stray.append(top)
        found = ROW_ID.match(body)
        row = note_row(smap, body, "approved ideas", kind or "ideas", found.group(1) if found else None,
                       sub if kind else None, known_slugs=known_slugs)
        rows.append(row)
    return rows, [heading[3:] for heading in stray]


def answered_rows(smap, text, landed_text, known_ids, known_slugs=()):
    """The Build-it answers of the Running page's archive not built yet: a row with an id ('- `ID` ...: **Build it** ...') that no note,
    PROGRESS.md entry or approved-ideas line names (`landed_text`, `known_ids`), whose id less its 'n1204e-idea-' is no landed slug, and
    whose answer names no landed slug ('being built now (mission-phone-key)'). A landed slug that only ends with that rest
    ('overnight' and mission-overnight) may be it: the row stays, its title saying it may already be built."""
    rows = []
    landed = set(re.findall(r"\(\d{4}-\d{2}-\d{2}, ([\w.-]+)\)", landed_text))   # the slugs of the notes' headings: '(2026-12-04, mission-gzip)'
    for raw in text.splitlines():
        match = re.match(r"^- `([\w-]+)` (.*?):\s*\*\*Build it[^*]*\*\*(.*)$", raw)
        if not match or "-da-" in match.group(1) or match.group(1) in known_ids or match.group(1) in landed_text:
            continue
        rid, answer = match.group(1), match.group(3)
        tail = re.sub(r"^n\d{4}[a-z]*-(?:idea-|i-)?", "", rid)   # n1204e-idea-mission-gzip -> mission-gzip
        if tail in landed or set(re.findall(r"[a-z0-9][\w.]*(?:-[\w.]+)+", answer)) & landed:
            continue   # it landed under that slug, or the answer names the slug it was built in (mission-phone-key)
        near = "-" in tail or len(tail) >= 5   # a short one-word rest ('ui') would match too much
        maybe = sorted(slug for slug in landed if near and slug.endswith("-" + tail))
        title = first_clause(match.group(2), known_slugs)
        if maybe:
            mark = " (may already be built)"
            if len(title) + len(mark) > TITLE_LIMIT:
                cut = title.rstrip("…")[:TITLE_LIMIT - len(mark) - 1]
                title = cut[:cut.rfind(" ")].rstrip(" ,;:-(.") + "…" if " " in cut else cut + "…"
            title += mark
        row = note_row(smap, match.group(2), "answered on the Running page", "planned", rid, known_slugs=known_slugs, title=title)
        if maybe:
            row["maybe_built"] = maybe[:3]
        rows.append(row)
    return rows


def running_rows(smap, data, known_slugs=()):
    """The open rows of the Running page's file, decided-alone rows ('-da-') left out; a row's own `section` field places it exactly."""
    rows = []
    for group in (data or {}).get("sections") or []:
        for item in (group or {}).get("items") or []:
            rid = str(item.get("id") or "")
            if not rid or "-da-" in rid:
                continue
            sid = item.get("section")
            sid = smap.words.get(sections.norm(sid)) if isinstance(sid, str) else None
            text = "%s. %s" % (item.get("t") or "", item.get("have") or "")
            rows.append(note_row(smap, text, "the Running page", "ideas", rid, exact=sid, known_slugs=known_slugs,
                                 title=first_clause(item.get("t") or rid, known_slugs)))
    return rows


def progress_rows(smap, text, known_slugs=()):
    """The bullets of PROGRESS.md's 'Ideas for the owner' as idea rows."""
    start = text.find("\n## Ideas for the owner")
    if start < 0:
        return []
    end = text.find("\n## ", start + 5)
    lines = text[start + 1:end if end > 0 else len(text)].splitlines()[1:]
    return [note_row(smap, body, "ideas for the owner", "ideas", (ROW_ID.match(body) or [None, None])[1], known_slugs=known_slugs)
            for _head, body in bullets(lines) if not is_struck(body)]


def backlog_rows(smap, text, known_slugs=()):
    """The debug-tools backlog's 'Next' and 'The rest' bullets as idea rows; one its words place nowhere goes to the section of debug tools."""
    debug, _how = sections.classify_heading("Debug tools", smap)
    rows = []
    for (top, _sub), body in bullets(text.splitlines()):
        if top in BACKLOG_HEADINGS and not is_struck(body):
            found = ROW_ID.match(body) or re.match(r"^([a-z]\d{4}[\w-]+)", body)
            rows.append(note_row(smap, body, "the debug-tools backlog", "ideas", found.group(1) if found else None, fallback=debug,
                                 known_slugs=known_slugs))
    return rows


def handoff_next(text, known_slugs=()):
    """The bullets of HANDOFF.md's '**The Next list:**' (up to the first blank line or heading) as {title, text}."""
    lines = text.splitlines()
    for index, raw in enumerate(lines):
        if raw.strip().startswith("**The Next list"):
            found = []
            for row in lines[index + 1:]:
                if row.startswith("- "):
                    found.append(row[2:].strip())
                elif found and row.startswith((" ", "\t")) and row.strip():
                    found[-1] += " " + row.strip()
                elif not row.strip() or row.startswith("#"):
                    break
            return [{"title": bullet_title(body, known_slugs), "text": re.sub(r"\*\*", "", body)[:600]} for body in found]
    return []


def read_blobs(repo, sha, paths):
    """{path: text} of the files at commit `sha`, read with one `git cat-file --batch`; a path git does not have is left out. None when git
    cannot be run."""
    found = read_specs(repo, ["%s:%s" % (sha, path) for path in paths]) if paths else {}
    if found is None:
        return None
    return {path: found["%s:%s" % (sha, path)] for path in paths if "%s:%s" % (sha, path) in found}


def read_specs(repo, specs):
    """{spec: text} of the objects named by `specs` ('REV:path', 'MERGE^2:path'), read with one `git cat-file --batch`; one git does not
    have is left out. None when git cannot be run."""
    if not specs:
        return {}
    try:
        run = subprocess.run(["git", "--no-optional-locks", "-C", repo, "cat-file", "--batch"], capture_output=True, timeout=30,
                             input="".join("%s\n" % spec for spec in specs).encode("utf-8"))
    except (OSError, subprocess.SubprocessError):
        return None
    if run.returncode != 0:
        return None
    data, pos, out = run.stdout, 0, {}
    for spec in specs:
        end = data.find(b"\n", pos)
        if end < 0:
            break
        head = data[pos:end].decode("utf-8", "replace").split()
        pos = end + 1
        if len(head) != 3 or not head[2].isdigit():
            continue  # "<name> missing"
        size = int(head[2])
        out[spec] = data[pos:pos + size].decode("utf-8", "replace")
        pos += size + 1
    return out


def newest_running(audit):
    """The Running page's file: the highest well-formed name running-MMDD<letters>.json in the audit folder (a later letter, then a longer
    one, wins: 1204z before 1204aa), never the newest by time, so a draft or a versioned copy saved later is not read. None when there is none."""
    try:
        names = os.listdir(audit)
    except (OSError, TypeError):
        return None
    found = [(match.group(1), len(match.group(2)), match.group(2), name) for name in names for match in [RUNNING_NAME.match(name)] if match]
    return os.path.join(audit, max(found)[3]) if found else None


def note_key(row):
    """A note row's stable key: its own id, else a short hash of its title (a line number would move it). The written summaries cite a
    row by it (summaries.row_id) and the page finds a cited row by it again (server.summary_view)."""
    ref = str(row.get("ref") or "")
    if re.fullmatch(r"[A-Za-z0-9][\w.-]{1,60}", ref) and not re.fullmatch(r"L\d+", ref):
        return ref
    return hashlib.sha1(json.dumps(row.get("title"), sort_keys=True, default=str, separators=(",", ":")).encode("utf-8")).hexdigest()[:8]


def note_group(rows, tracked=True):
    """One group of a section's notes: {tracked, exact, guessed, total, rows, keys}, the exact rows first and NOTES_SHOWN kept; `keys`
    holds every row's note_key, the unshown too, so a summary that cites a problem can tell it was fixed (gone) from merely not shown."""
    rows = sorted(rows, key=lambda row: row["how"] != "exact")
    exact = sum(1 for row in rows if row["how"] == "exact")
    return {"tracked": tracked, "exact": exact, "guessed": len(rows) - exact, "total": len(rows),
            "rows": [{key: row.get(key) for key in ("title", "text", "source", "ref", "how", "built_at") if key != "built_at" or key in row}
                     for row in rows[:NOTES_SHOWN]],
            "keys": [note_key(row) for row in rows]}


def collect_section_notes(repo, sha, smap, stamp=None, running=None, known_slugs=(), sources=None, closed=None):
    """What each section has open, read from the docs at commit `sha` (origin/main) and the Running page's file `running` (newest_running):
    {ok, error, by_id: {sid: {broken, planned, ideas}}, any_area: {total, rows}, next: {total, rows}, stray_headings, read: [names]}.
    `broken` is None when the known issues could not be read; it is {tracked: False ...} for a section the map gives no known-issue area,
    whose rows are only those placed there by a guess. `planned` (approved ideas, Build-it answers not built, HANDOFF.md's Next list) and
    `ideas` (Later ideas, the Running page's open rows, PROGRESS.md's ideas, the debug-tools backlog) are None when none of their sources
    could be read. `closed` ({id: {time}}, merge_closes): an approved idea or Build-it answer whose id is in it moves from `planned` to
    `built` (rows with `built_at`), in each section's entry. Cached for each sha, map, Running file and set of closed ids."""
    rstamp = (running, mtime_of(running)) if running else None
    key = (repo, sha, stamp, rstamp, tuple(sorted((ident, item["time"]) for ident, item in (closed or {}).items())))
    if key not in _NOTES:
        if len(_NOTES) > 8:
            _NOTES.clear()
        _NOTES[key] = _section_notes(repo, sha, smap, running, known_slugs, closed)
    found = _NOTES[key]
    if sources is not None:
        label = "the problems and ideas of each section"
        if not found["ok"]:
            sources.bad("section_notes", label, found["error"])
        else:
            detail = "%d open problems, %d approved ideas and %d ideas read" % (found["counts"]["broken"], found["counts"]["planned"], found["counts"]["ideas"])
            for heading in found["stray_headings"]:
                detail += '; the approved ideas have a heading it does not know ("%s"), so its lines count as guessed ideas' % heading
            sources.good("section_notes", label, mtime_of(running) if running else None, detail)
    return found


def _section_notes(repo, sha, smap, running, known_slugs, closed=None):
    empty = {"ok": False, "by_id": {}, "any_area": {"total": 0, "rows": []}, "next": {"total": 0, "rows": []}, "stray_headings": [],
             "read": [], "counts": {"broken": 0, "planned": 0, "ideas": 0, "built": 0}}
    if not sha:
        return dict(empty, error="origin/main could not be read")
    listing, error = git_checked(repo, "ls-tree", "--name-only", sha, ISSUES_DIR, "docs/progress/")
    if error:
        return dict(empty, error="the docs could not be listed (%s)" % error[:160])
    names = [path for path in listing.splitlines() if path.endswith(".md")]
    issues = [path for path in names if path.startswith(ISSUES_DIR) and not os.path.basename(path).startswith(("_", "."))]
    notes = [path for path in names if path.startswith("docs/progress/")]
    layout = ISSUES_DIR + "_layout.md"
    texts = read_blobs(repo, sha, issues + notes + [layout, IDEAS_FILE, ANSWERED_FILE, BACKLOG_FILE, "PROGRESS.md", "HANDOFF.md"])
    if texts is None:
        return dict(empty, error="git could not read the docs")
    rows, read = [], []
    any_area = []
    if layout in texts:
        found, any_area = issue_rows(smap, texts[layout], [(os.path.basename(path)[:-3], texts[path]) for path in issues if path in texts], known_slugs)
        rows += found
        read.append("known issues")
    stray = []
    if IDEAS_FILE in texts:
        found, stray = approved_rows(smap, texts[IDEAS_FILE], known_slugs)
        rows += found
        read.append("approved ideas")
    if ANSWERED_FILE in texts:
        landed = "\n".join(texts[path] for path in notes if path in texts) + texts.get("PROGRESS.md", "")
        rows += answered_rows(smap, texts[ANSWERED_FILE], landed, texts.get(IDEAS_FILE, ""), known_slugs)
        read.append("answered rows")
    nexts = handoff_next(texts.get("HANDOFF.md", ""), known_slugs)
    if "HANDOFF.md" in texts:
        for item in nexts:
            sid = sections.classify_text(item["text"], (), smap)[0]
            if sid:
                rows.append({"title": item["title"], "text": item["text"], "source": "the handoff's Next list", "ref": None, "kind": "planned",
                             "section": sid, "how": "guessed"})
        read.append("handoff")
    if running:
        try:
            with open(running, encoding="utf-8") as handle:
                rows += running_rows(smap, json.load(handle), known_slugs)
            read.append("running page")
        except (OSError, ValueError):
            pass
    if "\n## Ideas for the owner" in texts.get("PROGRESS.md", ""):
        rows += progress_rows(smap, texts["PROGRESS.md"], known_slugs)
        read.append("progress ideas")
    if BACKLOG_FILE in texts:
        rows += backlog_rows(smap, texts[BACKLOG_FILE], known_slugs)
        read.append("debug-tools backlog")
    seen, kept = set(), []
    for row in rows:  # one id once in a kind: the first source read wins (approved ideas before the archive and the Running page)
        mark = (row["kind"], row["ref"]) if row.get("ref") else None
        if mark and mark in seen:
            continue
        seen.add(mark)
        if row["kind"] == "planned" and row.get("ref") in (closed or {}):  # a landed note says 'Closes: ID': built, no longer planned
            row = dict(row, kind="built", built_at=iso(closed[row["ref"]]["time"]))
        kept.append(row)
    has = {"broken": "known issues" in read,
           "planned": bool({"approved ideas", "answered rows", "handoff"} & set(read)),
           "ideas": bool({"approved ideas", "running page", "progress ideas", "debug-tools backlog"} & set(read))}
    has["built"] = has["planned"]
    by_id = {}
    for sid in smap.order:
        mine = [row for row in kept if row["section"] == sid]
        entry = {}
        for kind in ("broken", "planned", "ideas", "built"):
            if not has[kind]:
                entry[kind] = None
                continue
            tracked = kind != "broken" or bool(smap.by_id[sid].get("known_issue_areas"))
            entry[kind] = note_group([row for row in mine if row["kind"] == kind], tracked)
        by_id[sid] = entry
    counts = {kind: sum(1 for row in kept if row["kind"] == kind) for kind in ("broken", "planned", "ideas", "built")}
    return {"ok": True, "error": None, "by_id": by_id, "stray_headings": stray, "read": read, "counts": counts,
            "any_area": {"total": len(any_area), "rows": [{"title": row["title"], "area": row["area"], "section": row["section"], "ref": row["ref"]}
                                                          for row in any_area[:NOTES_SHOWN]]},
            "next": {"total": len(nexts), "rows": [{"title": item["title"]} for item in nexts[:NOTES_SHOWN]]}}


def collect_timeline(repo, projects, now, hours, cards, inbox=None, joblog=None, history=None, sources=None):
    """The timeline events of the window from the agent cards and the files and commands around them (read only)."""
    cutoff = now - hours * 3600
    common = common_dir(repo)
    base = os.path.dirname(common) if common.endswith(".git") else repo
    merges = main_history(repo, sources) if history is None else history
    landed = landed_slugs(merges) | landed_commits(repo, cards)
    merges = [merge for merge in merges if (parse_time(merge["time"]) or 0) >= cutoff]
    handoffs = recent(glob.glob(os.path.join(base, ".claude", "handoffs", "*.md")), now, hours)
    runs = os.path.join(common, "void-reclaimer-runs.jsonl") if common else None
    run_lines = lines_since(runs, cutoff, json_stamp)  # the run log (tools/run_log.py): full CIs and verifies come from it
    parts = [agent_events(cards, landed), workflow_events(cards), merge_events(merges),
             handoff_events([(os.path.basename(path), mtime) for path, mtime in handoffs]),
             ci_events(run_lines), verify_events(run_lines),
             heavy_events(lines_since(jobs_path() if joblog is None else joblog, cutoff, jobs_stamp)),
             inbox_events(lines_since(inbox if inbox is not None else os.path.join(common, INBOX_NAME) if common else None, cutoff, json_stamp))]
    return build_timeline(parts, cutoff)


def collect_pipeline(repo, audit, sources=None):
    sources = sources if sources is not None else Sources()
    with concurrent.futures.ThreadPoolExecutor(max_workers=5) as pool:
        merges = pool.submit(git, repo, "log", "origin/main", "--first-parent", "-15", "--format=%h%x09%cI%x09%s")
        worktrees = pool.submit(collect_worktrees, repo)
        due = pool.submit(run_command_checked, [sys.executable, "-B", os.path.join(repo, "tools", "ci_due.py"), "--status"], repo)
        plans = pool.submit(collect_plans, repo, audit, sources)
        ci = pool.submit(collect_last_ci, repo)
        due_text, due_error = due.result()
        if due_error:
            sources.bad("ci_due", "the full-check schedule", due_error)
        else:
            sources.good("ci_due", "the full-check schedule", None, "asked just now")
        return {"merges": parse_merges(merges.result()), "worktrees": worktrees.result(), "ci_due": due_text.strip(),
                "last_ci": ci.result(), "plans": plans.result(), "handoffs": collect_handoffs(repo, sources=sources)}


def collect_queue(repo, sources=None):
    text, error = run_command_checked(["bash", os.path.join(repo, "tools", "heavy.sh"), "--queue"], repo)
    if sources is not None:
        label = "the big-job queue"
        if error:
            sources.bad("heavy_queue", label, error)
        else:
            sources.good("heavy_queue", label, None, "asked just now")
    return parse_queue(text)


def transcripts_source(sources, projects, agents, sessions):
    """The agents' records: missing folder fails; an unreadable file shows on its own card, so it is only counted here."""
    label = "the agents' records"
    projects = as_dirs(projects)[0]  # the base folder: a worktree's folder is only read when it is there
    if not os.path.isdir(projects):
        sources.bad("transcripts", label, "the folder of records is missing")
        return
    stamps = [parse_time(item.get("last_activity")) for item in list(agents) + list(sessions)]
    stamps = [t for t in stamps if t is not None]
    odd = sum(1 for card in agents if card.get("state") == "unreadable")
    sources.good("transcripts", label, max(stamps) if stamps else mtime_of(projects),
                 "%d agents and %d sessions read%s" % (len(agents), len(sessions), ", %d could not be read" % odd if odd else ""))


def snapshot(now=None, hours=24.0, projects=None, repo=ROOT, audit=AUDIT, inbox=None, joblog=None, thresholds=THRESHOLDS_FILE):
    now = time.time() if now is None else now
    sources = Sources()  # one recorder for this snapshot: each part says what it read and how old it was
    prices = read_prices(sources)  # once per snapshot: the cards' cost and the page's note both use it
    projects = project_dirs(repo) if projects is None else as_dirs(projects)  # the base folder and each worktree's own folder
    limits, limits_errors = load_limits(thresholds, sources)
    with concurrent.futures.ThreadPoolExecutor(max_workers=3) as pool:
        pipeline = pool.submit(collect_pipeline, repo, audit, sources)
        queue = pool.submit(collect_queue, repo, sources)
        trees = pool.submit(git_checked, repo, "worktree", "list", "--porcelain")
        history = pool.submit(main_history, repo, sources)
        agents = collect_agents(projects, now, hours, prices)
        sessions = collect_sessions(projects, now, hours)
        main_cost = collect_main_cost(projects, now, hours, prices)
        transcripts_source(sources, projects, agents, sessions)
        merges = history.result()
        tree_text, tree_error = trees.result()
        if tree_error:
            sources.bad("worktrees", "the list of work folders", tree_error)
        else:
            sources.good("worktrees", "the list of work folders", None, "%d folders" % len(parse_worktrees(tree_text)))
        trees_found = parse_worktrees(tree_text)
        collect_checkout(trees_found[0]["path"] if trees_found else repo, sources, now, limits)  # git lists the main checkout first
        fill_waits(agents, queue.result())
        fill_branches(agents, {os.path.basename(entry["path"]): entry["branch"] for entry in parse_worktrees(tree_text)},
                      landed_slugs(merges))
        common = common_dir(repo)
        sources.file("run_log", "the log of checks and runs", os.path.join(common, "void-reclaimer-runs.jsonl") if common else None)
        sources.file("jobs_log", "the log of big jobs", jobs_path() if joblog is None else joblog)
        sources.file("inbox", "the posts from the other machine", inbox if inbox is not None else os.path.join(common, INBOX_NAME) if common else None)
        timeline = collect_timeline(repo, projects, now, hours, agents, inbox, joblog, merges)
        pipe = pipeline.result()
        try:
            pipe["green"] = collect_last_green(repo, sources, inbox)
            collect_merge_evidence(repo, pipe["merges"], pipe["green"])
            restage_ci(repo, pipe["plans"], pipe["green"])
        except (OSError, ValueError, KeyError, subprocess.SubprocessError) as error:
            pipe["green"] = None
            sources.bad("last_full_ci", "the last full test run", "it could not be worked out (%s)" % (str(error) or type(error).__name__)[:100])
        snap = {"generated": iso(now), "hours": hours, "agents": agents, "sessions": sessions,
                "pipeline": pipe, "queue": queue.result(), "timeline": timeline, "sources": sources.as_dict()}
        snap["glance"] = glance.glance(snap, parse_time, merges, limits, limits_errors)
        snap["live_work"] = glance.live_work(snap["pipeline"]["worktrees"], agents, snap["glance"]["lanes"],
                                             glance.plan_titles(snap["pipeline"]), now, limits)
        snap["glance"]["cost_note"] = cost.note(prices)
        snap["glance"]["spend"] = cost.spend(collect_agent_cost(projects, now, hours, prices, agents), main_cost, hours)
        cost.sweep()  # the cost reads' caches keep only the files this snapshot asked for (a server up for days would grow without it)
        snap["sections"] = collect_sections(repo, pipe, snap["live_work"], now, sources, audit=audit, limits=limits)
        summaries_source(os.path.join(common, SUMMARIES_NAME) if common else None, sources,
                         {sid: entry.get("label") for sid, entry in (snap["sections"].get("by_id") or {}).items()})
        snap["sources"] = sources.as_dict()  # again: the sections' source was recorded after the first copy
        snap["glance"].update(glance.section_view(snap["sections"]))
        return snap


# ---- text table ---------------------------------------------------------------------------------------------------------------

def span(seconds):
    if seconds is None:
        return "?"
    if seconds < 90:
        return "%ds" % seconds
    if seconds < 5400:
        return "%dm" % (seconds // 60)
    return "%.1fh" % (seconds / 3600)


def tokens(count):
    return "?" if count is None else ("%dk" % (count // 1000) if count >= 1000 else str(count))


def render(snap):
    out = ["Mission Control, %s, last %gh" % (snap["generated"], snap["hours"]), ""]
    out.append("AGENTS (%d)" % len(snap["agents"]))
    for card in snap["agents"]:
        result = card["result"] or {}
        tail = ""
        if card["state"] == "finished" and result:
            # Only an agent that merges says merged or not: a check or a probe never merges (it read "not merged" on the page).
            merged = " merged=%s %s" % (result.get("merged"), result.get("mergeHash") or "") if glance.is_shipper(card) else ""
            tail = merged + (" problem: " + result["first_problem"][:60] if result.get("first_problem") else "")
        elif card["state"] in ("failed", "unreadable"):
            tail = " " + (card["error"] or "")
        out.append("  %-8s %-34s %-24s idle %-5s ctx %-5s out %s%s%s%s" % (
            card["state"], card["label"][:34], (card["model"] or "?")[:24], span(card["idle_s"]), tokens(card["context_tokens"]),
            tokens(card["output_tokens"]), "+" if card["output_partial"] else "", " " + ("reading, no worktree" if card.get("reader") else card["worktree"] or ""), tail))
        if card["state"] == "started" and card["last_tool"]:
            out.append("           %s: %s" % (card["last_tool"], card["last_tool_arg"]))
    out += ["", "SESSIONS (%d)" % len(snap["sessions"])]
    for line in snap["sessions"]:
        out.append("  %s  %-24s ctx %-5s idle %s" % (line["id"][:8], (line["model"] or "?")[:24], tokens(line["context_tokens"]), span(line["idle_s"])))
    pipe = snap["pipeline"]
    out += ["", "PIPELINE", "  " + (pipe["ci_due"] or "ci_due: no answer")]
    if pipe["last_ci"]:
        out.append("  last CI: %(time)s %(sha)s %(result)s in %(seconds)ss" % pipe["last_ci"])
    green = pipe.get("green")
    if green:
        out.append("  %s; %d merge%s waiting for the next one%s" % (
            green["text"], green["waiting"]["count"], "" if green["waiting"]["count"] == 1 else "s",
            "; " + green["last_red_text"] if green.get("last_red_text") else ""))
    for plan in pipe["plans"]:
        out.append("  plan %s: %d/%d" % (plan["name"], plan["landed"], plan["total"]))
    for tree in pipe["worktrees"]:
        out.append("  worktree %s: %s, %s ahead, %s dirty" % (os.path.basename(tree["path"]), tree["branch"], tree["ahead"], tree["dirty_files"]))
    for merge in pipe["merges"][:15]:
        out.append("  %s %s %s" % (merge["sha"], merge["time"][:16], merge["subject"][:90]))
    broken = [(name, item) for name, item in sorted((snap.get("sources") or {}).items()) if not item.get("ok")]
    if broken:
        out += ["", "SOURCES THAT COULD NOT BE READ (%d)" % len(broken)]
        out += ["  %s: %s" % (item.get("label") or name, item.get("error")) for name, item in broken]
    events = snap.get("timeline") or []
    out += ["", "TIMELINE (%d events, newest first, the first 12)" % len(events)]
    for item in events[:12]:
        out.append("  %s %-16s %s%s" % (item["time"][5:16], item["kind"], item["text"][:100], " [%s]" % item["machine"] if item.get("machine") else ""))
    queue = snap["queue"]
    out += ["", "QUEUE"]
    if queue["holder"]:
        holder = queue["holder"]
        out.append("  holder pid %s for %s: %s" % (holder["pid"], holder["held_for"], (holder["command"] or "")[:80]))
    else:
        out.append("  lock free" if queue["free"] else "  lock state unknown")
    for waiter in queue["waiters"]:
        out.append("  waiting pid %s, asked %s ago: %s" % (waiter["pid"], waiter["asked_ago"], waiter["command"][:80]))
    return "\n".join(out)


OVERNIGHT_EVENTS = 40  # how many events the text report lists (the rest are counted)


def unshipped_where(row):
    """Where a not-shipped agent left its work, in words: a missing commit or branch is said plainly, never printed as None."""
    commit, branch = row.get("commit") or "", row.get("branch") or ""
    if commit and branch:
        return "commit %s on %s" % (commit, branch)
    if commit:
        return "commit %s, no branch named" % commit
    if branch:
        return "work on %s, no commit named" % branch
    return "no commit or branch named"


def render_overnight(report):
    """The overnight report as plain text for a terminal or a morning summary, in the page's order: counts, work not shipped, failed
    agents, problems, events newest first. Every time printed is UTC, as the collector's are, and says so; a --since HH:MM is local time
    and its label says that (mission-r2-nits)."""
    counts = report["counts"]
    out = ["Overnight report, since %s UTC (%s) up to %s UTC; event times below are UTC" % (
        report["since"], report["since_label"], report["generated"])]
    if report["clamped"]:
        out.append("  (the collector read a shorter window than asked: the counts start at its start)")

    def capped(flag):
        return " (at least: the list is capped)" if flag else ""

    def one(text, width=160):
        flat = " ".join(str(text or "").split())
        return flat if len(flat) <= width else flat[:width - 1] + "\u2026"

    out += ["", "COUNTS",
            "  merges %d" % counts["merges"],
            "  agents finished %d, failed %d, handed back with work not shipped %d" % (
                counts["agents_finished"], counts["agents_failed"], counts["agents_unshipped"]),
            "  CI runs %d (green %d, red %d)" % (counts["ci_runs"], counts["ci_green"], counts["ci_red"]),
            "  verify runs %d (failed %d)%s" % (counts["verify_runs"], counts["verify_failed"], capped(report["verify_capped"])),
            "  heavy jobs %d (failed %d)%s" % (counts["heavy_jobs"], counts["heavy_failed"], capped(report["heavy_capped"])),
            "  problems listed by agents %d" % counts["problems"]]
    lists = (("NOT SHIPPED", report["unshipped"], lambda row: "%s: %s" % (row["label"], unshipped_where(row))),
             ("FAILED AGENTS", report["failed"], lambda row: "%s: %s" % (row["label"], one(row["error"]) or "no error given")),
             ("PROBLEMS", report["problems"], lambda row: "%s [%s]: %s" % (row["label"], row["time"][5:16], one(row["text"]))))
    for title, rows, line in lists:
        if rows:
            out += ["", "%s (%d)" % (title, len(rows))] + ["  " + line(row) for row in rows]
    events = report["events"]
    out += ["", "EVENTS (%d, newest first%s)" % (len(events), "" if len(events) <= OVERNIGHT_EVENTS else ", the first %d" % OVERNIGHT_EVENTS)]
    for item in events[:OVERNIGHT_EVENTS]:
        out.append("  %s %-14s %s%s" % (item["time"][5:16], item["kind"], one(item["text"], 100), " [%s]" % item["machine"] if item.get("machine") else ""))
    return "\n".join(out)


def main(argv=None):
    parser = argparse.ArgumentParser(description="One read-only snapshot of the mod's development (Mission Control).")
    parser.add_argument("--hours", type=float, default=24.0, help="only files changed in the last N hours (default 24)")
    parser.add_argument("--json", action="store_true", help="print the snapshot (or, with --overnight, the report) as JSON")
    parser.add_argument("--overnight", action="store_true", help="print the overnight report (what happened since a time) instead of the snapshot")
    parser.add_argument("--since", default=None, metavar="WHEN",
                        help="with --overnight, where the report starts: handoff, 6h, 24h or HH:MM (default the last %g h)" % DEFAULT_OVERNIGHT_HOURS)
    args = parser.parse_args(argv)
    if args.since is not None and not args.overnight:
        parser.error("--since goes with --overnight")
    if args.overnight:
        try:
            resolve_since(args.since, time.time(), args.hours, [])  # a bad value is refused before anything is read
        except ValueError as problem:
            parser.error(str(problem))
    snap = snapshot(hours=args.hours)
    if args.overnight:
        report = overnight_report(snap, args.since)
        print(json.dumps(report, indent=2, ensure_ascii=False) if args.json else render_overnight(report))
        return 0
    print(json.dumps(snap, indent=2, ensure_ascii=False) if args.json else render(snap))
    return 0


if __name__ == "__main__":
    sys.exit(main())
