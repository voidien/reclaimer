#!/usr/bin/env python3
"""tools/mission/sections.py and tools/mission/sections.json (mission-sections-map, 2026-12-04): the matcher over real merge subjects in both
formats, the plain titles over real titles, the area words, and the map's own checks (every id reachable, every known-issue area and idea
heading placed, every alias and design doc real, every `about` sentence plain). Pure: temp folders only, and read-only git over HEAD (the
real-data tests, which skip when HEAD has under 2500 commits of history) and origin/main (only the command line's own run).

    python3 tools/test_mission_sections.py
"""
import contextlib
import io
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import unittest

sys.dont_write_bytecode = True
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
sys.path.insert(0, os.path.join(HERE, "mission"))
import sections  # noqa: E402
import words  # noqa: E402

JAVA = "src/main/java/com/voidreclaimer/"
TESTS = "src/test/java/com/voidreclaimer/"
GAMETEST = JAVA + "gametest"
SMAP = sections.load_map()


plain_problems = words.plain_problems  # the plain-English lint (mission-section-page replaced the local copy this file held)


def head_history_at_least(count):
    """Whether HEAD has `count` first-parent commits: a shallow checkout (actions/checkout's depth 1) has too few to read real history."""
    run = subprocess.run(["git", "-C", ROOT, "rev-list", "--count", "--first-parent", "HEAD"], capture_output=True, text=True)
    return run.returncode == 0 and run.stdout.strip().isdigit() and int(run.stdout.strip()) >= count


def main_history(most):
    """The first-parent commits git has of origin/main, at most `most`, as sections.git_merges reads them: 0 with no origin/main, and as
    few as 1 in a shallow checkout (actions/checkout's depth 1 on the GitHub mirror)."""
    run = subprocess.run(["git", "-C", ROOT, "rev-list", "--count", "--first-parent", "-n", str(most), "origin/main"],
                         capture_output=True, text=True)
    return int(run.stdout.strip()) if run.returncode == 0 and run.stdout.strip().isdigit() else 0


def tracked_files():
    run = subprocess.run(["git", "-C", ROOT, "ls-files"], capture_output=True, text=True)
    return run.stdout.split("\n") if run.returncode == 0 else []


class Subjects(unittest.TestCase):
    def test_a_merge_subject_loses_its_merge_and_its_repeated_slug(self):
        self.assertEqual(sections.strip_subject("Merge mission-x: mission-x: Tools, a thing"), "Tools, a thing")
        self.assertEqual(sections.strip_subject("Merge cc-pilot-events: CC item 2, PR E: a script hears"), "CC item 2, PR E: a script hears")
        self.assertEqual(sections.strip_subject("Merge hint-beside-crosshair"), "")
        self.assertEqual(sections.strip_subject("Merge: Docs: the turned pin was seen"), "Docs: the turned pin was seen")
        self.assertEqual(sections.strip_subject("mission-x: Tools, a thing"), "Tools, a thing")
        self.assertEqual(sections.strip_subject("Tools: a thing"), "Tools: a thing")
        self.assertEqual(sections.slug_of("Merge mission-x: mission-x: Tools, a thing"), "mission-x")
        self.assertIsNone(sections.slug_of("Fix a thing"))

    def test_a_title_with_only_a_slug_reads_as_its_words(self):
        self.assertEqual(sections.title_of("Merge hint-beside-crosshair"), "hint beside crosshair")


