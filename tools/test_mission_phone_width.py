#!/usr/bin/env python3
"""A phone-width look at Mission Control (n1204l-i-phone-width-look, 2026-12-04): a probe server on a test key serves a snapshot whose every
text field holds a long unbroken string (300+ characters with no space: a word, a path, an address), a headless browser opens the page at
390 px wide, light and dark, opens every fold and every tap-to-expand control in every tab, and the page may not scroll sideways:
`document.documentElement.scrollWidth` equals `window.innerWidth`. A failure names each element that runs off the side (its tag, class,
a piece of its text and its right edge). It drives Chromium's headless shell through tools/mission/look.py; with no shell installed it
skips, and says so.

    python3 tools/test_mission_phone_width.py
"""
import copy
import json
import os
import re
import shutil
import sys
import tempfile
import time
import unittest
from unittest import mock

sys.dont_write_bytecode = True
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "mission"))
sys.path.insert(0, HERE)
import collect  # noqa: E402
import cost  # noqa: E402
import glance  # noqa: E402
import look  # noqa: E402
import nettest  # noqa: E402
import server  # noqa: E402
import test_mission_server as fixtures  # noqa: E402

try:
    SHELL = look.find_shell()
    SKIP_WHY = None
except look.LookError as why:
    SHELL = None
    SKIP_WHY = str(why)
TOKEN = "phone_width_test_key_0123456789"
WIDTH = 390
HEX = re.compile(r"^[0-9a-f]{7,40}$")
TIME = re.compile(r"^\d{4}-\d\d-\d\dT")
# What the page reads as a word of its own, not as text: a state, a kind, an id it looks things up by, a time, a hash.
STRUCTURAL = {"id", "run", "session", "state", "kind", "tone", "how", "tier_tag", "model", "model_hint", "effort", "phase", "source", "time", "started",
              "last_activity", "generated", "sha", "hash", "head", "commit", "mergeHash", "stage", "group", "world", "rev", "tip", "result",
              "key", "ref", "area", "section", "tool", "seed", "last_commit_ts", "as_of"}
# Whole parts the page reads as ids, left as they are.
TREES = {"order", "link_words", "tags", "shared_with"}


class Longer:
    """Gives a text a long unbroken form: the same text always gets the same one (a slug the page looks a lane up by stays one), each form
    carries a marker (Q7Q) so a test can tell which fields reached the page, and the filler is a word, a path or an address in turn."""

    def __init__(self):
        self.made = {}
        self.fields = {}  # marker -> the names of the fields it was put in

    def filler(self, number):
        style = number % 3
        if style == 0:
            return "W" * 320
        # a path and an address break only at their slashes (and an address at its ?): their parts are as long as a word, so a page that
        # lets a line break only where the text says so still runs off the side
        if style == 1:
            return "/home/void/" + "D" * 150 + "/" + "E" * 150 + "/file"
        return "https://example.test/" + "a" * 150 + "/" + "b" * 150 + "?q=" + "c" * 100

    def long(self, text, name):
        if text not in self.made:
            number = len(self.made)
            marker = "Q%dQ" % number
            self.made[text] = marker + "_" + re.sub(r"\s+", "_", text) + "_" + self.filler(number)  # the marker first: a clipped text keeps it
            self.fields[marker] = set()
        self.fields[re.search(r"Q\d+Q", self.made[text]).group(0)].add(name)
        return self.made[text]

    def apply(self, value, name=""):
        if name in TREES:
            return value
        if isinstance(value, dict):
            return {key: self.apply(item, key) for key, item in value.items()}
        if isinstance(value, list):
            return [self.apply(item, name) for item in value]
        if isinstance(value, str) and value and name not in STRUCTURAL and not TIME.match(value) and not HEX.match(value):
            return self.long(value, name)
        return value


def raw_day():
    """A busy day's snapshot as the collector gathers it (before its glance): lanes, agents with costs, errors and results, the plans, the
    folders at work, the heavy lock queue, sources that could not be read, a timeline of every kind, and the sections of the real map."""
    day = copy.deepcopy(fixtures.busy_day_sections())
    day.pop("glance")
    plans = fixtures.plan_day()
    day["pipeline"] = dict(day["pipeline"], plans=copy.deepcopy(plans["pipeline"]["plans"]), worktrees=copy.deepcopy(plans["pipeline"]["worktrees"]),
                           handoffs=[{"file": "2026-12-04-2035-handoff-" + "h" * 40 + ".md", "time": "2026-12-04T02:35:00Z"}],
                           last_ci=dict(day["pipeline"]["last_ci"], result="red", failing=["failing GameTest number one", "another failing test"],
                                        machine="the-second-machine", seed="554867265", seconds=1500))
    day["live_work"] = copy.deepcopy(plans["live_work"])
    return day


