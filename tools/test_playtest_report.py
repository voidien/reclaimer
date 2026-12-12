#!/usr/bin/env python3
"""Tests for playtest_report.py on small made-up recordings: python3 tools/test_playtest_report.py"""
import gzip
import json
import pathlib
import subprocess
import sys
import tempfile
import unittest
import zipfile

TOOL = pathlib.Path(__file__).resolve().parent / "playtest_report.py"
HEADER = "t_ms,tick,player,dim,x,y,z,speed_bps,top_bps,held,vessel,pullbacks,ping_ms,tps,mspt"
CLIENT_HEADER = "t_ms,player,fps,frame_ms_max,x,y,z,speed_bps,held,corrections,ping_ms"
T0 = 1_765_500_000_000
DIM = "void_reclaimer:deep_space"


def event(t, player, type_, **data):
    return json.dumps({"t": t, "tick": 0, "player": player, "type": type_, "data": data})


class Report(unittest.TestCase):
    def setUp(self):
        self.dir = tempfile.TemporaryDirectory()
        self.root = pathlib.Path(self.dir.name)
        self.rec = self.root / "20261212-200000"
        self.rec.mkdir()
        rows = [HEADER]
        # Alex flies at 5 b/s for 10 s, held from the 6th second, then snaps 40 blocks at second 10; Sam sits still with a bad ping.
        x = 0.0
        for second in range(11):
            t = T0 + second * 1000
            speed = "" if second == 0 else "5.00"
            if second == 10:
                x += 40.0
                speed = "40.00"
            elif second > 0:
                x += 5.0
            held = "1" if 6 <= second <= 9 else "0"
            vessel = "1a2b3c4d-0000-0000-0000-000000000000" if held == "1" else ""
            tps = "12.00" if second == 4 else "20.00"
            rows.append(f"{t},{second * 20},Alex,{DIM},{x:.2f},100.00,0.00,{speed},30.00,{held},{vessel},{0 if second < 7 else 2},40,{tps},8.00")
            # Kim's body is fast (top 100 b/s): a 30-block jump at second 9 is under its top speed but 20 blocks over its last second's.
            kx = second * 10.0 + (20.0 if second >= 9 else 0.0)
            rows.append(f"{t},{second * 20},Kim,{DIM},{kx:.2f},100.00,50.00,{'' if second == 0 else '30.00' if second == 9 else '10.00'},100.00,0,,0,40,{tps},8.00")
            rows.append(f"{t},{second * 20},Sam,{DIM},500.00,100.00,0.00,{'' if second == 0 else '0.00'},30.00,0,,0,{300 if second == 5 else -1 if second == 0 else 90},{tps},8.00")
        (self.rec / "samples.csv").write_text("\n".join(rows) + "\n")
        events = [
            event(T0, "", "start", by="Server"),
            event(T0 + 100, "Alex", "join", dim=DIM),
            event(T0 + 6000, "Alex", "hold", frame="1a2b", speed_bps=5.0),
            event(T0 + 6900, "Alex", "release", speed_bps=5.0),
            event(T0 + 7200, "Alex", "pullback", kind="moved_too_quickly", gap=12.5, held=False, since_let_go_ticks=6),
            event(T0 + 7900, "Alex", "pullback", kind="moved_wrongly", gap=0.4, held=True, since_let_go_ticks=-1),
            event(T0 + 8000, "Sam", "mark", text="Alex snapped, try 2", by="Sam"),
            event(T0 + 10_500, "", "stop", reason="command", rows=22),
        ]
        (self.rec / "events.jsonl").write_text("\n".join(events) + "\n" + '{"t": 1, "cut sho')

    def tearDown(self):
        self.dir.cleanup()

    def run_tool(self, *args):
        result = subprocess.run([sys.executable, str(TOOL), *map(str, args)], capture_output=True, text=True)
        self.assertEqual(0, result.returncode, result.stderr)
        return result.stdout

    def section(self, text, heading):
        start = text.index(heading)
        end = text.find("\n#", start + len(heading))
        return text[start:] if end < 0 else text[start:end]

    def test_each_player_gets_time_speed_held_and_ping(self):
        out = self.run_tool(self.rec)
        alex = self.section(out, "### Alex")
        self.assertIn("online: 11 s sampled", alex)
        self.assertIn("top 40.0 b/s", alex)
        self.assertIn("average 8.5 b/s", alex)
        self.assertIn("held: 4 s of 11", alex)
        sam = self.section(out, "### Sam")
        self.assertIn("ping: min 90 ms, p95 300 ms, max 300 ms", sam)

    def test_pull_backs_count_the_biggest_gap_and_the_ones_just_after_a_release(self):
        alex = self.section(self.run_tool(self.rec), "### Alex")
        self.assertIn("pull backs: 2 (biggest gap 12.50 blocks, 1 held, 1 within 500 ms of a release)", alex)

    def test_a_jump_the_speed_does_not_explain_is_a_snap(self):
        out = self.run_tool(self.rec)
        self.assertIn("snaps: 1 (biggest 40.0 blocks", self.section(out, "### Alex"))
        self.assertIn("snaps: none", self.section(out, "### Sam"))
        self.assertIn("snaps: 1 (biggest 30.0 blocks", self.section(out, "### Kim"))

    def test_the_server_line_finds_the_tps_dip(self):
        server = self.section(self.run_tool(self.rec), "## Server")
        self.assertIn(f"TPS: min 12.0 (at t_ms {T0 + 4000})", server)
        self.assertIn("1 s under 18", server)

    def test_a_mark_says_what_each_player_was_doing_around_it(self):
        marks = self.section(self.run_tool(self.rec), f"### t_ms {T0 + 8000}")
        self.assertIn('"Alex snapped, try 2" (by Sam)', marks)
        self.assertIn("- Alex: speed 5.0 to 40.0 b/s, held 4/8 s, vessel 1a2b3c4d", marks)
        self.assertIn("events: hold, release, pullback, pullback", marks)
        self.assertIn("- Sam: speed 0.0 to 0.0 b/s", marks)

    def test_a_recording_with_no_stop_line_says_so(self):
        lines = (self.rec / "events.jsonl").read_text().splitlines()
        (self.rec / "events.jsonl").write_text("\n".join(l for l in lines if '"stop"' not in l) + "\n")
        self.assertIn("No stop line", self.run_tool(self.rec))

    def test_client_files_give_low_fps_spikes_and_corrections_beside_the_server_pull_backs(self):
        rows = [CLIENT_HEADER]
        for second in range(11):
            fps = 20 if 2 <= second <= 5 else 60
            frame = 250 if second == 8 else 20
            rows.append(f"{T0 + second * 1000},Alex,{fps},{frame},0,100,0,5.0,0,{0 if second < 7 else 3},40")
        (self.root / "20261212-195950-client.csv").write_text("\n".join(rows) + "\n")
        (self.root / "20261212-195950-client-events.jsonl").write_text("\n".join([
            event(T0 + 7250, "Alex", "correction", gap=12.0, from_x=0.0, from_y=100.0, from_z=0.0, x=12.0, y=100.0, z=0.0, held=False),
            event(T0 + 9900, "Alex", "correction", gap=3.0),
            event(T0 + 9950, "Alex", "gforce", g=4.5, level="warn"),
            event(T0 + 8000, "Alex", "long_frame", ms=250.0),
            event(T0 + 7100, "Alex", "held", held=False, x=0.0, y=100.0, z=-3.0, vx=0.0, vy=0.0, vz=-40.0),
            # A second on (20 ticks), the server would have Alex at z -60; the client is at -45, 15 behind, at 45 b/s.
            event(T0 + 8100, "Alex", "letgo_after", ticks=20, x=0.0, y=100.0, z=-45.0, vx=0.0, vy=0.0, vz=-45.0),
            # 450 ms after the release the server has Alex at -22.5; the client is at -14, 8.5 behind.
            event(T0 + 7350, "Alex", "letgo_after", ticks=5, x=0.0, y=100.0, z=-14.0, vx=0.0, vy=0.0, vz=-50.0),
            event(T0 + 8100, "Alex", "held", held=True),
        ]) + "\n")
        # Kim's release on the server is not Alex's client's to pair.
        server = self.rec / "events.jsonl"
        # The server let Alex go at 0 100 0 carried at 50 b/s along -z: 200 ms on, it has Alex at z -10; the client is at -3, 7 behind.
        text = server.read_text().replace('"speed_bps": 5.0}}\n{"t": %d' % (T0 + 7200), '"speed_bps": 5.0, "pos": "0.00 100.00 0.00",'
                                          ' "vel": "0.00 0.00 -50.00"}}\n{"t": %d' % (T0 + 7200))
        self.assertIn('"vel"', text)
        server.write_text(event(T0 + 7000, "Kim", "release", speed_bps=1.0) + "\n" + text)
        out = self.run_tool(self.rec, self.root / "20261212-195950-client.csv", self.root / "20261212-195950-client-events.jsonl")
        client = self.section(out, "## Client 20261212-195950")
        self.assertIn("low-FPS stretches (under 30 for 3 s or more): 1", client)
        self.assertIn(f"t_ms {T0 + 2000} to {T0 + 5000} (4 s, lowest 20)", client)
        self.assertIn("frame spikes (a frame of 100 ms or more in a second): 1", client)
        self.assertIn(f"t_ms {T0 + 8000}: 250 ms", client)
        self.assertIn("corrections: 2 lines, the running count rose by 3", client)
        self.assertIn(f"t_ms {T0 + 7250}: gap 12.00; server pull back -50 ms, gap 12.50", client)
        self.assertIn(f"t_ms {T0 + 9900}: gap 3.00; no server pull back within 1000 ms", client)
        self.assertIn("1 of 2 corrections shown had a server pull back", client)
        self.assertIn("peak 4.5 g", client)
        self.assertIn("long frames (the client's own lines): 1", client)
        # The server let Alex go at 6.9 s; Alex's client saw it 200 ms later.
        self.assertIn("let-gos: 1 server release, 1 client let-go, 1 paired within 3000 ms; client minus server: median +200 ms,"
                      " min +200, max +200 (two machines' clocks)", client)
        self.assertIn(f"  - t_ms {T0 + 6900}: let go 7.0 blocks behind the server's carry (7.0 off it in all), at 40.0 b/s against the"
                      " server's 50.0; 5 ticks on, 8.5 behind at 50.0 b/s; 20 ticks on, 15.0 behind at 45.0 b/s", client)
        # A folder of client files reads the same.
        self.assertEqual(client, self.section(self.run_tool(self.rec, self.root), "## Client 20261212-195950"))
        marks = self.section(out, f"### t_ms {T0 + 8000}")
        self.assertIn("client fps 20 to 60", marks)

    def test_a_hold_the_samples_show_with_no_hold_or_release_line_is_named(self):
        rec = self.root / "20261212-220000"
        rec.mkdir()
        rows = [HEADER]
        for second in range(8):
            held = "1" if 3 <= second <= 5 else "0"
            rows.append(f"{T0 + second * 1000},{second * 20},Lee,{DIM},0.00,100.00,0.00,{'' if second == 0 else '0.00'},30.00,{held},,0,40,20.00,8.00")
        (rec / "samples.csv").write_text("\n".join(rows) + "\n")
        (rec / "events.jsonl").write_text(event(T0, "", "start", by="Server") + "\n")
        lee = self.section(self.run_tool(rec), "### Lee")
        self.assertIn("held: 3 s of 8; the samples show 1 hold begin and 1 end, the recording has 0 hold lines and 0 release lines:"
                      " a hold with no event", lee)
        # Alex's hold has its lines: nothing to say.
        alex = self.section(self.run_tool(self.rec), "### Alex")
        self.assertNotIn("a hold with no event", alex)

    def teleported(self):
        """A recording of Lee, still at 0 until a console /tp of 200 blocks at 4.5 s, a lag snap of 30 at 8 s and a correction of 25 at 10 s."""
        rec = self.root / "20261212-210000"
        rec.mkdir()
        rows = [HEADER]
        for second in range(12):
            x = 0.0 if second < 5 else 200.0 if second < 8 else 230.0 if second < 10 else 255.0
            rows.append(f"{T0 + second * 1000},{second * 20},Lee,{DIM},{x:.2f},100.00,0.00,{'' if second == 0 else '0.00'},30.00,0,,0,40,20.00,8.00")
        (rec / "samples.csv").write_text("\n".join(rows) + "\n")
        (rec / "events.jsonl").write_text("\n".join([
            event(T0, "", "start", by="Server"),
            event(T0 + 4500, "Lee", "teleport", cause="command", site="TeleportCommand.performTeleport", dim=DIM, **{"from": "0.00 100.00 0.00"},
                  to="200.00 100.00 0.00", distance=200.0),
            event(T0 + 4600, "Lee", "pullback", kind="moved_too_quickly", gap=199.0, held=False, since_let_go_ticks=-1),
            event(T0 + 7600, "Lee", "pullback", kind="moved_too_quickly", gap=30.0, held=False, since_let_go_ticks=-1),
            event(T0 + 9500, "Lee", "teleport", cause="correction", site="ServerFlightHandler.pullBack", dim=DIM, to="255.00 100.00 0.00",
                  distance=25.0),
            event(T0 + 11_500, "", "stop", reason="command", rows=12),
        ]) + "\n")
        return rec

    def test_a_snap_and_a_pull_back_that_line_up_with_a_teleport_are_listed_under_it(self):
        lee = self.section(self.run_tool(self.teleported()), "### Lee")
        self.assertIn("- snaps: 2 (biggest 30.0 blocks", lee)
        self.assertIn("; 1 more line up with a teleport", lee.split("- snaps:")[1].splitlines()[0])
        self.assertIn("pull backs: 1 (biggest gap 30.00 blocks, 0 held, 0 within 500 ms of a release); 1 more line up with a teleport", lee)
        self.assertIn("- teleports: 2 (command 1, correction 1)", lee)
        self.assertIn(f"t_ms {T0 + 4500}: command (TeleportCommand.performTeleport), 200.0 blocks to 200.00 100.00 0.00; explains 1 snap, 1 pull back", lee)
        # A correction is no deliberate move: its snap stays a snap.
        self.assertIn(f"t_ms {T0 + 9500}: correction (ServerFlightHandler.pullBack), 25.0 blocks to 255.00 100.00 0.00\n", lee + "\n")

    def test_a_sample_across_a_deliberate_teleport_sets_no_speed_but_one_across_a_correction_does(self):
        rec = self.teleported()
        rows = (rec / "samples.csv").read_text().splitlines()
        # The recorder's speed is the move since the last sample: the /tp's second reads 200 b/s, the correction's 25.
        rows[6] = rows[6].replace(",0.00,30.00,", ",200.00,30.00,")
        rows[11] = rows[11].replace(",0.00,30.00,", ",25.00,30.00,")
        rows[3] = rows[3].replace(",0.00,30.00,", ",6.00,30.00,")
        (rec / "samples.csv").write_text("\n".join(rows) + "\n")
        lee = self.section(self.run_tool(rec), "### Lee")
        self.assertIn("- speed: top 25.0 b/s, average 3.1 b/s (body's top speed 30.0 b/s); 1 sample across a teleport left out", lee)
        # A mark round the /tp reads the speeds either side of it, not the jump.
        events = (rec / "events.jsonl").read_text().splitlines()
        events.insert(1, event(T0 + 4000, "Lee", "mark", text="tp", by="Lee"))
        (rec / "events.jsonl").write_text("\n".join(events) + "\n")
        self.assertIn("- Lee: speed 0.0 to 6.0 b/s", self.section(self.run_tool(rec), f"### t_ms {T0 + 4000}"))

    def test_a_teleport_far_off_in_time_or_distance_explains_nothing(self):
        rec = self.teleported()
        text = (rec / "events.jsonl").read_text().replace('"distance": 200.0', '"distance": 90.0')
        (rec / "events.jsonl").write_text(text)
        lee = self.section(self.run_tool(rec), "### Lee")
        self.assertIn("- snaps: 3 (biggest 200.0 blocks", lee)
        self.assertIn("pull backs: 2 (biggest gap 199.00 blocks", lee)
        text = text.replace('"distance": 90.0', '"distance": 200.0').replace(f'"t": {T0 + 4600}', f'"t": {T0 + 6600}')
        (rec / "events.jsonl").write_text(text)
        lee = self.section(self.run_tool(rec), "### Lee")
        self.assertIn("pull backs: 2 (biggest gap 199.00 blocks", lee)
        self.assertIn("- snaps: 2 (biggest 30.0 blocks", lee)

    def test_a_player_s_own_marks_from_their_client_count_beside_the_server_s(self):
        """The Backslash key and /vrclient mark write to the client's events only: the Marks section and the table count them."""
        kim = self.root / "20261212-201600-Kim.zip"
        with zipfile.ZipFile(kim, "w") as z:
            for name in ("samples.csv", "events.jsonl"):
                z.write(self.rec / name, f"void_reclaimer/playtest/20261212-200000/{name}")
            z.writestr("void_reclaimer/playtest/20261212-195950-client.csv",
                       "\n".join([CLIENT_HEADER] + [f"{T0 + s * 1000},Kim,60,20,0,100,0,5.0,0,0,40" for s in range(11)]) + "\n")
            z.writestr("void_reclaimer/playtest/20261212-195950-client-events.jsonl", event(T0 + 3000, "Kim", "mark", text="the deck jumped") + "\n")
        out = self.run_tool(kim)
        row = next(l for l in self.section(out, "## At a glance").splitlines() if l.startswith("| Kim |"))
        self.assertEqual("1", row.split("|")[8].strip())  # the Marks column
        marks = out[out.index("## Marks"):]
        self.assertIn(f'### t_ms {T0 + 3000}: "the deck jumped" (by Kim)', marks)
        self.assertLess(marks.index("the deck jumped"), marks.index("Alex snapped, try 2"))  # in time with the server's own

    def test_the_join_s_own_move_to_deep_space_is_no_hint_of_an_old_build(self):
        """Every join sends the player from the Overworld to deep space in its own tick; a later change of dimension still counts."""
        events = [event(T0, "", "start", by="Server"), event(T0 + 100, "Kim", "join", dim="minecraft:overworld"),
                  event(T0 + 112, "Kim", "dimension", **{"from": "minecraft:overworld"}, to=DIM), event(T0 + 10_500, "", "stop", reason="command")]
        (self.rec / "events.jsonl").write_text("\n".join(events) + "\n")
        self.assertNotIn("No teleport lines", self.run_tool(self.rec))
        events.insert(3, event(T0 + 5000, "Kim", "dimension", **{"from": DIM}, to="void_reclaimer:ruined_earth"))
        (self.rec / "events.jsonl").write_text("\n".join(events) + "\n")
        self.assertIn("No teleport lines, but 1 pull back, respawn or dimension lines", self.run_tool(self.rec))

    def test_pull_backs_with_no_teleport_lines_warn_of_an_old_server_build(self):
        self.assertIn("No teleport lines, but 2 pull back, respawn or dimension lines", self.run_tool(self.rec))
        lines = (self.rec / "events.jsonl").read_text().splitlines()
        lines.insert(2, event(T0 + 200, "Sam", "teleport", cause="command", distance=3.0))
        (self.rec / "events.jsonl").write_text("\n".join(lines) + "\n")
        self.assertNotIn("No teleport lines", self.run_tool(self.rec))

    def test_bundles_give_the_newest_server_recording_and_each_player_s_client(self):
        client = [CLIENT_HEADER] + [f"{T0 + s * 1000},Alex,{20 if 2 <= s <= 5 else 60},20,0,100,0,5.0,0,0,40" for s in range(11)]
        kim = [CLIENT_HEADER] + [f"{T0 + s * 1000},Kim,60,{250 if s == 3 else 20},0,100,0,5.0,0,0,40" for s in range(11)]
        alex = self.root / "20261212-201500-Alex.zip"
        with zipfile.ZipFile(alex, "w") as z:
            for name in ("samples.csv", "events.jsonl"):
                z.write(self.rec / name, f"void_reclaimer/playtest/20261212-200000/{name}")
            z.writestr("void_reclaimer/playtest/20261212-195950-client.csv", "\n".join(client) + "\n")
            z.writestr("system.txt", "player: Alex\nserver: integrated\njava: 21.0.5 Eclipse\nmemory: 8192 MB max, 3000 MB in use\n"
                       "gpu: Radeon (AMD, 4.6)\nmods:\n  create 6.0.6\n  sodium 0.6.13\n  void_reclaimer 0.9.1\n")
            z.writestr("logs/latest.log", "not a recording")
            z.writestr("void_reclaimer/playtest/sub/../dotdot-client.csv", CLIENT_HEADER + "\n")
        kim_zip = self.root / "20261212-201600-Kim.zip"
        with zipfile.ZipFile(kim_zip, "w") as z:
            z.writestr("void_reclaimer/playtest/20261212-190000/events.jsonl", event(T0 - 3600_000, "", "start", by="Server") + "\n")
            z.writestr("void_reclaimer/playtest/20261212-195950-client.csv", "\n".join(kim) + "\n")
            z.writestr("system.txt", "player: Kim\nserver: remote\njava: 21.0.5 Eclipse\nmods:\n  create 6.0.6\n  void_reclaimer 0.9.0\n")
        out = self.run_tool(alex, kim_zip)
        bundles = self.section(out, "## Bundles")
        self.assertIn("- Alex (20261212-201500-Alex.zip): server integrated, java 21.0.5 Eclipse, memory 8192 MB max, 3000 MB in use, gpu Radeon (AMD, 4.6); 3 mods", bundles)
        self.assertIn("- Kim (20261212-201600-Kim.zip): server remote, java 21.0.5 Eclipse; 2 mods", bundles)
        self.assertIn("Mods not the same in all 2 bundles: 2", bundles)
        self.assertIn("- sodium: Alex 0.6.13, Kim none", bundles)
        self.assertIn("- void_reclaimer: Alex 0.9.1, Kim 0.9.0", bundles)
        self.assertNotIn("- create:", bundles)
        self.assertIn("# Play test 20261212-200000", out)
        self.assertIn("Reporting the newest of 2 server recordings in the bundles; the others: 20261212-190000", out)
        self.assertIn("## Players", out)
        self.assertIn("low-FPS stretches (under 30 for 3 s or more): 1", self.section(out, "## Client 20261212-195950 (Alex)"))
        self.assertIn("frame spikes (a frame of 100 ms or more in a second): 1", self.section(out, "## Client 20261212-195950 (Kim)"))
        self.assertNotIn("dotdot", out)  # a name with ".." in it is never unpacked
        self.assertIn("No client recording from: Sam (", self.section(out, "## At a glance"))
        # A folder given beside the bundles is the one reported.
        older = self.root / "20261212-190000"
        older.mkdir()
        (older / "events.jsonl").write_text(event(T0, "", "start", by="Server") + "\n")
        out = self.run_tool(kim_zip, older)
        self.assertIn("# Play test 20261212-190000", out)
        self.assertNotIn("Reporting the newest", out)
        self.assertIn("## Client 20261212-195950 (Kim)", out)

    def test_a_lan_host_s_two_bundles_give_the_full_recording_and_each_client_once(self):
        """A LAN host's /vrclient bundle, made while recording (cut short, its last line half written), and its server's bundle
        made on the stop hold the same recording and client file; Kim's client started in the same second as the host's."""
        samples = (self.rec / "samples.csv").read_text().splitlines()
        events = (self.rec / "events.jsonl").read_text().splitlines()[:-1]
        dev = [CLIENT_HEADER] + [f"{T0 + s * 1000},Dev,60,20,0,100,0,5.0,0,0,40" for s in range(8)]
        kim = [CLIENT_HEADER] + [f"{T0 + s * 1000},Kim,30,20,0,100,0,5.0,0,0,90" for s in range(8)]
        own = self.root / "20261212-200008-Dev.zip"
        with zipfile.ZipFile(own, "w") as z:
            z.writestr("void_reclaimer/playtest/20261212-200000/samples.csv", "\n".join(samples[:20]) + "\n" + samples[20][:9])
            z.writestr("void_reclaimer/playtest/20261212-200000/events.jsonl", "\n".join(events[:5]) + "\n")
            z.writestr("void_reclaimer/playtest/20261212-195959-client.csv", "\n".join(dev[:5]) + "\n" + dev[5][:12])
            z.writestr("system.txt", "player: Dev\nserver: integrated\nmods:\n  void_reclaimer 0.9.1\n")
        stop = self.root / "20261212-200012-server.zip"
        with zipfile.ZipFile(stop, "w") as z:
            z.writestr("void_reclaimer/playtest/20261212-200000/samples.csv", "\n".join(samples) + "\n")
            z.writestr("void_reclaimer/playtest/20261212-200000/events.jsonl", "\n".join(events) + "\n")
            z.writestr("void_reclaimer/playtest/20261212-195959-client.csv", "\n".join(dev) + "\n")
            z.writestr("system.txt", "player: Dev\nserver: integrated\nmods:\n  void_reclaimer 0.9.1\n")
        guest = self.root / "20261212-200010-Kim.zip"
        with zipfile.ZipFile(guest, "w") as z:
            z.writestr("void_reclaimer/playtest/20261212-195959-client.csv", "\n".join(kim) + "\n")
        for order in ((own, guest, stop), (stop, guest, own)):
            out = self.run_tool(*order)
            self.assertIn("33 samples of 3 players", out)
            self.assertNotIn("No stop line", out)
            self.assertEqual(1, out.count("## Client 20261212-195959 (Dev)"), out)
            self.assertNotIn("(server)", out)
            self.assertEqual(1, out.count("## Client 20261212-195959 (Kim)"), out)
            self.assertIn("8 s sampled", self.section(out, "## Client 20261212-195959 (Dev)"))

    def test_all_and_recording_report_each_session_with_its_own_clients(self):
        """A weekend: a morning session an hour before this one, each with its server recording and one client of its own."""
        early = T0 - 3600_000
        morning = [CLIENT_HEADER] + [f"{early + s * 1000},Kim,60,20,0,100,0,5.0,0,0,40" for s in range(5)]
        evening = [CLIENT_HEADER] + [f"{T0 + s * 1000},Alex,60,20,0,100,0,5.0,0,0,40" for s in range(5)]
        host = self.root / "20261212-203000-server.zip"
        with zipfile.ZipFile(host, "w") as z:
            for name in ("samples.csv", "events.jsonl"):
                z.write(self.rec / name, f"void_reclaimer/playtest/20261212-200000/{name}")
            z.writestr("void_reclaimer/playtest/20261212-190000/events.jsonl",
                       "\n".join([event(early, "", "start", by="Server"), event(early + 5000, "", "stop", reason="command", rows=0)]) + "\n")
        kim = self.root / "20261212-191000-Kim.zip"
        with zipfile.ZipFile(kim, "w") as z:
            z.writestr("void_reclaimer/playtest/20261212-185950-client.csv", "\n".join(morning) + "\n")
            z.writestr("system.txt", "player: Kim\nserver: remote\nmods:\n  void_reclaimer 0.9.1\n")
        alex = self.root / "20261212-201500-Alex.zip"
        with zipfile.ZipFile(alex, "w") as z:
            z.writestr("void_reclaimer/playtest/20261212-195950-client.csv", "\n".join(evening) + "\n")
        out = self.run_tool(host, kim, alex, "--all")
        first, second = out.split("\n---\n\n")
        self.assertIn("# Play test 20261212-190000", first)
        self.assertIn("## Client 20261212-185950 (Kim)", first)
        self.assertNotIn("(Alex)", first)
        self.assertIn("## Bundles", first)
        self.assertIn("# Play test 20261212-200000", second)
        self.assertIn("## Client 20261212-195950 (Alex)", second)
        self.assertNotIn("(Kim)", second)
        self.assertNotIn("## Bundles", second)
        self.assertNotIn("Reporting the newest", out)
        out = self.run_tool(host, kim, alex, "--recording", "20261212-190000")
        self.assertIn("# Play test 20261212-190000", out)
        self.assertNotIn("# Play test 20261212-200000", out)
        newest = self.run_tool(host, kim, alex)
        self.assertIn("# Play test 20261212-200000", newest)
        self.assertNotIn("(Kim)", newest)
        self.assertIn("`--recording STAMP` reports one, `--all` each in turn", newest)
        result = subprocess.run([sys.executable, str(TOOL), str(host), "--recording", "20261212-000000"], capture_output=True, text=True)
        self.assertEqual(2, result.returncode)
        self.assertIn("they hold: 20261212-190000, 20261212-200000", result.stderr)

    def test_problems_give_each_bundle_s_crash_reports_and_the_log_lines_naming_the_mod(self):
        crash = ("---- Minecraft Crash Report ----\n// Oops.\n\nTime: 2026-12-12 20:05:00\nDescription: Ticking entity\n\n"
                 "java.lang.NullPointerException: Cannot read field \"x\" because \"vec\" is null\n"
                 "\tat TRANSFORMER/void_reclaimer@0.9.1/com.voidreclaimer.space.hold.HeldBodies.tick(HeldBodies.java:120)\n"
                 "\tat net.minecraft.server.MinecraftServer.tickServer(MinecraftServer.java:900)\n\n"
                 "-- Head --\nThread: Server thread\nSuspected Mods: Void Reclaimer (void_reclaimer)\n"
                 "\tat com.voidreclaimer.Other.call(Other.java:1)\n")
        other = ("---- Minecraft Crash Report ----\nDescription: Rendering overlay\n\njava.lang.IllegalStateException: not ours\n"
                 "\tat net.minecraft.client.Minecraft.run(Minecraft.java:1)\n\n-- Head --\n\tat com.voidreclaimer.Later.call(Later.java:2)\n")
        log = "\n".join([
            "[20:00:01] [Server thread/INFO] [com.voidreclaimer.VoidReclaimer/]: [playtest] recording",
            "[20:00:02] [Server thread/WARN] [com.voidreclaimer.registry.SavedStacks/]: A Station Core keeps gone:part as saved",
            "[20:00:03] [Server thread/WARN] [com.voidreclaimer.registry.SavedStacks/]: A Station Core keeps gone:part as saved",
            "[20:00:04] [Render thread/WARN] [net.minecraft.client.renderer.texture.SpriteLoader/]: Texture void_reclaimer:block/helm limits mip",
            "[20:00:05] [Render thread/ERROR] [mezz.jei.Plugin/]: void_reclaimer recipe category failed",
            "[20:00:06] [Render thread/ERROR] [mezz.jei.Plugin/]: An interpreter is already registered for this: create:potion",
            "java.lang.IllegalArgumentException: someone else's",
            "\tat mezz.jei.Plugin.register(Plugin.java:26)",
            "[20:00:07] [Server thread/ERROR] [net.minecraft.server.MinecraftServer/]: Ticking failed",
            "java.lang.ArithmeticException: / by zero",
            "\tat net.minecraft.world.Level.tick(Level.java:1)",
            "\tat TRANSFORMER/void_reclaimer@0.9.1/com.voidreclaimer.ship.motion.Drift.step(Drift.java:44)",
            "[20:00:08] [Server thread/ERROR] [co.vo.VoidReclaimer/]: a short-named logger",
        ]) + "\n"
        host = self.root / "20261212-201500-server.zip"
        with zipfile.ZipFile(host, "w") as z:
            for name in ("samples.csv", "events.jsonl"):
                z.write(self.rec / name, f"void_reclaimer/playtest/20261212-200000/{name}")
            z.writestr("crash-reports/crash-2026-12-12_20.05.00-server.txt", crash)
            z.writestr("crash-reports/crash-2026-12-12_20.06.00-client.txt", other)
            z.writestr("logs/latest.log", log)
            z.writestr("system.txt", "made: 2026-12-12\nserver: dedicated\nmods:\n  void_reclaimer 0.9.1\n")
        quiet = self.root / "20261212-201600-Kim.zip"
        with zipfile.ZipFile(quiet, "w") as z:
            z.writestr("logs/latest.log", "[20:00:01] [Render thread/WARN] [mixin/]: nothing of ours\n")
        out = self.section(self.run_tool(host, quiet), "## Problems")
        # A server's system.txt names no player: its bundle is "server" in Bundles too, as here.
        self.assertIn("- server (20261212-201500-server.zip): server dedicated; 1 mods", self.section(self.run_tool(host, quiet), "## Bundles"))
        self.assertIn("- server (20261212-201500-server.zip): 2 crash reports, 5 log lines worth a look (4 kinds)", out)
        self.assertIn('  - crash crash-2026-12-12_20.05.00-server.txt: "Ticking entity"; java.lang.NullPointerException: Cannot read field '
                      '"x" because "vec" is null; suspected: Void Reclaimer (void_reclaimer); our code in the trace', out)
        self.assertIn('  - crash crash-2026-12-12_20.06.00-client.txt: "Rendering overlay"; java.lang.IllegalStateException: not ours\n', out)
        self.assertIn("  - 2x WARN [com.voidreclaimer.registry.SavedStacks/]: A Station Core keeps gone:part as saved", out)
        self.assertIn("  - 1x ERROR [mezz.jei.Plugin/]: void_reclaimer recipe category failed", out)
        self.assertIn("  - 1x java.lang.ArithmeticException: / by zero", out)
        self.assertIn("  - 1x ERROR [co.vo.VoidReclaimer/]: a short-named logger", out)
        self.assertNotIn("SpriteLoader", out)
        self.assertNotIn("create:potion", out)
        self.assertNotIn("someone else's", out)
        self.assertNotIn("INFO", out)
        self.assertIn("- Kim (20261212-201600-Kim.zip): none", out)
        clean = self.root / "20261212-201700-Sam.zip"
        with zipfile.ZipFile(clean, "w") as z:
            for name in ("samples.csv", "events.jsonl"):
                z.write(self.rec / name, f"void_reclaimer/playtest/20261212-200000/{name}")
        self.assertIn("- none in 2 bundles", self.section(self.run_tool(clean, quiet), "## Problems"))
        self.assertIn("- none in 1 bundle: ", self.section(self.run_tool(clean), "## Problems"))

    def test_at_a_glance_gives_each_player_s_numbers_of_their_section(self):
        """Kim dies once, marks once and her jump is a teleport; Sam is kicked and marked once (the fixture); the console's mark is no one's:
        the table's row agrees with each player's own section."""
        with open(self.rec / "events.jsonl", "a") as handle:
            handle.write("\n" + "\n".join([
                event(T0 + 8800, "Kim", "teleport", cause="command", site="TeleportCommand.performTeleport", dim=DIM,
                      **{"from": "80.00 100.00 50.00"}, to="110.00 100.00 50.00", distance=30.0),
                event(T0 + 9000, "Kim", "death"),
                event(T0 + 9100, "Kim", "mark", text="stutter"),
                event(T0 + 9200, "", "mark", text="from the console", by="Server"),
                event(T0 + 9500, "Sam", "leave", reason="kicked by an op"),
                event(T0 + 9600, "Sam", "leave", reason="timed out", reason_key="disconnect.timeout")]) + "\n")
        out = self.run_tool(self.rec)
        glance = self.section(out, "## At a glance")
        self.assertIn("| Alex | 0.2 min | 2 | 1 | 0 | 0 | 0 | 0 | 40 ms |", glance)
        self.assertIn("| Kim | 0.2 min | 0 | 0 | 0 | 0 | 1 | 1 | 40 ms |", glance)
        self.assertIn("| Sam | 0.2 min | 0 | 0 | 0 | 1 | 0 | 1 | 300 ms |", glance)
        self.assertIn("- snaps: none; 1 more line up with a teleport", self.section(out, "### Kim"))
        self.assertIn("- deaths: 1", self.section(out, "### Kim"))
        self.assertIn("- left: 2 (1 kick, 1 timeout)", self.section(out, "### Sam"))
        self.assertLess(out.index("## At a glance"), out.index("## Server"))
        self.assertIn("No client recording from: Alex, Kim, Sam (", glance)
        # A loose client file names its player by its rows; an empty one (0 s sampled, in Sam's bundle) names no one.
        kim = self.root / "20261212-195950-client.csv"
        kim.write_text("\n".join([CLIENT_HEADER] + [f"{T0 + s * 1000},Kim,60,20,0,100,0,5.0,0,0,40" for s in range(3)]) + "\n")
        self.assertIn("No client recording from: Alex, Sam (", self.section(self.run_tool(self.rec, kim), "## At a glance"))
        sam = self.root / "20261212-201600-Sam.zip"
        with zipfile.ZipFile(sam, "w") as z:
            for name in ("samples.csv", "events.jsonl"):
                z.write(self.rec / name, f"void_reclaimer/playtest/20261212-200000/{name}")
            z.writestr("void_reclaimer/playtest/20261212-195951-client.csv", CLIENT_HEADER + "\n")
        self.assertIn("No client recording from: Alex, Kim, Sam (", self.section(self.run_tool(sam), "## At a glance"))

    def test_problems_read_the_earlier_games_logs_a_bundle_carries(self):
        """Kim's game crashed and she bundled from the next one: the crashed game's log is a .log.gz beside a clean latest.log."""
        crashed = "\n".join([
            "[20:00:01] [Server thread/ERROR] [com.voidreclaimer.space.hold.HeldBodies/]: the deck went away under a held body",
            "java.lang.NullPointerException: no deck",
            "\tat TRANSFORMER/void_reclaimer@0.9.1/com.voidreclaimer.space.hold.HeldBodies.tick(HeldBodies.java:120)"]) + "\n"
        bundle = self.root / "20261212-201500-Kim.zip"
        with zipfile.ZipFile(bundle, "w") as z:
            for name in ("samples.csv", "events.jsonl"):
                z.write(self.rec / name, f"void_reclaimer/playtest/20261212-200000/{name}")
            z.writestr("logs/latest.log", "[20:10:00] [Render thread/INFO] [com.voidreclaimer.VoidReclaimer/]: started again\n")
            z.writestr("logs/2026-12-12-2.log.gz", gzip.compress(crashed.encode()))
            z.writestr("logs/2026-12-12-1.log.gz", b"not gzip at all")
        out = self.section(self.run_tool(bundle), "## Problems")
        self.assertIn("- Kim (20261212-201500-Kim.zip): 0 crash reports, 2 log lines worth a look (2 kinds)", out)
        self.assertIn("  - 1x ERROR [com.voidreclaimer.space.hold.HeldBodies/]: the deck went away under a held body", out)
        self.assertIn("  - 1x java.lang.NullPointerException: no deck", out)

    def test_bundles_with_no_server_recording_are_refused(self):
        bundle = self.root / "20261212-201500-Sam.zip"
        with zipfile.ZipFile(bundle, "w") as z:
            z.writestr("logs/latest.log", "x")
        result = subprocess.run([sys.executable, str(TOOL), str(bundle)], capture_output=True, text=True)
        self.assertEqual(2, result.returncode)
        self.assertIn("no server recording in the bundles", result.stderr)

    def carried_recording(self, riding_column):
        """Dev sits at a Helm whose ship flies at 18 b/s (his body's top is 10), and Lee is held on a deck that speeds up 3 b/s a second,
        then jumps 30 blocks while still held. With `riding_column` the rows end in `riding` (Dev sits down in the second second and stands up, still carried, in the last)."""
        header = HEADER + (",riding" if riding_column else "")
        rows = [header]
        dx = lx = 0.0
        for second in range(8):
            t = T0 + second * 1000
            dx += 0.0 if second == 0 else 18.0
            seat = "void_reclaimer:helm_seat" if 1 <= second <= 6 else ""
            lee_speed = 9.0 + 3.0 * second
            lx += 0.0 if second == 0 else lee_speed + (30.0 if second == 7 else 0.0)
            dev = f"{t},{second * 20},Dev,{DIM},{dx:.2f},100.00,0.00,{'' if second == 0 else '18.00'},10.00,0,,0,40,20.00,8.00"
            lee = f"{t},{second * 20},Lee,{DIM},{lx:.2f},100.00,9.00,{'' if second == 0 else f'{lee_speed:.2f}'},10.00,1,ab,0,40,20.00,8.00"
            rows += [dev + ("," + seat if riding_column else ""), lee + ("," if riding_column else "")]
        (self.rec / "samples.csv").write_text("\n".join(rows) + "\n")
        (self.rec / "events.jsonl").write_text(event(T0, "", "start", by="Server") + "\n" + event(T0 + 3000, "Lee", "crash", speed=12.0) + "\n")
        return self.run_tool(self.rec)

    def test_a_rider_s_jumps_are_carried_not_snaps(self):
        out = self.carried_recording(True)
        dev = self.section(out, "### Dev")
        self.assertIn("snaps: none", dev)
        self.assertIn("carried, not snaps: 7 (biggest 18.0 blocks; 7 riding void_reclaimer:helm_seat)", dev)

    def test_a_held_body_s_jumps_at_its_last_speed_are_carried_but_a_sudden_one_is_a_snap(self):
        lee = self.section(self.carried_recording(True), "### Lee")
        self.assertIn("snaps: 1 (biggest 60.0 blocks", lee)
        self.assertIn("carried, not snaps: 6 (biggest 27.0 blocks; 6 held, matching its last speed)", lee)

    def test_a_recording_with_no_riding_column_reads_as_before(self):
        dev = self.section(self.carried_recording(False), "### Dev")
        self.assertIn("snaps: 7 (biggest 18.0 blocks", dev)
        self.assertNotIn("carried", dev)

    def vessel_recording(self, vessel):
        """Sam stands (not held) on a deck that flies at 18 b/s (his body's top is 10), with `vessel` in each row, and jumps 30 blocks more
        in the last second."""
        rows = [HEADER]
        x = 0.0
        for second in range(8):
            t = T0 + second * 1000
            x += 0.0 if second == 0 else 18.0 + (30.0 if second == 7 else 0.0)
            rows.append(f"{t},{second * 20},Sam,{DIM},{x:.2f},100.00,0.00,{'' if second == 0 else '18.00'},10.00,0,{vessel},0,40,20.00,8.00")
        (self.rec / "samples.csv").write_text("\n".join(rows) + "\n")
        (self.rec / "events.jsonl").write_text(event(T0, "", "start", by="Server") + "\n")
        return self.section(self.run_tool(self.rec), "### Sam")

    def test_jumps_on_one_vessel_at_its_last_speed_are_carried_but_a_sudden_one_is_a_snap(self):
        sam = self.vessel_recording("1a2b3c4d-0000-0000-0000-000000000000")
        self.assertIn("snaps: 1 (biggest 48.0 blocks", sam)
        self.assertIn("carried, not snaps: 6 (biggest 18.0 blocks; 6 on a vessel, matching its last speed)", sam)

    def deck_after(self, teleport):
        """Sam stands still at 0 for 3 s, is moved 200 blocks onto a deck flying at 18 b/s (a `teleport` line when `teleport`), and rides
        it on the same vessel for 5 s more."""
        rows, x = [HEADER], 0.0
        for second in range(9):
            x += 200.0 if second == 3 else 18.0 if second > 3 else 0.0
            vessel = "1a2b3c4d-0000-0000-0000-000000000000" if second >= 3 else ""
            speed = "" if second == 0 else "200.00" if second == 3 else "18.00" if second > 3 else "0.00"
            rows.append(f"{T0 + second * 1000},{second * 20},Sam,{DIM},{x:.2f},100.00,0.00,{speed},10.00,0,{vessel},0,40,20.00,8.00")
        (self.rec / "samples.csv").write_text("\n".join(rows) + "\n")
        lines = [event(T0, "", "start", by="Server")]
        if teleport:
            lines.append(event(T0 + 2500, "Sam", "teleport", cause="command", site="TeleportCommand.performTeleport", dim=DIM,
                               to="200.00 100.00 0.00", distance=200.0))
        (self.rec / "events.jsonl").write_text("\n".join(lines) + "\n")
        return self.section(self.run_tool(self.rec), "### Sam")

    def test_one_snap_onto_a_moving_deck_does_not_make_every_later_second_a_snap(self):
        # Moved by a /tp: the jump lines up with it, and the ride after it is carried.
        sam = self.deck_after(teleport=True)
        self.assertIn("- snaps: none; 1 more line up with a teleport", sam)
        self.assertIn("carried, not snaps: 5 (biggest 18.0 blocks; 5 on a vessel, matching its last speed)", sam)
        # An unexplained jump: it and the first second after it (set against the speed before the jump) are snaps, the rest carried.
        sam = self.deck_after(teleport=False)
        self.assertIn("- snaps: 2 (biggest 200.0 blocks", sam)
        self.assertIn("carried, not snaps: 4 (biggest 18.0 blocks; 4 on a vessel, matching its last speed)", sam)

    def test_jumps_on_no_vessel_stay_snaps(self):
        sam = self.vessel_recording("")
        self.assertIn("snaps: 7 (biggest 48.0 blocks", sam)
        self.assertNotIn("carried", sam)

    def test_a_jump_between_two_vessels_is_a_snap(self):
        rows = [HEADER]
        for second in range(3):
            vessel = "aaaa" if second < 2 else "bbbb"
            rows.append(f"{T0 + second * 1000},{second * 20},Sam,{DIM},{second * 18.0:.2f},100.00,0.00,{'' if second == 0 else '18.00'},10.00,0,{vessel},0,40,20.00,8.00")
        (self.rec / "samples.csv").write_text("\n".join(rows) + "\n")
        (self.rec / "events.jsonl").write_text(event(T0, "", "start", by="Server") + "\n")
        sam = self.section(self.run_tool(self.rec), "### Sam")
        self.assertIn("snaps: 1 (biggest 18.0 blocks", sam)
        self.assertIn("carried, not snaps: 1 (biggest 18.0 blocks; 1 on a vessel, matching its last speed)", sam)

    def test_a_crash_is_counted_as_a_body_impact(self):
        lee = self.section(self.carried_recording(True), "### Lee")
        self.assertIn("- crashes (body impacts): 1", lee)
        self.assertNotIn("crashs", lee)

    def with_events(self, *extra):
        lines = (self.rec / "events.jsonl").read_text().splitlines()[:-2]
        (self.rec / "events.jsonl").write_text("\n".join(lines + list(extra)) + "\n")
        return self.run_tool(self.rec)

    def test_leaves_are_counted_by_kind_and_a_kick_stands_out_with_its_text(self):
        out = self.with_events(
            event(T0 + 3000, "Sam", "leave", reason="Disconnected", reason_key="disconnect.endOfStream"),
            event(T0 + 4000, "Sam", "leave", reason="Timed out", reason_key="disconnect.timeout"),
            event(T0 + 9000, "Sam", "leave", reason="Flying is not enabled on this server", reason_key="multiplayer.disconnect.flying"),
            event(T0 + 9500, "Kim", "leave", dim=DIM))
        sam = self.section(out, "### Sam")
        self.assertIn("- left: 3 (1 kick, 1 quit, 1 timeout)", sam)
        self.assertIn(f'  - **KICK** t_ms {T0 + 9000}: "Flying is not enabled on this server" (multiplayer.disconnect.flying)', sam)
        self.assertNotIn("Timed out", sam)
        # A leave with no reason is from an older server build: unknown, not a kick.
        self.assertIn("- left: 1 (1 unknown)", self.section(out, "### Kim"))

    def test_a_kick_by_a_mod_s_own_text_is_a_kick(self):
        sam = self.section(self.with_events(event(T0 + 9000, "Sam", "leave", reason="Kicked by an operator", reason_key="")), "### Sam")
        self.assertIn('**KICK** t_ms', sam)

    def test_grace_lines_are_summed_and_each_refused_one_sits_beside_the_nearest_pull_back(self):
        out = self.with_events(
            event(T0 + 7000, "Alex", "grace", gap=11.0, carry_bpt=1.5, slack=1.0, since_let_go_ticks=2, spared=True, why="spared"),
            event(T0 + 7150, "Alex", "grace", gap=12.5, carry_bpt=1.5, slack=1.0, since_let_go_ticks=5, spared=False, why="used_up"),
            event(T0 + 7180, "Alex", "grace", gap=17.0, carry_bpt=1.5, slack=1.0, since_let_go_ticks=5, spared=False, why="over_bound"),
            event(T0 + 9800, "Alex", "grace", gap=16.0, carry_bpt=1.5, slack=1.0, since_let_go_ticks=60, spared=False, why="out_of_window"))
        alex = self.section(out, "### Alex")
        self.assertIn("- let-go grace: asked 4, spared 1, refused 3 (out_of_window 1, over_bound 1, used_up 1)", alex)
        self.assertIn(f"  - t_ms {T0 + 7150}: used_up, gap 12.50 (carry 1.50 b/t, slack 1.00, 5 ticks after the let-go); pull back +50 ms, gap 12.50",
                      alex)
        self.assertIn(f"  - t_ms {T0 + 7180}: over_bound, gap 17.00", alex)
        self.assertIn(f"  - t_ms {T0 + 9800}: out_of_window, gap 16.00 (carry 1.50 b/t, slack 1.00, 60 ticks after the let-go); no pull back within 1000 ms",
                      alex)
        self.assertNotIn("let-go grace", self.section(out, "### Sam"))

    def test_a_grace_after_leaving_a_ship_is_counted_and_named(self):
        out = self.with_events(
            event(T0 + 7000, "Alex", "grace", gap=14.0, carry_bpt=2.8, slack=4.0, since_let_go_ticks=0, spared=True, why="spared",
                  after="let_go"),
            event(T0 + 7900, "Alex", "grace", gap=18.0, carry_bpt=2.8, slack=4.0, since_let_go_ticks=1, spared=True, why="spared",
                  after="ship_leave"),
            event(T0 + 9000, "Alex", "grace", gap=40.0, carry_bpt=2.8, slack=4.0, since_let_go_ticks=1, spared=False, why="over_bound",
                  after="ship_leave"))
        alex = self.section(out, "### Alex")
        self.assertIn("- let-go grace: asked 3, spared 2, refused 1 (over_bound 1); 2 of them on leaving a ship, 1 spared", alex)
        self.assertIn(f"  - t_ms {T0 + 9000}: over_bound, gap 40.00 (carry 2.80 b/t, slack 4.00, 1 ticks after Sable last carried it on a ship)",
                      alex)
    def test_sable_s_tracking_is_counted_and_each_release_is_checked_for_it(self):
        out = self.with_events(
            event(T0 + 5000, "Alex", "sable_track", ship="s1", pos="0 100 0"),
            # The release at 6.9 s finds Alex tracked on s1.
            event(T0 + 7000, "Alex", "sable_track", ship="", pos="0 100 5"),
            event(T0 + 8500, "Alex", "release", speed_bps=5.0),
            # Tracked on s2 500 ms after the second release: within 3000 ms.
            event(T0 + 9000, "Alex", "sable_track", ship="s2", pos="0 100 9"),
            event(T0 + 9100, "Alex", "sable_track", ship="", pos="0 100 9"),
            event(T0 + 9200, "Alex", "release", speed_bps=5.0))
        self.assertIn("- Sable tracking (server): 2 starts, 2 ends; 2 of 3 releases tracked at it or within 3000 ms after",
                      self.section(out, "### Alex"))
        self.assertNotIn("Sable tracking", self.section(out, "### Sam"))

    def test_a_client_s_sable_tracking_is_set_beside_the_server_s_releases(self):
        # Tracked 3.1 s after the server let Alex go at 6.9 s: too late to count.
        (self.root / "20261212-195950-client.csv").write_text(f"{CLIENT_HEADER}\n{T0 + 1000},Alex,60,20,0,100,0,5.0,0,0,40\n")
        (self.root / "20261212-195950-client-events.jsonl").write_text(
            event(T0 + 10_000, "Alex", "sable_track", held=False, x=0.0, y=100.0, z=0.0, ship="s1") + "\n")
        out = self.run_tool(self.rec, self.root / "20261212-195950-client.csv", self.root / "20261212-195950-client-events.jsonl")
        self.assertIn("- Sable tracking (client, two machines' clocks): 1 start, 0 ends; 0 of 1 release tracked at it or within 3000 ms after",
                      self.section(out, "## Client 20261212-195950"))

    def test_a_missing_folder_is_refused(self):
        result = subprocess.run([sys.executable, str(TOOL), str(self.root / "nope")], capture_output=True, text=True)
        self.assertEqual(2, result.returncode)
        self.assertIn("no such recording folder", result.stderr)


if __name__ == "__main__":
    unittest.main()