class TitlePlain(unittest.TestCase):
    def test_a_title_in_plain_words_is_kept(self):
        self.assertEqual(sections.title_plain("Docs, the decide-and-log rule stays, widened"),
                         ("Docs, the decide-and-log rule stays, widened",) * 2)

    def test_a_commit_goes_with_the_word_that_led_to_it(self):
        self.assertEqual(sections.title_plain("the full CI ran green on b17d6417b")[0], "the full CI ran green")
        self.assertEqual(sections.title_plain("the full CI ran green on b8631bc59 (1353 s, the Omen, seed 148832319)")[0],
                         "the full CI ran green (1353 s, the Omen)")
        self.assertEqual(sections.title_plain("red full CI of bfc8ecc99 fixed: the test")[0], "red full CI fixed: the test")
        self.assertEqual(sections.title_plain("ci-record-b4c0891cc: the full CI on b4c0891cc is green")[0], "the full CI is green")

    def test_a_path_or_a_command_is_its_last_word(self):
        self.assertEqual(sections.title_plain("Tools, a pin on land.sh's merge subject")[0], "Tools, a pin on land's merge subject")
        self.assertEqual(sections.title_plain("tools/heavy.sh --wait waits on a job")[0], "heavy wait waits on a job", "a flag reads as its word")
        self.assertEqual(sections.title_plain("/vrphoto twinoption dresses the twins")[0], "vrphoto twinoption dresses the twins")
        self.assertEqual(sections.title_plain("the guard sends reads of docs/debug-commands.md to the lookup")[0],
                         "the guard sends reads of debug commands to the lookup")
        self.assertEqual(sections.title_plain("fold the `PROGRESS.md` of {a,b} at HEAD~2")[0], "fold the PROGRESS of a,b at HEAD")

    def test_a_known_slug_and_an_owner_row_id_go(self):
        self.assertEqual(sections.title_plain("Docs: fold debug-tug's note", ["debug-tug"])[0], "Docs: fold note")
        self.assertEqual(sections.title_plain("docs: kept saves (n1201a-k-saves-home, k-github-remote)")[0], "docs: kept saves")
        self.assertEqual(sections.title_plain("dead-man-peripheral: the check has its false path")[0], "the check has its false path")

    def test_a_one_word_slug_is_a_plain_word_and_stays(self):
        slugs = {"stowage", "formation", "formation-real"}
        self.assertEqual(sections.title_plain("a real-computer GameTest for stowage, as found and mended", slugs)[0],
                         "a real-computer GameTest for stowage, as found and mended")
        self.assertEqual(sections.title_plain("formation-real: formation runs on a real computer beside a real Helm", slugs)[0],
                         "formation runs on a real computer beside a real Helm")

    def test_a_long_title_is_cut_at_a_word_near_70_and_its_full_text_is_kept(self):
        words = ("Tools, ship.sh looks for an addon rule's old wording left in the docs, and the " * 5).strip() + "!" * 4
        long_title = (words + " " + "more words of the same kind " * 6)[:305]
        self.assertEqual(len(long_title), 305)
        short, full = sections.title_plain(long_title)
        self.assertLessEqual(len(short), 70)
        self.assertGreaterEqual(len(short), 35)
        self.assertTrue(short.endswith("…"))
        self.assertTrue(full.startswith(short[:-1].rstrip()))
        self.assertGreater(len(full), 250)
        self.assertEqual(sections.title_plain("a short one")[0], "a short one")

    def test_a_title_of_a_section_drops_its_own_area_word(self):
        self.assertEqual(sections.title_of("Merge s-x: s-x: Ships, the helm turns", SMAP, "ships"), "the helm turns")
        self.assertEqual(sections.title_of("Merge s-x: s-x: Ships, the helm turns", SMAP, "ui"), "Ships, the helm turns")
        self.assertEqual(sections.title_of("Merge s-x: s-x: Ships, the helm turns", SMAP), "Ships, the helm turns")
        self.assertEqual(sections.title_of("Merge s-x: s-x: Tools, a thing", SMAP, "tooling"), "Tools, a thing")


class AreaWords(unittest.TestCase):
    def test_numbers_of_a_series_are_ignored(self):
        self.assertEqual(sections.area_word("Control Panel PR 6", SMAP)[0], "control")
        self.assertEqual(sections.area_word("Black holes Phase 5", SMAP)[0], "blackholes")
        self.assertEqual(sections.area_word("UI redo step 23", SMAP)[0], "ui")
        self.assertEqual(sections.area_word("CC item 11", SMAP)[0], "cc")
        self.assertEqual(sections.area_word("Held bodies 1.9", SMAP)[0], "held")

    def test_a_label_an_id_an_alias_and_a_plural_all_match_in_any_case(self):
        for text, want in (("SHIPS", "ships"), ("Ship", "ships"), ("held", "held"), ("Mag Boots", "held"), ("performance", "perf"),
                           ("CC: Tweaked", "cc"), ("Art", "art"), ("Block wear", "body"), ("black holes", "blackholes")):
            self.assertEqual(sections.area_word(text, SMAP)[0], want, text)

    def test_a_kind_word_or_a_ci_title_is_a_kind(self):
        for text in ("Docs", "tools", "Tests", "Known issues", "Debug tools", "the full CI ran green on b17d6417b", "Mods"):
            self.assertEqual(sections.area_word(text, SMAP)[0], "kind", text)

    def test_a_chat_command_names_nothing_and_three_words_are_offered(self):
        found, near = sections.area_word("/void_reclaimer debug grid [player]", SMAP)
        self.assertIsNone(found)
        self.assertEqual(len(near), 3)
        self.assertEqual(len(set(near)), 3)
        self.assertEqual(sections.area_word("Ship", SMAP)[1][0], "Ships")

    def test_the_opening_of_a_title_is_up_to_its_first_colon_or_comma(self):
        self.assertEqual(sections.opening("UI redo, vanilla screens in kit 3, step 10: the table"), "UI redo")
        self.assertEqual(sections.opening("Station Core: its chest"), "Station Core")
        self.assertEqual(sections.opening("no separator at all"), "no separator at all")
        self.assertTrue(sections.needs_area_word("/vrclient framecost times a thing", SMAP))
        self.assertFalse(sections.needs_area_word("Tools, a thing", SMAP))
        self.assertFalse(sections.needs_area_word("the UI redo goes on", SMAP))
        self.assertFalse(sections.needs_area_word("", SMAP))


def merge(subject, *files):
    return sections.classify_merge(subject, [f if isinstance(f, tuple) else ("M", f) for f in files], SMAP)