def agent_ids(day):
    """Every agent an id the page can ask /api/agent for (the fixtures' ids are their labels, with a colon)."""
    for agent in day["agents"]:
        agent["id"] = "a" + re.sub(r"[^A-Za-z0-9]", "", agent["label"])
    return day


def with_costs(day):
    """A cost on each agent (one priced, one with a model that has no price) and a spend over them, as the collector gives."""
    for number, agent in enumerate(day["agents"]):
        agent["cost"] = {"usd": 0.4 + number, "output": agent["output_tokens"], "max_context": agent["context_tokens"], "turns": 14,
                         "by_family": {"opus": {"usd": 0.4 + number, "output": agent["output_tokens"]}},
                         "unpriced": ["claude-mystery-5-5"] if number % 4 == 1 else []}
    return day


def more_agents(day):
    """The cards the busy day lacks: a failed one with a long error line, one quiet in a wait, a reader with no worktree, one that ended
    with no result, and one whose step was redone."""
    base = day["agents"][1]
    day["agents"] += [
        dict(base, id="afailed", label="build:failed one", slug="failed-one", state="failed", result=None, error="Boom: the run died. " + "e" * 400,
             worktree="reclaimer-w5", branch="failed-branch-name"),
        dict(base, id="areader", label="read:look around", slug="look-around", kind="read", reader=True, worktree=None, branch=None,
             state="finished", read_tree="reclaimer-w4"),
        dict(base, id="aquiet", label="build:quiet one", slug="quiet-one", state="started", idle_s=4000, result=None,
             last_tool="Bash", last_tool_arg="sleep " + "9" * 500),
    ]
    return day


SOURCES = {
    "checkout": {"ok": True, "as_of": None, "error": None, "detail": "level with main", "label": "the main checkout", "behind": 0, "amber": False,
                 "branch": None, "on_main": True},
    "ci_due": {"ok": True, "as_of": "2026-12-04T02:59:00Z", "error": None, "detail": "asked just now", "label": "the full-check schedule"},
    "inbox": {"ok": False, "as_of": None, "error": "the file could not be read: [Errno 13] Permission denied: '/home/void/.git/events.jsonl'",
              "detail": "no posts", "label": "the posts from the other machine"},
    "plan:control-panel-plan-1203/cp-plan-final.json": {"ok": True, "as_of": "2026-12-04T02:00:00Z", "error": None, "detail": "3 changes",
                                                         "label": "the plan, control panel plan"},
}

TIMELINE_KINDS = (("merge", "ok"), ("ci", "bad"), ("heavy", "ok"), ("heavy", "bad"), ("verify", "ok"), ("handoff", "info"), ("inbox", "info"), ("note", "info"))  # the agents' own come from collect.agent_events


def full_day():
    """raw_day with what the page draws that the fixtures leave out."""
    day = with_costs(more_agents(agent_ids(raw_day())))
    day["sources"] = copy.deepcopy(SOURCES)
    day["timeline"] = [{"time": "2026-12-04T02:%02d:00Z" % (50 - number), "ts": collect.parse_time("2026-12-04T02:%02d:00Z" % (50 - number)), "kind": kind,
                        "tone": tone, "text": "An event of kind %s that happened. " % kind + "t" * 100, "machine": "the-other-machine" if number % 2 else None,
                        "hash": "7f7d47fcc" if kind == "merge" else None} for number, (kind, tone) in enumerate(TIMELINE_KINDS)]
    return day


def long_day():
    """full_day with every text made long (Longer), its glance worked out from that, and the spend and sections as the collector adds them.
    Returns (the snapshot, the Longer that made it)."""
    longer = Longer()
    day = longer.apply(full_day())
    snap = {key: value for key, value in day.items() if key not in ("sections", "live_work")}
    # the agents' own events (what the overnight report lists) are made from the long cards, as the collector makes them
    snap["timeline"] = sorted(snap["timeline"] + collect.agent_events(snap["agents"]), key=lambda event: event["ts"], reverse=True)
    snap["glance"] = glance.glance(snap, collect.parse_time)
    snap["live_work"] = day["live_work"]
    sections = day["sections"]
    snap["sections"] = sections
    snap["glance"].update(glance.section_view(sections))
    unpriced = ["claude-" + "mystery" * 45 + "-5-5"]
    family = {"usd": 12.5, "output": 123456}
    totals = {"usd": 30.0, "output": 400000, "max_context": 261884, "turns": 5000, "by_family": {"opus": family}, "unpriced": unpriced}
    snap["glance"]["cost_note"] = longer.long("The cost is an estimate from token counts at list prices, not a bill", "cost_note")
    snap["glance"]["spend"] = {"hours": 24.0, "agents": dict(totals, agents=13), "main": dict(totals, sessions=3),
                               "total": {"usd": 60.0, "output": 800000, "unpriced": unpriced, "priced": False}}
    return snap, longer


