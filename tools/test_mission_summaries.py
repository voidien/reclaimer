#!/usr/bin/env python3
"""tools/mission/summaries.py (mission-summary-pack, 2026-12-04): the evidence pack, the due list, the validator that keeps or refuses a
written paragraph, and the store. Everything runs on a stub snapshot, a stub agent transcript and temp folders: it reads no real
repository state and starts no server.

    python3 tools/test_mission_summaries.py
"""
import contextlib
import copy
import io
import json
import os
import shutil
import sys
import tempfile
import time
import unittest

sys.dont_write_bytecode = True
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "mission"))
import collect  # noqa: E402
import sections  # noqa: E402
import summaries  # noqa: E402
import words  # noqa: E402

SMAP = sections.load_map()
GREEN = "a" * 40
RED = "b" * 40


def merge(sha, title, day, ci="green", look=None, how="paths"):
    return {"sha": sha[:9], "time": "%sT10:00:00Z" % day, "slug": "ships-hatch-door", "title": title, "primary": "ships", "tags": [], "how": how,
            "shared_with": [], "ci": ci, "player_text": False, "look": look}


def group(rows, exact=None):
    return {"tracked": True, "exact": len(rows) if exact is None else exact, "guessed": 0, "total": len(rows), "rows": rows}


def issue(ref, title):
    return {"title": title, "text": title, "source": "known issue", "ref": ref, "how": "exact"}


def entry_of(label="Ships"):
    return {"id": "ships", "label": label, "group": "game", "cuts_across": False,
            "landed": [merge("1" * 12, "Ships, the hatch door opens in one tick", "2026-12-04", "waiting"),
                       merge("2" * 12, "Ships, a docking ring keeps its pairing", "2026-12-03", "green", "seen"),
                       merge("3" * 12, "Ships, a hull refits without a gap", "2026-12-01", "green", how="keyword")],
            "landed_7d": 3, "landed_30d": 9, "moves_30d": 0, "last_landed_at": "2026-12-04T10:00:00Z", "live": [{"tree": "reclaimer-w9", "branch": "x",
                                                                                                                  "slug": "zz-live-lane", "label": "ZZ live lane", "agents": ["a1"], "how": "paths", "shared_with": []}],
            "planned": [{"slug": "hold-frames", "title": "Held bodies keep their frames", "plan": "Plan", "plan_key": "plan-key", "order": 1,
                         "ready": True, "how": "paths", "shared_with": []}],
            "waiting_ci": 1, "verified_recent": 8, "ci_unknown": 0, "not_looked": 0, "looked_seen": 1, "other_count": 1,
            "gametests": {"ok": True, "sha": GREEN, "tests": 40, "restart_pairs": 0, "generated": 0, "classes": []},
            "doc_check": {"merges": 20, "untouched": 5, "window": 20, "limit": 14, "stale": False}, "history": None,
            "issue_trend": {"found_7d": 3, "fixed_7d": 2, "weeks": []},
            "notes": {"broken": group([issue("hatch-jam", "A hatch jams when two ships dock at once"), issue("ring-slip", "A docking ring slips under thrust")]),
                      "planned": group([{"title": "Printing a ship hull in one go", "text": "x", "source": "approved ideas", "ref": "i010", "how": "exact"}]),
                      "ideas": group([{"title": "A ship that tows another", "text": "x", "source": "approved ideas", "ref": "i020", "how": "guessed"}], exact=0),
                      "built": group([])}}


def other_entry():
    out = copy.deepcopy(entry_of("World"))
    out["id"] = "world"
    out["landed"] = [merge("4" * 12, "World, the dust cloud thins", "2026-12-02")]
    out["live"] = []
    return out