class Merges(unittest.TestCase):
    def check(self, got, primary, how, tags=()):
        self.assertEqual((got["primary"], got["how"], got["tags"]), (primary, how, list(tags)))

    def test_an_area_word_beats_the_paths_in_both_subject_formats(self):
        self.check(merge("Merge ship-x: ship-x: Ships, the helm turns", JAVA + "client/hud/Hud.java"), "ships", "area")
        self.check(merge("Merge ship-y: Ships Phase 7: the helm turns", JAVA + "client/hud/Hud.java"), "ships", "area")
        self.check(merge("Merge cc-pilot-events: CC item 2, PR E: a script hears the pilot come and go", JAVA + "ship/Ship.java"), "cc", "area")
        self.check(merge("Merge ui-x: UI redo, vanilla screens in kit 3, step 5: the shulker box", JAVA + "client/screen/A.java"), "ui", "area")

    def test_the_paths_decide_by_count_when_no_word_does(self):
        self.check(merge("Merge a-b: a-b: the thing works again", JAVA + "ship/A.java", JAVA + "ship/B.java", JAVA + "dust/C.java"),
                   "ships", "paths")
        self.check(merge("Merge a-b: a-b: the thing works again", JAVA + "dust/C.java", JAVA + "ship/B.java"), "world", "paths")
        self.check(merge("Merge a-b: a-b: the thing works again", JAVA + "ship/B.java", JAVA + "dust/C.java"), "world", "paths")

    def test_a_known_issues_title_touching_ship_is_ships_by_paths(self):
        self.check(merge("Merge ki-x: ki-x: Known issues: two lines rechecked", JAVA + "ship/Ship.java", "docs/known-issues/a.md"), "ships", "paths")

    def test_classes_of_a_section_land_in_it(self):
        self.check(merge("Merge bh-x: bh-x: the catch up reads true", TESTS + "blackhole/BlackHoleCatchUpTest.java"), "blackholes", "paths")
        self.check(merge("Merge gt-x: gt-x: the files move", JAVA + "gametest/ships/Lonely.java"), "ships", "paths")
        self.check(merge("Merge gt-y: gt-y: the files move", JAVA + "gametest/blackholes/BlackHoleCatchUpGameTests.java"), "blackholes", "paths")
        self.check(merge("Merge hold-x: hold-x: the files move", JAVA + "space/hold/Holds.java"), "held", "paths")
        self.check(merge("Merge hold-y: hold-y: the files move", JAVA + "space/GravityField.java", JAVA + "space/GravityFields.java"), "held", "paths")
        self.check(merge("Merge cc-x: cc-x: the files move", JAVA + "compat/cc/Peripheral.java"), "cc", "paths")
        self.check(merge("Merge tex-x: tex-x: a look", "src/main/resources/assets/void_reclaimer/textures/item/a.png"), "art", "paths")
        self.check(merge("Merge gui-x: gui-x: a look", "src/main/resources/assets/void_reclaimer/textures/gui/a.png"), "ui", "paths")
        self.check(merge("Merge gt-z: gt-z: the harness mends", JAVA + "gametest/TestPlayers.java"), "tests", "any_path")

    def test_cc_is_a_tag_on_a_merge_that_touches_it_and_perf_a_tag_never_a_section(self):
        self.check(merge("Merge a-b: a-b: a thing", JAVA + "ship/A.java", JAVA + "compat/cc/B.java"), "ships", "paths", ["cc"])
        self.check(merge("Merge a-b: a-b: Perf: deep space saves skip empty sections", JAVA + "space/A.java"), "world", "paths", ["perf"])
        self.check(merge("Merge b-x: b-x: the framecost bench reads a thing", JAVA + "gametest/TickCostBench.java"), "tests", "any_path", ["perf"])
        self.check(merge("Merge b-y: b-y: a thing", JAVA + "ship/ShipBench.java"), "ships", "paths", ["perf"])
        self.check(merge("Merge b-z: b-z: Performance", JAVA + "dust/A.java"), "world", "paths", ["perf"])

    def test_a_kind_word_decides_only_when_no_game_path_does(self):
        self.check(merge("Merge d-x: d-x: Docs, the rule stays", "docs/progress/d-x.md"), "tooling", "kind")
        self.check(merge("Merge t-x: t-x: Tools, a thing", JAVA + "ship/A.java", "tools/x.py"), "ships", "paths")
        self.check(merge("Merge t-y: t-y: Tools, a thing", "tools/mission/x.py"), "tooling", "kind")
        self.check(merge("Merge ci-reset-b17d6417b: ci-reset-b17d6417b: the full CI ran green on b17d6417b", "docs/history/full-ci-record.md"),
                   "tests", "kind")
        self.check(merge("Merge t-z: t-z: Tests: a check", "tools/gametest.sh"), "tests", "kind")

    def test_other_paths_a_keyword_and_other(self):
        self.check(merge("Merge a-b: a-b: a thing nobody names", "tools/mission/x.py"), "tooling", "any_path")
        self.check(merge("Merge a-b: a-b: a thing nobody names", "tools/gametest.sh"), "tests", "any_path")
        self.check(merge("Merge a-b: a-b: something thickens the cloud", "docs/progress/a-b.md"), "world", "keyword")
        self.check(merge("Merge a-b: a-b: three ideas from the stretch", "docs/progress/a-b.md", "HANDOFF.md"), "tooling", "keyword")
        self.check(merge("Merge a-b: a-b: a thing nobody names", "docs/progress/a-b.md", "src/generated/a.json"), "other", "other")
        self.check(merge("Merge a-b: a-b: a thing nobody names"), "other", "other")

    def test_a_merge_of_pure_renames_is_tagged_moves_and_a_mixed_one_is_not(self):
        move = ("R100", JAVA + "gametest/ShipA.java", JAVA + "gametest/ships/ShipA.java")
        self.check(merge("Merge m-x: m-x: the files move", move, ("R100", JAVA + "gametest/ShipB.java", JAVA + "gametest/ships/ShipB.java")),
                   "ships", "paths", ["moves"])
        self.check(merge("Merge m-y: m-y: the files move", move, ("M", JAVA + "ship/A.java")), "ships", "paths")

    def test_a_tie_goes_to_the_earlier_section_of_the_map(self):
        self.check(merge("Merge a-b: a-b: a thing", JAVA + "dust/A.java", JAVA + "ship/B.java"), "world", "paths")

    def test_ignored_paths_count_for_nothing(self):
        self.check(merge("Merge a-b: a-b: a thing", "docs/progress/a-b.md", "docs/known-issues/x.md", "src/generated/a.json", JAVA + "dust/A.java"),
                   "world", "paths")


    def test_a_path_the_map_ignores_is_skipped_even_when_a_section_holds_it(self):
        data = json.loads(json.dumps(SMAP.data))
        files = [("M", "docs/recipes.md"), ("M", "docs/reachability.md"), ("M", JAVA + "dust/A.java")]
        before = sections.classify_merge("Merge a-b: a-b: a thing", files, sections.SectionMap(data))
        self.assertEqual((before["primary"], before["how"]), ("machines", "paths"))
        data["ignore_paths"] = data["ignore_paths"] + ["docs/recipes.md", "docs/reachability.md"]
        after = sections.classify_merge("Merge a-b: a-b: a thing", files, sections.SectionMap(data))
        self.assertEqual((after["primary"], after["how"]), ("world", "paths"))