# ---- the page, driven ----

OPEN_ALL = """(function () {
  var opened = 0;
  document.querySelectorAll("details").forEach(function (fold) { if (!fold.open) { fold.open = true; opened++; } });
  document.querySelectorAll(".chip.kind.off").forEach(function (chip) { chip.click(); opened++; });
  return opened;
})()"""

SIGNATURE = """(function () {
  return document.querySelectorAll("details[open]").length + "|" + document.body.textContent.length + "|" +
    (/Loading/.test(document.body.innerText) ? "loading" : "");
})()"""

# What runs off the side of a 390 px page: the page's own scroll width, and each element (not one inside a box that scrolls or clips by
# its own rule) whose box reaches past the width or whose text is wider than its box. Of a box inside a box that runs off the side only the
# inner one is named: it is the one that does not give way.
MEASURE = """(function (width) {
  var out = [];
  document.querySelectorAll("details").forEach(function (fold) { fold.open = true; });  // in the same turn: a redraw cannot close one first
  document.querySelectorAll("body *").forEach(function (node) {
    var box = node.getBoundingClientRect();
    if (box.width === 0 && box.height === 0) return;
    var wide = box.right > width + 0.5 || box.left < -0.5;
    var spills = node.scrollWidth > node.clientWidth + 1 && getComputedStyle(node).overflowX === "visible" && node.clientWidth > 0;
    if (!wide && !spills) return;
    for (var up = node.parentElement; up && up !== document.body; up = up.parentElement) {
      if (getComputedStyle(up).overflowX !== "visible") return;
    }
    out.push({node: node, wide: wide, box: box});
  });
  var deepest = out.filter(function (one) { return !out.some(function (other) { return other !== one && one.node.contains(other.node); }); });
  deepest = deepest.map(function (one) {
    var node = one.node;
    return {tag: node.tagName.toLowerCase(), cls: String(node.className || ""), id: node.id || "", right: Math.round(one.box.right),
            why: one.wide ? "its right edge is at " + Math.round(one.box.right) : "its text is " + node.scrollWidth + " wide in a box " + node.clientWidth + " wide",
            text: (node.textContent || "").replace(/\\s+/g, " ").trim().slice(0, 60)};
  });
  var seen = {};
  (document.body.textContent.match(/Q\\d+Q/g) || []).forEach(function (mark) { seen[mark] = true; });
  var failed = (document.body.innerText.match(/Could not load[^.]*|No transcript found[^.]*|This plan is no longer on the server|No tool calls found[^.]*/g) || []);
  return {scroll: document.documentElement.scrollWidth, inner: window.innerWidth, off: deepest.slice(0, 12), count: deepest.length, seen: Object.keys(seen),
          failed: failed.slice(0, 3)};
})(%d)"""


def settle(page, what, tries=40):
    """Opens every fold and every tap-to-expand control until nothing new opens and nothing says "Loading": a fold that fetches (a plan, an
    agent's tool calls, a section's earlier weeks) draws its answer a moment after it opens, and that may hold more folds."""
    steady, last = 0, None
    for _ in range(tries):
        page.eval(OPEN_ALL)
        time.sleep(0.25)
        now = page.eval(SIGNATURE)
        steady = steady + 1 if now == last and not now.endswith("|loading") else 0
        last = now
        if steady >= 2:
            return
    raise AssertionError("%s: the folds never stopped changing (%s)" % (what, last))