def snapshot_of():
    return {"generated": "2026-12-04T12:00:00Z",
            "sections": {"ok": True, "error": None, "tip": "f" * 40, "order": ["ships", "world"], "rev": "r",
                         "by_id": {"ships": entry_of(), "world": other_entry()}, "unplaced": [], "notes": {}},
            "pipeline": {"green": {"sha": GREEN, "time": "2026-12-04T09:00:00+0000", "last_red": None}}}


def packs_of(snap=None):
    snap = snap or snapshot_of()
    return summaries.build_packs(snap, SMAP, ["ships", "world"], words.known_slugs(snap["sections"]))


def slurp(path):
    with open(path, encoding="utf-8") as handle:
        return handle.read()


def ids_of(pack, kind=None):
    return [found["id"] for found in pack["evidence"] if kind is None or found["kind"] == kind]


def sentence(text, *cites):
    return {"text": text, "cites": list(cites)}


class Scratch(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.mkdtemp(prefix="summaries-test-")
        self.store = os.path.join(self.tmp, "store")
        self.projects = os.path.join(self.tmp, "projects")
        self.addCleanup(shutil.rmtree, self.tmp, True)

    def transcript(self, agent="agent1", model="claude-haiku-test"):
        folder = os.path.join(self.projects, "session", "subagents")
        os.makedirs(folder, exist_ok=True)
        with open(os.path.join(folder, "agent-%s.jsonl" % agent), "w", encoding="utf-8") as handle:
            handle.write(json.dumps({"type": "assistant", "timestamp": "2026-12-04T11:00:00Z",
                                     "message": {"id": "m1", "model": model, "content": [], "usage": {"output_tokens": 5}}}) + "\n")

    def store_it(self, packs, batch, agent="agent1", snap=None, now=None):
        return summaries.store_batch(batch, agent, packs, self.store, words.known_slugs((snap or snapshot_of())["sections"]),
                                     projects=self.projects, now=now)


M1 = "m:11111111"   # the newest change of the fixture
GOOD = [sentence('The newest change in Ships is "Ships, the hatch door opens in one tick", landed on 4 December 2026.', M1),
        sentence("2 known problems are open in Ships as of 4 December 2026.", "n:open_issues")]


class Pack(Scratch):
    def test_the_pack_is_the_same_each_time_and_small(self):
        first, second = packs_of(), packs_of()
        self.assertEqual(first, second)
        for pack in first.values():
            self.assertLess(summaries.size_of(pack), summaries.PACK_BYTES)
            self.assertLessEqual(len(pack["evidence"]), summaries.MAX_EVIDENCE)
        ships = first["ships"]
        self.assertEqual(ships["counts"]["open_issues"], 2)
        self.assertEqual(ships["counts"]["found_week"], 3)
        self.assertEqual(ships["as_of"], "2026-12-04")
        self.assertEqual(ships["newest_merge"], "Ships, the hatch door opens in one tick")
        self.assertEqual(ids_of(ships, "merge")[0], M1)   # newest first

    def test_a_big_section_is_cut_to_the_size_and_keeps_its_hash_honest(self):
        snap = snapshot_of()
        entry = snap["sections"]["by_id"]["ships"]
        entry["landed"] = [merge("%02d" % i * 6, "Ships, change number %d of a very long list of changes that all matter" % i, "2026-12-03") for i in range(15)]
        entry["notes"]["broken"] = group([issue("issue-%d" % i, "A problem with a fairly long plain title number %d in the ships" % i) for i in range(30)])
        pack = packs_of(snap)["ships"]
        self.assertLess(summaries.size_of(pack), summaries.PACK_BYTES)
        self.assertEqual(pack["evidence_rev"], summaries.evidence_rev(pack["evidence"]))

    def test_no_live_lane_is_in_the_pack(self):
        text = json.dumps(packs_of())
        self.assertNotIn("zz-live-lane", text)
        self.assertNotIn("ZZ live lane", text)
        self.assertNotIn("reclaimer-w9", text)

    def test_every_template_sentence_passes_the_validator_it_will_meet(self):
        snap = snapshot_of()
        pack = packs_of(snap)["ships"]
        known = words.known_slugs(snap["sections"])
        self.assertGreaterEqual(len(pack["template_sentences"]), 7)
        for each in pack["template_sentences"]:
            self.assertIsNone(summaries.validate_sentence(pack, each["text"], each["cites"], 1, known), each)
        texts = " ".join(each["text"] for each in pack["template_sentences"])
        self.assertIn("after the last full test run that passed", texts)   # the waiting one is there: a change is not through a run

    def test_a_template_the_validator_would_refuse_is_left_out(self):
        pack = dict(packs_of()["ships"], label="Healthy ships")   # a judgement word in the label: every template names the label
        self.assertEqual(summaries.templates(pack), [])

    def test_due_names_a_section_after_a_new_merge_in_it_only(self):
        snap = snapshot_of()
        packs = packs_of(snap)
        batch = {"sections": [{"section": "ships", "sentences": [dict(GOOD[1])]}, {"section": "world", "sentences": [
            sentence("3 problems in World were found in the 7 days up to 4 December 2026.", "n:found_week")]}]}
        self.transcript()
        written, refused = self.store_it(packs, batch, snap=snap)
        self.assertEqual((sorted(written), refused), (["ships", "world"], []))
        self.assertEqual(summaries.due_sections(packs, self.store), [])
        more = copy.deepcopy(snap)   # a new merge in ships
        more["sections"]["by_id"]["ships"]["landed"].insert(0, merge("9" * 12, "Ships, a new gate", "2026-12-04"))
        self.assertEqual([sid for sid, _why in summaries.due_sections(packs_of(more), self.store)], ["ships"])
        elsewhere = copy.deepcopy(snap)   # a new merge in another section
        elsewhere["sections"]["by_id"]["world"]["landed"].insert(0, merge("8" * 12, "World, a new cloud", "2026-12-04"))
        self.assertEqual([sid for sid, _why in summaries.due_sections(packs_of(elsewhere), self.store)], ["world"])
        live = copy.deepcopy(snap)   # a lane starts or ends
        live["sections"]["by_id"]["ships"]["live"] = []
        live["sections"]["by_id"]["world"]["live"] = [{"tree": "t", "branch": "b", "slug": "new-lane", "label": "New lane", "agents": [], "how": "paths", "shared_with": []}]
        self.assertEqual(summaries.due_sections(packs_of(live), self.store), [])
        counts = copy.deepcopy(snap)   # only the counts move
        counts["sections"]["by_id"]["ships"]["landed_7d"] = 99
        counts["generated"] = "2026-12-05T12:00:00Z"
        self.assertEqual(summaries.due_sections(packs_of(counts), self.store), [])

    def ships_due(self, snap):
        return [sid for sid, _why in summaries.due_sections(packs_of(snap), self.store) if sid == "ships"]

    def test_only_the_landed_problem_planned_approved_and_run_records_move_a_paragraph_out_of_date(self):
        snap = snapshot_of()
        packs = packs_of(snap)
        self.transcript()
        self.store_it(packs, {"sections": [{"section": "ships", "sentences": [dict(GOOD[1])]}]}, snap=snap)
        ideas = copy.deepcopy(snap)   # a new idea and a tired design note are not evidence of the paragraph
        ideas["sections"]["by_id"]["ships"]["notes"]["ideas"] = group([{"title": "A new idea for ships", "text": "x", "source": "approved ideas", "ref": "i777", "how": "exact"}])
        ideas["sections"]["by_id"]["ships"]["doc_check"]["stale"] = True
        self.assertEqual(self.ships_due(ideas), [])
        verified = copy.deepcopy(snap)   # a full run passed over the newest change: its status flag moved
        verified["sections"]["by_id"]["ships"]["landed"][0]["ci"] = "green"
        self.assertEqual(self.ships_due(verified), ["ships"])
        fixed = copy.deepcopy(snap)   # a problem was fixed
        fixed["sections"]["by_id"]["ships"]["notes"]["broken"] = group([issue("ring-slip", "A docking ring slips under thrust")])
        self.assertEqual(self.ships_due(fixed), ["ships"])

    def test_a_section_with_no_paragraph_is_due(self):
        self.assertEqual([sid for sid, _why in summaries.due_sections(packs_of(), self.store)], ["ships", "world"])

    def test_due_count_that_is_too_slow_prints_nothing_and_exits_0(self):
        real = collect.snapshot
        collect.snapshot = lambda *a, **k: time.sleep(1.5)
        self.addCleanup(setattr, collect, "snapshot", real)
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = summaries.main(["--store", self.store, "due", "--count", "--timeout", "0.2"])
        self.assertEqual((code, out.getvalue(), err.getvalue()), (0, "", ""))

    def test_the_default_timeout_fits_a_cold_snapshot_with_room(self):
        self.assertGreaterEqual(summaries.TIMEOUT, 2 * summaries.COLD_SNAPSHOT, "a status line's `due --count` must not always time out")

    def test_a_pack_over_the_token_limit_is_split_in_parts(self):
        packs = list(packs_of().values())
        parts = summaries.split_parts(packs, 200)
        self.assertEqual(len(parts), 2)
        self.assertEqual([pack["section"] for part in parts for pack in part], [pack["section"] for pack in packs])


class Store(Scratch):
    def setUp(self):
        super().setUp()
        self.snap = snapshot_of()
        self.packs = packs_of(self.snap)
        self.transcript()

    def refused(self, sentences, section="ships", packs=None):
        written, refused = self.store_it(packs or self.packs, {"sections": [{"section": section, "sentences": sentences}]}, snap=self.snap)
        self.assertEqual(written, [], refused)
        self.assertEqual(len(refused), 1)
        return refused[0][1]

    def test_a_correct_paragraph_is_kept_with_the_model_of_the_transcript(self):
        written, refused = self.store_it(self.packs, {"sections": [{"section": "ships", "sentences": GOOD}], "model": "forged"}, now=1796400000)
        self.assertEqual((written, refused), (["ships"], []))
        with open(os.path.join(self.store, "ships.json"), encoding="utf-8") as handle:
            stored = json.load(handle)
        self.assertEqual(stored["model"], "claude-haiku-test")
        self.assertEqual(stored["data_sha"], "f" * 12)
        self.assertEqual(stored["evidence_rev"], self.packs["ships"]["evidence_rev"])
        self.assertEqual(stored["newest_merge_title"], "Ships, the hatch door opens in one tick")
        self.assertEqual(stored["cited_values"]["n:open_issues"]["value"], 2)
        self.assertEqual(stored["cited_values"][M1]["date"], "2026-12-04")
        self.assertTrue(stored["written_at"].startswith("2026-12-0"))
        self.assertEqual(stored["pack_hash"], self.packs["ships"]["pack_hash"])

    def test_an_unknown_cite_is_refused(self):
        problem = self.refused([sentence("2 known problems are open in Ships as of 4 December 2026.", "n:open_issues", "m:deadbeef")])
        self.assertEqual(problem["rule"], "cite")

    def test_a_number_that_is_another_count_is_refused_and_says_what_the_records_say(self):
        # 9 is the number of changes landed in 30 days; the sentence calls them problems.
        problem = self.refused([sentence("9 known problems are open in Ships as of 4 December 2026.", "n:open_issues", "n:landed_30d")])
        self.assertEqual(problem["rule"], "number")
        self.assertIn("says 9, the records say 2", problem["reason"])
        self.assertIn("sentence 1", problem["reason"])

    def test_the_number_is_read_by_sentence_not_borrowed_from_another(self):
        problem = self.refused([GOOD[1], sentence("3 problems in Ships were found in the 7 days up to 4 December 2026.", "n:open_issues")])
        self.assertEqual(problem["rule"], "number")
        self.assertEqual(problem["reason"], "sentence 2 says 3, the records say 2")

    def test_tested_that_cites_a_change_not_through_a_full_run_is_refused(self):
        problem = self.refused([sentence('The change "Ships, the hatch door opens in one tick" was tested on 4 December 2026.', M1)])
        self.assertEqual(problem["rule"], "status")
        self.assertIn("tested", problem["reason"])

    def test_tested_that_cites_a_passed_run_is_kept(self):
        written, refused = self.store_it(self.packs, {"sections": [{"section": "ships", "sentences": [
            sentence("40 game tests of Ships passed in the last full test run on 4 December 2026.", "n:verified_tests", "ci:" + GREEN[:8])]}]})
        self.assertEqual((written, refused), (["ships"], []))

    def test_a_negated_status_is_refused(self):
        for text in ("Nothing is broken in Ships as of 4 December 2026, going by the list.", "Ships has no known problems as of 4 December 2026 at all.",
                     "The hatch jam isn't a problem in Ships as of 4 December 2026, it seems."):
            problem = self.refused([sentence(text, "ki:hatch-jam")])
            self.assertEqual(problem["rule"], "negated", text)

    def test_a_time_that_will_go_stale_is_refused(self):
        for text in ("Ships had 3 changes land this week, which is a lot of changes for it.", "Ships has 3 changes landed in the 7 days up to 4 December 2026 and now it is quiet.",
                     "Three changes landed in Ships yesterday, going by the work on the hatch door."):
            problem = self.refused([sentence(text, "n:landed_7d")])
            self.assertEqual(problem["rule"], "time", text)

    def test_a_judgement_or_a_quantity_is_refused(self):
        for text in ("Ships is healthy as of 4 December 2026, with 3 changes landed in the 7 days before.",
                     "Most of the changes in Ships were looked at, with 3 landed in the 7 days up to 4 December 2026."):
            problem = self.refused([sentence(text, "n:landed_7d")])
            self.assertEqual(problem["rule"], "words", text)

    def test_a_slug_a_path_or_a_percent_is_refused(self):
        problem = self.refused([sentence("The change ships-hatch-door landed in Ships on 4 December 2026 after the hatch work.", M1)])
        self.assertEqual(problem["rule"], "plain")
        problem = self.refused([sentence("Ships had 3 changes landed in the 7 days up to 4 December 2026, 30% of the month.", "n:landed_7d")])
        self.assertEqual(problem["rule"], "percent")

    def test_a_date_no_cited_record_has_is_refused(self):
        problem = self.refused([sentence("The change landed in Ships on 2 December 2026 after a long pause in the work.", M1)])
        self.assertEqual(problem["rule"], "date")
        written, refused = self.store_it(self.packs, {"sections": [{"section": "ships", "sentences": [
            sentence("The change landed in Ships on 2026-12-04 after a long pause in the work.", M1)]}]})
        self.assertEqual((written, refused), (["ships"], []))

    def test_a_fifth_sentence_or_a_short_or_uncited_one_is_refused(self):
        problem = self.refused([GOOD[1]] * 5)
        self.assertEqual(problem["rule"], "shape")
        self.assertEqual(self.refused([sentence("Too short.", "n:open_issues")])["rule"], "shape")
        self.assertEqual(self.refused([sentence("2 known problems are open in Ships as of 4 December 2026.")])["rule"], "shape")
        self.assertEqual(self.refused([])["rule"], "shape")

    def test_a_missing_transcript_refuses_with_no_record_of_who_wrote_it(self):
        written, refused = self.store_it(self.packs, {"sections": [{"section": "ships", "sentences": GOOD}]}, agent="agent404")
        self.assertEqual(written, [])
        self.assertIn("no record of who wrote it", refused[0][1]["reason"])
        self.assertEqual(sorted(os.listdir(self.store)), ["refusals.jsonl"])

    def test_a_refusal_writes_only_the_log_and_keeps_the_old_paragraph(self):
        self.store_it(self.packs, {"sections": [{"section": "ships", "sentences": GOOD}]})
        path = os.path.join(self.store, "ships.json")
        before = slurp(path)
        self.refused([sentence("Ships is healthy as of 4 December 2026, with 3 changes landed in the 7 days before.", "n:landed_7d")])
        self.assertEqual(slurp(path), before)
        self.assertEqual(sorted(os.listdir(self.store)), ["refusals.jsonl", "ships.json"])
        line = json.loads(slurp(os.path.join(self.store, "refusals.jsonl")).splitlines()[-1])
        self.assertEqual((line["section"], line["rule"]), ("ships", "words"))
        self.assertIn("healthy", line["sentence"])
        self.assertTrue(line["reason"])

    def test_one_bad_section_does_not_keep_a_good_one_out(self):
        batch = {"sections": [{"section": "ships", "sentences": GOOD},
                              {"section": "world", "sentences": [sentence("World is healthy as of 4 December 2026, with 3 landed in the 7 days.", "n:landed_7d")]}]}
        written, refused = self.store_it(self.packs, batch)
        self.assertEqual(written, ["ships"])
        self.assertEqual([sid for sid, _problem in refused], ["world"])

    def test_the_write_is_atomic_and_a_crash_leaves_the_old_file(self):
        self.store_it(self.packs, {"sections": [{"section": "ships", "sentences": GOOD}]})
        path = os.path.join(self.store, "ships.json")
        before = slurp(path)
        real = os.replace

        def crash(source, target):
            if target == path:
                raise OSError("disk went away")
            return real(source, target)

        summaries.os.replace = crash
        try:
            with self.assertRaises(OSError):
                self.store_it(self.packs, {"sections": [{"section": "ships", "sentences": [GOOD[1]]}]})
        finally:
            summaries.os.replace = real
        self.assertEqual(slurp(path), before)
        self.assertEqual([name for name in os.listdir(self.store) if ".tmp" in name], [])

    def test_the_last_three_versions_are_kept(self):
        for number in range(5):
            self.store_it(self.packs, {"sections": [{"section": "ships", "sentences": [
                sentence("%d known problems are open in Ships as of 4 December 2026." % 2, "n:open_issues")]}]}, now=1796400000 + number * 3600)
        names = sorted(name for name in os.listdir(self.store) if name.startswith("ships"))
        self.assertEqual(names, ["ships.json", "ships.json.1", "ships.json.2", "ships.json.3"])
        newest = json.loads(slurp(os.path.join(self.store, "ships.json")))["written_at"]
        older = json.loads(slurp(os.path.join(self.store, "ships.json.1")))["written_at"]
        self.assertGreater(newest, older)

    def test_the_refusal_log_is_capped(self):
        for number in range(summaries.MAX_REFUSALS + 12):
            summaries.log_refusal(self.store, "ships", {"rule": "words", "reason": "r%d" % number, "sentence": "s"})
        lines = slurp(os.path.join(self.store, "refusals.jsonl")).splitlines()
        self.assertEqual(len(lines), summaries.MAX_REFUSALS)
        self.assertEqual(json.loads(lines[-1])["reason"], "r%d" % (summaries.MAX_REFUSALS + 11))

    def test_refusals_are_counted_by_rule_over_30_days(self):
        now = 1796400000
        summaries.log_refusal(self.store, "ships", {"rule": "words", "reason": "r", "sentence": "s"}, now)
        summaries.log_refusal(self.store, "ships", {"rule": "words", "reason": "r", "sentence": "s"}, now - 86400)
        summaries.log_refusal(self.store, "ships", {"rule": "time", "reason": "r", "sentence": "s"}, now)
        summaries.log_refusal(self.store, "ships", {"rule": "time", "reason": "r", "sentence": "s"}, now - 40 * 86400)
        self.assertEqual(summaries.refusal_counts(self.store, now=now), {"words": 2, "time": 1})

    def test_check_flags_a_paragraph_whose_cited_problem_is_gone_or_whose_records_moved(self):
        self.store_it(self.packs, {"sections": [{"section": "ships", "sentences": [
            sentence('The problem "A hatch jams when two ships dock at once" is open in Ships as of 4 December 2026.', "ki:hatch-jam", "n:open_issues")]}]})
        known = words.known_slugs(self.snap["sections"])
        self.assertEqual(summaries.check_stored(self.packs, self.store, known), [("ships", "ok", "")])
        gone = copy.deepcopy(self.snap)
        gone["sections"]["by_id"]["ships"]["notes"]["broken"] = group([issue("ring-slip", "A docking ring slips under thrust")])
        found = summaries.check_stored(packs_of(gone), self.store, known)
        self.assertEqual(found[0][:2], ("ships", "refused"))
        self.assertIn("ki:hatch-jam", found[0][2])
        moved = copy.deepcopy(self.snap)
        moved["sections"]["by_id"]["ships"]["landed"].insert(0, merge("9" * 12, "Ships, a new gate", "2026-12-04"))
        self.assertEqual(summaries.check_stored(packs_of(moved), self.store, known)[0][:2], ("ships", "out of date"))


class CommandLine(Scratch):
    def run_cli(self, *args):
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = summaries.main(list(args))
        return code, out.getvalue(), err.getvalue()

    def test_pack_store_due_check_and_refusals_end_to_end(self):
        path = os.path.join(self.tmp, "snap.json")
        with open(path, "w", encoding="utf-8") as handle:
            json.dump(snapshot_of(), handle)
        base = ["--snapshot", path, "--store", self.store]
        code, out, _err = self.run_cli(*base, "due")
        self.assertEqual(code, 0)
        self.assertIn("Ships: no paragraph yet", out)
        code, out, _err = self.run_cli(*base, "pack", "--due")
        packs = json.loads(out)["packs"]
        self.assertEqual(sorted(pack["section"] for pack in packs), ["ships", "world"])
        batch = os.path.join(self.tmp, "batch.json")
        with open(batch, "w", encoding="utf-8") as handle:
            json.dump({"sections": [{"section": "ships", "sentences": GOOD}]}, handle)
        real = summaries.writer_model
        summaries.writer_model = lambda agent, repo=None, projects=None: "claude-haiku-test" if agent == "good" else None
        self.addCleanup(setattr, summaries, "writer_model", real)
        code, out, err = self.run_cli(*base, "store", "--batch", batch, "--agent", "unknown")
        self.assertEqual(code, 1)
        self.assertIn("no record of who wrote it", err)
        code, out, err = self.run_cli(*base, "store", "--batch", batch, "--agent", "good")
        self.assertEqual((code, out.strip()), (0, "kept Ships"))
        code, out, _err = self.run_cli(*base, "due", "--count")
        self.assertEqual(out.strip(), "1")
        code, out, _err = self.run_cli(*base, "check")
        self.assertEqual((code, out.strip()), (0, "Ships: ok"))
        code, out, _err = self.run_cli(*base, "refusals", "--by-rule")
        self.assertEqual(out.strip(), "writer: 1")

    def test_pack_of_an_unknown_section_says_the_sections(self):
        path = os.path.join(self.tmp, "snap.json")
        with open(path, "w", encoding="utf-8") as handle:
            json.dump(snapshot_of(), handle)
        code, _out, err = self.run_cli("--snapshot", path, "--store", self.store, "pack", "--section", "nope")
        self.assertEqual(code, 2)
        self.assertIn("ships", err)


if __name__ == "__main__":
    unittest.main()