# Merges an alias once moved out of the section their files place them in (review r3 of ship-area-word): the title, then one game path
# per file of the real merge's game code (from git).
MOVED_BY_AN_ALIAS = [
    ("Merge blueprint-gone-core-skip: blueprint-gone-core-skip: Queue missing skips a design whose core is from a gone mod, and says why",
     ["body/Blueprint.java", "body/Blueprints.java", "gametest/SectionCareGameTests.java"], "body"),
    ("Merge held-client-tick-cost: held-client-tick-cost: a parked body's boxes kept between ticks, a sweep's blocks read from each chunk once",
     ["space/hold/BlockSections.java", "space/hold/Hold.java", "space/hold/Holds.java", "gametest/HeldPartsGameTests.java"], "held"),
    ("Merge crash-may-build: crash-may-build: crashes break no block where the player may not build (n1201a-g-crash-protect)",
     ["body/BodyCrash.java", "body/MayBuild.java", "body/ToolModules.java", "gametest/CrashGameTests.java"], "body"),
    ("Merge tilted-crew-view: tilted-crew-view: a crossing crew's view turns with its tilted hull, pitch and roll too",
     ["earth/ShipGate.java", "earth/ShipPortalTravel.java", "flight/FlightAttitude.java"], "earth"),
    ("Merge bh-inner-band-word: bh-inner-band-word: a flying body's black hole row warns of the inner band's wear (narrows L163)",
     ["client/hud/BlackHoleHudLine.java", "client/hud/PilotHudLayer.java", "client/camera/PhotoScript.java"], "ui"),
    ("Merge wreck-drift-after-crash: wreck-drift-after-crash: a wreck rebuilt after a crash moves as its old copy did (L124 narrowed)",
     ["link/BodyHost.java", "link/Docks.java", "helper/HelperDrone.java"], "control"),
]