def measure(page, what, found, seen):
    """One state of the page: opens everything, measures, and notes in `found` each way it runs off the side (a line each) and in `seen` the
    markers of the long texts the page showed."""
    settle(page, what)
    result = page.eval(MEASURE % page.width)
    seen.update(result["seen"])
    if result["failed"]:  # a fold whose answer never came draws nothing long: that is a look at nothing
        found.append("%s: a fold shows no answer: %s" % (what, "; ".join(result["failed"])))
    if result["scroll"] != page.width or result["inner"] != page.width or result["off"]:
        lines = ["%s: the page is %d wide in a window %d wide (%d elements to blame)" % (what, result["scroll"], result["inner"], result["count"])]
        shown = {}
        for item in result["off"]:  # the same line from each of a list's rows is said once, with how many
            line = "    <%s%s%s> %s: %r" % (item["tag"], " class=" + item["cls"] if item["cls"] else "", " id=" + item["id"] if item["id"] else "",
                                            item["why"], item["text"][:40])
            shown[line] = shown.get(line, 0) + 1
        lines += [line + (" (x%d)" % count if count > 1 else "") for line, count in shown.items()]
        found.append("\n".join(lines))
    return result


def go(page, hash_):
    """Opens a tab by its address (the page listens for the change) and waits until it shows."""
    page.eval("location.hash = %s" % json.dumps(hash_))
    time.sleep(0.3)


def write_transcripts(folder, day):
    """A transcript for each agent of the day, with a few tool calls whose arguments are long, where /api/agent looks for them."""
    os.makedirs(os.path.join(folder, "sess-1", "subagents"))
    for agent in day["agents"]:
        with open(os.path.join(folder, "sess-1", "subagents", "agent-%s.jsonl" % agent["id"]), "w", encoding="utf-8") as handle:
            for number in range(3):
                handle.write(json.dumps({"type": "assistant", "timestamp": "2026-12-04T02:00:%02dZ" % number, "message": {"id": "m%d" % number, "content": [
                    {"type": "tool_use", "id": "t%d" % number, "name": "Bash", "input": {"command": "W" * 600}}]}}) + "\n")


class Fixture(unittest.TestCase):
    """The fixture itself, with no browser: it is what makes the look worth anything."""

    def test_a_long_text_has_no_space_a_marker_up_front_and_is_the_same_each_time(self):
        longer = Longer()
        for number, text in enumerate(("slug", "a title with several words in it", "x" * 1000, "build:thing")):
            made = longer.long(text, "label")
            self.assertGreaterEqual(len(made), 300)
            self.assertNotRegex(made, r"\s")
            self.assertTrue(made.startswith("Q%dQ_" % number), made[:12])
            self.assertEqual(longer.long(text, "slug"), made, "a lane looked up by its slug stays found")
        self.assertEqual(longer.fields["Q0Q"], {"label", "slug"})
        self.assertEqual({len(set(longer.filler(n)[:12] for n in range(3))), longer.filler(0)[:1]}, {3, "W"}, "a word, a path and an address in turn")

    def test_what_the_page_reads_as_a_word_or_an_id_is_left_alone(self):
        data = {"state": "failed", "time": "2026-12-04T02:00:00Z", "sha": "abcdef0123", "order": ["ships", "world"], "label": "ships",
                "link_words": {"ships": ["vessel"]}, "n": 3, "flag": True}
        made = Longer().apply(data)
        self.assertEqual({key: made[key] for key in data if key != "label"}, {key: data[key] for key in data if key != "label"})
        self.assertGreaterEqual(len(made["label"]), 300)

    def test_every_agent_can_be_asked_for_its_tool_calls_and_every_text_of_the_day_is_long(self):
        snap, longer = long_day()
        for agent in snap["agents"]:
            self.assertRegex(agent["id"], collect.AGENT_ID.pattern)
            self.assertGreaterEqual(len(agent["label"]), 300)
        self.assertTrue(snap["glance"]["lanes"] and snap["glance"]["needs_you"], "the glance was worked out from the long cards")
        self.assertEqual(len(snap["sections"]["order"]), 17)
        self.assertTrue(any(event["kind"] == "agent-finished" and event["agent"]["problems"] for event in snap["timeline"]), "the overnight report has problems to list")
        self.assertGreater(len(longer.made), 200)


def period_of(longer):
    """collect.section_period without git: one week or month of a section with long titles, five of them left out."""
    def section_period(repo, snap, sid, kind, key, now, map_path=None):
        return {"id": sid, "kind": kind, "key": key, "count": 8, "more": 5,
                "merges": [{"title": longer.long("A change in %s number %d" % (sid, number), "title"), "time": "2026-11-20T10:00:00Z",
                            "ci": "green" if number else "waiting"} for number in range(3)]}
    return section_period


# The fields whose long texts must show up on the page somewhere, or the test looked at nothing: a field the page stopped drawing, or a
# fixture that stopped carrying one, makes this fail rather than the test pass for want of anything to measure.
REQUIRED = {"label", "slug", "branch", "worktree", "error", "title", "text", "tree", "folder", "command", "detail", "subject", "summary", "problems",
            "workflow", "last_tool_arg", "cost_note", "failing", "machine", "held_for", "asked_ago", "read_tree"}


@unittest.skipUnless(SHELL, "no headless shell is installed, so the phone-width look did not run: %s" % SKIP_WHY)
class PhoneWidth(unittest.TestCase):
    """Mission Control at 390 px wide with a long unbroken string in every text field, every fold open."""

    @classmethod
    def setUpClass(cls):
        cls.snap, cls.longer = long_day()
        cls.projects = tempfile.mkdtemp()
        write_transcripts(cls.projects, cls.snap)
        cls.inbox = tempfile.mkdtemp()
        cls.server = server.make_server("127.0.0.1", 0, token=TOKEN, lan=True, collect_fn=lambda: cls.snap, repo="/nonexistent", projects=cls.projects,
                                        inbox_file=os.path.join(cls.inbox, "events.jsonl"), summary_store=os.path.join(cls.inbox, "summaries"))
        cls.server.RequestHandlerClass.log_message = lambda *args: None
        cls.holder = type("Holder", (), {"addCleanup": lambda self, fn, *args: None, "assertTrue": lambda self, ok, msg=None: None,
                                         "assertFalse": lambda self, ok, msg=None: None, "assertEqual": lambda self, a, b, msg=None: None})()
        cls.thread = nettest.start(cls.holder, cls.server)
        cls.url = "http://127.0.0.1:%d/?t=%s" % (cls.server.server_address[1], TOKEN)
        cls.seen = set()
        cls.period = mock.patch.object(collect, "section_period", period_of(cls.longer))  # the Earlier fold's weeks come from git: here from the fixture
        cls.period.start()

    @classmethod
    def tearDownClass(cls):
        cls.period.stop()
        cls.server.shutdown()
        cls.server.server_close()
        cls.thread.join(5)
        shutil.rmtree(cls.projects, True)
        shutil.rmtree(cls.inbox, True)

    def walk(self, dark):
        """Every tab and every section at the phone's width in one scheme; the lines naming what ran off the side."""
        found = []
        out = os.path.join(tempfile.gettempdir(), "mission-phone-width-shots")
        with look.Look(self.url, dark=dark, width=WIDTH, height=844, out=out, prefix="phone-width", timeout=60) as page:
            scheme = "dark" if dark else "light"
            measure(page, scheme + ", the Now tab", found, self.seen)
            go(page, "#overnight")
            measure(page, scheme + ", the Overnight report tab", found, self.seen)
            go(page, "#sections")
            for by in ("sec-by-area", "sec-by-world"):
                page.eval('document.getElementById("%s").click()' % by)
                measure(page, "%s, the Sections tab (%s)" % (scheme, by), found, self.seen)
            for sid in self.snap["sections"]["order"]:
                go(page, "#sections/" + sid)
                page.until("sectionPanel.id === %s && !!sectionPanel.data && !sectionPanel.loading" % json.dumps(sid))
                measure(page, "%s, the Sections tab, the %s section" % (scheme, sid), found, self.seen)
            # a word in the link that names no section is quoted back to the reader, and the status line quotes what failed
            go(page, "#" + self.longer.filler(0))
            page.until('document.getElementById("sec-unknown").style.display === "block"')
            measure(page, scheme + ", a link naming no section", found, self.seen)
            page.eval('(function () { var line = document.getElementById("status"); line.textContent = "Refresh failed: " + %s; line.style.display = "block"; })()'
                      % json.dumps(self.longer.filler(2)))
            measure(page, scheme + ", the status line", found, self.seen)
        shown = set()
        for marker in self.seen:
            shown |= self.longer.fields.get(marker, set())
        if REQUIRED - shown:
            found.append("these fields' long texts never reached the page, so nothing of them was measured: %s" % sorted(REQUIRED - shown))
        return found

    def test_no_card_scrolls_sideways_at_390_px_in_the_light_scheme(self):
        found = self.walk(dark=False)
        self.assertEqual(found, [], "\n" + "\n".join(found))

    def test_no_card_scrolls_sideways_at_390_px_in_the_dark_scheme(self):
        found = self.walk(dark=True)
        self.assertEqual(found, [], "\n" + "\n".join(found))


if __name__ == "__main__":
    if not SHELL:
        print("SKIPPED: no headless shell is installed, so the phone-width look did not run (%s)" % SKIP_WHY)
    unittest.main()