class TitleOpenings(unittest.TestCase):
    """Words a title may open with that keep tools/ship.sh quiet but place nothing (title_openings in sections.json)."""

    def test_a_merge_an_alias_once_moved_goes_where_its_files_say(self):
        for subject, files, want in MOVED_BY_AN_ALIAS:
            got = merge(subject, *[JAVA + path for path in files])
            self.assertEqual((got["primary"], got["how"]), (want, "paths"), subject)

    def test_a_title_opening_is_quiet_for_ship_and_names_no_section(self):
        self.assertTrue(SMAP.openings)
        for word in SMAP.data["title_openings"]:
            self.assertFalse(sections.needs_area_word("%s, a thing" % word, SMAP), word)
            self.assertEqual(sections.area_word(word, SMAP)[0], "opening", word)
        self.assertFalse(sections.needs_area_word("a parked frame undocked on a moving deck stays", SMAP))
        self.assertEqual(sections.area_word("the owner's answers on the Control Panel", SMAP)[0], "opening")
        self.assertTrue(sections.needs_area_word("parkedness rules", SMAP))

    def test_a_word_that_is_both_an_alias_and_a_title_opening_is_reported(self):
        data = json.loads(json.dumps(SMAP.data))
        data["aliases"]["parked"] = "ships"
        data["title_openings"] = ["parked"]
        smap = sections.SectionMap(data)
        self.assertFalse(smap.ok)
        self.assertTrue(any("'parked' is also an area word of ships" in error for error in smap.errors), smap.errors)
        data["title_openings"] = "parked"
        self.assertIn("title_openings must be a list", sections.SectionMap(data).errors)

    def test_the_words_the_12_21_merges_opened_with_are_placed(self):
        for word, sid in (("Bodies", "body"), ("Repair Bay", "ships"), ("Cargo Railgun", "machines"), ("Backup Cores", "replicator"),
                          ("Discovery", "world")):
            self.assertEqual(sections.area_word(word, SMAP)[0], sid, word)
        for word in ("Camera", "Client", "Multiplayer"):
            self.assertEqual(sections.area_word(word, SMAP)[0], "opening", word)

    def test_moves_lists_what_a_widened_map_would_move(self):
        data = json.loads(json.dumps(SMAP.data))
        for word in ("parked", "queue", "wreck"):
            data["title_openings"].remove(word)
        data["aliases"].update({"parked": "ships", "queue": "tooling", "wreck": "ships"})
        wide = sections.SectionMap(data)
        self.assertTrue(wide.ok, wide.errors)
        merges = [("h%d" % n, subject, [("M", JAVA + path) for path in files]) for n, (subject, files, _want) in enumerate(MOVED_BY_AN_ALIAS)]
        moved = sections.moves(merges, SMAP, wide)
        self.assertEqual([(short, was, now) for short, was, now, _title in moved],
                         [("h0", ("body", "paths"), ("tooling", "area")), ("h1", ("held", "paths"), ("ships", "area")),
                          ("h5", ("control", "paths"), ("ships", "area"))])
        self.assertEqual(sections.moves(merges, SMAP, SMAP), [])

class Issues(unittest.TestCase):
    def test_an_area_line_a_section_lists_is_exact(self):
        for line, want in (("area: Ships and stations (Sable, Aeronautics, the ship layer)", "ships"),
                           ("area: Held bodies, gravity and Mag Boots (`space/hold`, gravity fields)", "held"),
                           ("area: Block wear", "body"), ("area: CC: Tweaked", "cc"), ("area: Black holes", "blackholes"),
                           ("area: Tests and tools (GameTest harness, CI, scripts)", "tests"), ("area: UI and HUD", "ui")):
            self.assertEqual(sections.classify_issue(line, "text", [], SMAP), (want, "exact"), line)

    def test_a_line_of_the_strip_is_placed_by_its_text_and_paths_else_it_stays(self):
        line = "area: Can strand a player or lose items (any area)"
        self.assertTrue(sections.is_any_area(line, SMAP))
        self.assertTrue(sections.is_any_area("area: Still to look at in a running game", SMAP))
        self.assertFalse(sections.is_any_area("area: UI and HUD", SMAP))
        self.assertEqual(sections.classify_issue(line, "a body stands up wrongly in `space/hold/Holds.java`", [], SMAP), ("held", "guessed"))
        self.assertEqual(sections.classify_issue(line, "a thing", [JAVA + "ship/Ship.java"], SMAP), ("ships", "guessed"))
        self.assertEqual(sections.classify_issue(line, "a thing nobody can place", [], SMAP), ("any_area", "exact"))

    def test_an_unlisted_area_is_guessed_from_the_text(self):
        self.assertEqual(sections.classify_issue("area: Body, flight and held bodies", "the tides of a black hole", [], SMAP), ("blackholes", "guessed"))
        self.assertEqual(sections.classify_issue("area: Gravity blocks and stations", "words", [], SMAP), ("other", "guessed"))

    def test_headings_and_text_are_guessed(self):
        self.assertEqual(sections.classify_heading("Ships and stations", SMAP), ("ships", "exact"))
        self.assertEqual(sections.classify_heading("Workflow and tools", SMAP), ("tooling", "exact"))
        self.assertEqual(sections.classify_heading("Dust clouds", SMAP), ("world", "guessed"))
        self.assertEqual(sections.classify_heading("Nothing like it", SMAP), (None, "guessed"))
        self.assertEqual(sections.classify_text("see ship/motion/CLAUDE.md", (), SMAP), ("ships", "guessed"))
        self.assertEqual(sections.classify_text("the Helm hums", (), SMAP), ("ships", "guessed"))
        self.assertEqual(sections.classify_text("nothing here", (), SMAP), (None, "guessed"))


class MapChecks(unittest.TestCase):
    def test_the_map_is_sound(self):
        self.assertEqual(SMAP.errors, [])
        self.assertTrue(SMAP.ok)
        self.assertEqual(len(SMAP.sections), 17)
        self.assertEqual(SMAP.order[-1], "other")

    def test_every_id_is_reachable(self):
        for sec in SMAP.sections:
            sid = sec["id"]
            kinds = [target for _written, target in SMAP.kind_words.values()]
            for word in (sid, sec["label"]):
                self.assertIn(sections.area_word(word, SMAP)[0], (sid, "kind") if sid in kinds else (sid,), word)
            if sid != "other":
                self.assertTrue(sec["paths"] or os.path.isdir(os.path.join(ROOT, GAMETEST, sid)), "%s has no path" % sid)
                self.assertTrue(sec["area_words"] and sec["keywords"] is not None, sid)
        paths = tracked_files()
        for sec in SMAP.sections:
            for rule in sec["paths"]:
                expanded = SMAP._expand(rule, SMAP.data["java_roots"])
                if paths and rule.startswith("@"):
                    self.assertTrue(any(sections._matches(p, e) for p in paths for e in expanded), "%s: no file under %s" % (sec["id"], rule))

    def test_a_gametest_class_is_placed_by_its_folder_alone(self):
        self.assertFalse([sec["id"] for sec in SMAP.sections if "gametest_prefixes" in sec])
        self.assertEqual(SMAP.path_section(JAVA + "gametest/ships/Lonely.java"), "ships")
        self.assertEqual(SMAP.path_section(JAVA + "gametest/blackholes/AnyNameGameTests.java"), "blackholes")
        # a root class is harness, whatever its name starts with: it counts for tests
        self.assertEqual(SMAP.path_section(JAVA + "gametest/TestPlayers.java"), "tests")
        data = json.loads(json.dumps(SMAP.data))
        data["sections"][0]["gametest_prefixes"] = ["Dust"]
        self.assertTrue(any("gametest_prefixes is gone" in e for e in sections.SectionMap(data).errors))

    def test_a_root_path_from_before_the_gametest_split_is_placed_by_the_class_folder_today(self):
        # review r3 of mission-sections-gametest-paths: 8 of 300 merges went to tests when the prefixes went; a merge from before the split
        # names gametest/ShipPortalGameTests.java, and that class sits in gametest/ships/ today
        smap = sections.SectionMap(json.loads(json.dumps(SMAP.data)))
        smap.gametest_tree = {"ShipPortalGameTests.java": "ships", "DustGameTests.java": "world", "BenchGameTests.java": "debug"}
        self.assertEqual(smap.path_section(JAVA + "gametest/ShipPortalGameTests.java"), "ships")
        self.assertEqual(smap.path_sections(JAVA + "gametest/DustGameTests.java")[0], "world")
        self.assertEqual(smap.path_section(JAVA + "gametest/BenchGameTests.java"), "tests")       # an extra folder's own section
        self.assertEqual(smap.path_section(JAVA + "gametest/TestPlayers.java"), "tests")         # the harness stays at the root
        self.assertEqual(smap.path_section(JAVA + "gametest/GoneLongAgoGameTests.java"), "tests")  # gone from the tree: as written
        self.assertEqual(smap.path_section(JAVA + "gametest/ships/ShipPortalGameTests.java"), "ships")
        got = sections.classify_merge("Merge portal-frames-down: portal-frames-down: the portal frames come down",
                                      [JAVA + "gametest/ShipPortalGameTests.java"], smap)
        self.assertEqual((got["primary"], got["how"]), ("ships", "paths"))
        # and from the real tree, when there is one
        if os.path.isdir(os.path.join(ROOT, GAMETEST, "ships")):
            self.assertEqual(SMAP.path_section(JAVA + "gametest/ShipPortalGameTests.java"), "ships")
            self.assertEqual(SMAP.path_section(JAVA + "gametest/DustGameTests.java"), "world")

    def test_every_gametest_folder_of_main_maps_to_exactly_one_section_and_the_root_holds_the_harness(self):
        root = os.path.join(ROOT, GAMETEST)
        if not os.path.isdir(root):
            self.skipTest("no source tree")
        extra = SMAP.data["gametest_extra_folders"]
        folders = sorted(d for d in os.listdir(root) if os.path.isdir(os.path.join(root, d)))
        self.assertTrue(folders)
        for folder in folders:
            self.assertTrue(folder in SMAP.by_id or folder in extra, "gametest/%s/ is neither a section id nor a gametest_extra_folders entry" % folder)
            self.assertEqual(SMAP.path_section(JAVA + "gametest/%s/Probe.java" % folder), folder if folder in SMAP.by_id else extra[folder], folder)
        for folder in list(SMAP.by_id) + list(extra):
            self.assertFalse(folder in SMAP.by_id and folder in extra, "%s is both a section id and an extra folder" % folder)
        for name in os.listdir(root):
            if name.endswith(".java"):
                self.assertEqual(SMAP.path_section(JAVA + "gametest/" + name), "tests", name)

    def test_every_known_issue_area_of_the_layout_maps_to_a_section_or_the_strip(self):
        layout = open(os.path.join(ROOT, "docs/known-issues/_layout.md"), encoding="utf-8").read()
        layout = layout.split("## Fixed since")[0]
        headings = re.findall(r"^## (.+)$", layout, re.M)
        self.assertGreaterEqual(len(headings), 15)
        for heading in headings:
            if sections.is_any_area("area: " + heading, SMAP):
                continue
            self.assertEqual(sections.classify_issue("area: " + heading, "", [], SMAP)[1], "exact", heading)

    def test_every_known_issue_file_has_a_place(self):
        folder = os.path.join(ROOT, "docs/known-issues")
        exact = 0
        for name in sorted(os.listdir(folder)):
            if name.startswith("_") or not name.endswith(".md"):
                continue
            first = open(os.path.join(folder, name), encoding="utf-8").readline()
            if not first.startswith("area:"):
                continue
            text = open(os.path.join(folder, name), encoding="utf-8").read()
            place, how = sections.classify_issue(first, text, [], SMAP)
            self.assertTrue(place in SMAP.by_id or place == "any_area", name)
            self.assertIn(how, ("exact", "guessed"))
            exact += how == "exact"
        self.assertGreater(exact, 100)

    def test_every_alias_retired_id_kind_word_and_world_names_a_real_id(self):
        for table in ("aliases", "retired", "kind_words"):
            for word, target in SMAP.data[table].items():
                self.assertIn(target, SMAP.by_id, "%s %r" % (table, word))
        for sec in SMAP.sections:
            self.assertIn(sec["world"], sections.WORLDS)
            self.assertIn(sec["group"], sections.GROUPS)
        for word in SMAP.data["aliases"]:
            self.assertIsNotNone(sections.area_word(word, SMAP)[0], word)

    def test_every_design_doc_exists(self):
        for sec in SMAP.sections:
            for doc in sec["design_docs"]:
                self.assertTrue(os.path.exists(os.path.join(ROOT, doc)), "%s: %s" % (sec["id"], doc))
        self.assertEqual(SMAP.by_id["ships"]["design_docs"][0], "docs/design/ships-and-stations.md")
        self.assertIn("src/main/java/com/voidreclaimer/space/hold/CLAUDE.md", SMAP.by_id["held"]["design_docs"])
        self.assertEqual(SMAP.by_id["perf"]["design_docs"], [])

    def test_every_idea_heading_is_a_heading_of_the_approved_ideas(self):
        text = open(os.path.join(ROOT, "docs/approved-ideas.md"), encoding="utf-8").read()
        headings = set(re.findall(r"^###? (.+)$", text, re.M))
        for sec in SMAP.sections:
            for heading in sec["idea_headings"]:
                self.assertIn(heading, headings, sec["id"])

    def test_every_about_sentence_is_plain_and_whole(self):
        for sec in SMAP.sections:
            self.assertEqual(plain_problems(sec["about"]), [], sec["id"])
            self.assertTrue(sec["about"].endswith("."), sec["id"])
            self.assertLessEqual(len(sec["about"]), 140, sec["id"])

    def test_no_word_names_two_sections(self):
        # load_map reports it; a map built with a clash says so
        data = json.loads(json.dumps(SMAP.data))
        data["sections"][0]["area_words"].append("Ships")
        broken = sections.SectionMap(data)
        self.assertTrue(any("Ships" in error and "both" in error for error in broken.errors), broken.errors)


class Loading(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.mkdtemp()

    def tearDown(self):
        shutil.rmtree(self.tmp, ignore_errors=True)

    def write(self, text):
        path = os.path.join(self.tmp, "map.json")
        with open(path, "w", encoding="utf-8") as handle:
            handle.write(text)
        return path

    def test_a_map_that_cannot_be_read_reports_and_never_raises(self):
        for text in ("{not json", "[]", '{"sections": "x"}', '{"sections": [1]}', "{}", '{"sections": [{"id": 3}]}'):
            loaded = sections.load_map(self.write(text))
            self.assertFalse(loaded.ok, text)
            self.assertTrue(loaded.errors, text)
        missing = sections.load_map(os.path.join(self.tmp, "none.json"))
        self.assertFalse(missing.ok)
        self.assertIn("cannot read", missing.errors[0])

    def test_an_empty_map_still_answers(self):
        empty = sections.load_map(os.path.join(self.tmp, "none.json"))
        self.assertEqual(sections.area_word("Ships", empty)[0], None)
        self.assertEqual(sections.classify_merge("Merge a-b: a-b: a thing", [("M", JAVA + "ship/A.java")], empty)["primary"], "other")
        self.assertEqual(sections.classify_issue("area: x", "text", [], empty), ("other", "guessed"))

    def test_an_extra_gametest_folder_maps_to_its_section_and_is_checked(self):
        # gametest/debug/ is no section id: the map's gametest_extra_folders sends it to tests, with or without a path for it in the section
        self.assertEqual(SMAP.data["gametest_extra_folders"], {"debug": "tests"})
        for name in ("ZzzNewThingGameTests.java", "WorldDebugGameTests.java"):
            self.assertEqual(SMAP.path_section(JAVA + "gametest/debug/" + name), "tests", name)
        data = json.loads(json.dumps(SMAP.data))
        for sec in data["sections"]:
            sec["paths"] = [p for p in sec["paths"] if not p.startswith("@gametest")]
        self.assertEqual(sections.SectionMap(data).path_section(JAVA + "gametest/debug/ZzzNewThingGameTests.java"), "tests")
        data["gametest_extra_folders"] = {"ships": "tests", "junk": "no-such-section"}
        errors = sections.SectionMap(data).errors
        self.assertTrue(any("'ships' is already a section id" in e for e in errors), errors)
        self.assertTrue(any("'junk' names the unknown section" in e for e in errors), errors)
        data["gametest_extra_folders"] = ["debug"]
        self.assertTrue(any("must be an object" in e for e in sections.SectionMap(data).errors))

    def test_a_clash_is_reported_with_its_words(self):
        data = json.loads(json.dumps(SMAP.data))
        data["aliases"]["nowhere"] = "no-such-section"
        data["sections"].append(dict(data["sections"][0]))
        loaded = sections.SectionMap(data)
        self.assertTrue(any("no-such-section" in e for e in loaded.errors), loaded.errors)
        self.assertTrue(any("is twice" in e for e in loaded.errors), loaded.errors)


@unittest.skipUnless(head_history_at_least(2500), "fewer than 2500 commits of history in this checkout (a shallow clone)")
class RealHistory(unittest.TestCase):
    """The history of the commit under test (HEAD), never the live origin/main: a later merge on the remote must not turn this red."""
    @classmethod
    def setUpClass(cls):
        cls.merges = sections.git_merges(2500, ref="HEAD")

    def test_the_last_2500_merges_are_read(self):
        self.assertGreater(len(self.merges), 1500)

    def test_every_plain_title_of_the_last_2500_merges_passes_the_lint(self):
        slugs = sections.known_slugs_of(self.merges)
        bad = []
        for short, subject, _files in self.merges:
            title = sections.title_of(subject, SMAP, None, slugs)
            problems = plain_problems(title, (), slugs)
            if problems or len(title) > 70 or not title:
                bad.append((short, subject[:100], title[:80], problems))
        self.assertEqual(bad, [])

    def test_the_other_share_is_small_and_every_merge_gets_a_known_place(self):
        counts = {}
        for _short, subject, files in self.merges:
            result = sections.classify_merge(subject, files, SMAP)
            self.assertIn(result["primary"], SMAP.by_id)
            self.assertNotEqual(result["primary"], "perf")
            self.assertIn(result["how"], sections.HOWS)
            counts[result["primary"]] = counts.get(result["primary"], 0) + 1
        self.assertLess(counts.get("other", 0), 0.10 * len(self.merges))
        self.assertGreater(counts.get("held", 0), 30)

    def test_the_command_line_counts_and_replays(self):
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            self.assertEqual(sections.main(["--merges", "200", "--counts"]), 0)
        self.assertIn("other share:", out.getvalue())
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            self.assertEqual(sections.main(["--replay-titles", "100"]), 0)
        self.assertRegex(out.getvalue(), r"\d+ of \d+ titles open with a word no section knows \(\d+\.\d%\)")


class CommandLine(unittest.TestCase):
    def run_main(self, *argv):
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = sections.main(list(argv))
        return code, out.getvalue(), err.getvalue()

    def test_the_default_says_the_map_is_sound(self):
        code, out, _err = self.run_main()
        self.assertEqual(code, 0)
        self.assertIn("17 sections", out)
        self.assertIn("the map is sound", out)

    def test_area_word_prints_the_answer_and_the_three_nearest(self):
        code, out, _err = self.run_main("--area-word", "Control Panel PR 6")
        self.assertEqual((code, out.splitlines()[0]), (0, "control"))
        code, out, _err = self.run_main("--area-word", "/void_reclaimer debug grid [player]")
        self.assertEqual(out.splitlines()[0], "none")
        self.assertEqual(len(out.splitlines()[1].split(": ")[1].split(", ")), 3)

    def test_moves_from_prints_what_another_map_places_elsewhere(self):
        code, out, _err = self.run_main("--merges", "50", "--moves-from", os.path.join(HERE, "mission", "sections.json"))
        self.assertEqual(code, 0)
        self.assertEqual(out.splitlines()[0], "0 of %d merges move" % main_history(50))
        tmp = tempfile.mkdtemp()
        try:
            path = os.path.join(tmp, "map.json")
            open(path, "w").write("{oops")
            code, _out, err = self.run_main("--merges", "5", "--moves-from", path)
            self.assertEqual(code, 1)
            self.assertIn("cannot read", err)
        finally:
            shutil.rmtree(tmp, ignore_errors=True)

    def test_a_broken_map_is_refused_with_its_error(self):
        tmp = tempfile.mkdtemp()
        try:
            path = os.path.join(tmp, "map.json")
            open(path, "w").write("{oops")
            code, _out, err = self.run_main("--map", path)
            self.assertEqual(code, 1)
            self.assertIn("cannot read", err)
        finally:
            shutil.rmtree(tmp, ignore_errors=True)

    def test_the_script_runs_as_a_program(self):
        run = subprocess.run([sys.executable, "-I", os.path.join(HERE, "mission", "sections.py"), "--area-word", "Ships"],
                             capture_output=True, text=True, timeout=60)
        self.assertEqual(run.returncode, 0, run.stderr)
        self.assertEqual(run.stdout.splitlines()[0], "ships")


if __name__ == "__main__":
    unittest.main()
