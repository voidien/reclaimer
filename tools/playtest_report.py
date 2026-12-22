#!/usr/bin/env python3
"""Sums up a play-test recording as Markdown (playtest-report, 2026-12-11).

    python3 tools/playtest_report.py DIR [CLIENT_FILES...]
    python3 tools/playtest_report.py BUNDLE.zip... [--all | --recording STAMP] [DIR] [CLIENT_FILES...]

DIR is a folder `/void_reclaimer debug record` wrote (`samples.csv`, `events.jsonl`; `debug/PlaytestRecorder`). CLIENT_FILES are the
client recorder's files (`<YYYYMMDD-HHMMSS>-client.csv` and `<YYYYMMDD-HHMMSS>-client-events.jsonl`), or folders holding them; every file
is lined up with the server's by its `t_ms`. Prints, per player: time online, top and average speed (a sample whose second holds a deliberate teleport left out), time held, pull backs (count,
biggest gap, how many within half a second of a release), snaps (a jump of over 8 blocks between two samples that the body's speed does
not explain; one made riding something, or held or on one vessel at both samples with its gap the vessel's last speed, is counted as carried instead), teleports (the server's own deliberate moves: a command, a debug scene, a portal, a respawn, a hold; a snap and a pull back
that line up with one, in time and in distance, are listed under it and left out of the snaps and pull backs), ping and the server's TPS; the let-go grace's decisions (asked, spared, refused by why, each refused one beside the nearest pull back);
each leave by kind, kicks standing out with the text the player read; each mark with what every player was doing 5 s either side; and for client files the low-FPS
stretches, frame spikes and corrections, each correction set beside the server's nearest pull back, and each server release
beside the client's own let-go, with how much later the client saw it.
A player whose samples show more holds beginning or ending than the recording's hold and release lines is told so: a hold with no event.

BUNDLE.zip is a zip `/vrclient record bundle` wrote (`<stamp>-<player>.zip`, or a server's `<stamp>-server.zip`): the whole weekend's
files can be given as they came in. Each bundle's `void_reclaimer/playtest/` is read: its server recordings (a LAN host's, or the
server's own) and its client files, each client headed with the bundle's player. With no DIR the newest server recording found in the
bundles is the one reported (the same recording in two bundles counts once); the others are named at the top. `--recording STAMP`
reports that one instead, and `--all` reports each in turn, oldest first, split by `---`. Beside a server recording go only the client
files whose times overlap it, so a weekend's other sessions stay out of it. A "Bundles" section
gives each bundle's player, server kind, Java, memory and GPU from its `system.txt`, and every mod whose version is not the same in all of
them (a tester on an older jar of ours shows there; a mod one bundle lacks reads "none", as client-only mods do on a server). A "Problems" section gives each bundle's crash reports (description, exception, Suspected Mods,
whether our code is in the first trace) and the lines of its logs (latest.log and any earlier logs/*.log.gz) worth a look, counted: ERROR or FATAL lines naming the mod,
WARN or worse from its own loggers, and exceptions whose trace runs through com.voidreclaimer.
An "At a glance" table under the heading gives one row a player, the numbers of the player's own section, to compare them first.
Under it, "No client recording from:" names the players on the server's recording whose client recording no file or bundle holds.
"""
import collections
import csv
import gzip
import json
import math
import pathlib
import re
import shutil
import sys
import tempfile
import zipfile

SNAP_BLOCKS = 8.0
# How snaps() names a carried jump that was not made riding something.
CARRIED_BY = {"held": "held, matching its last speed", "vessel": "on a vessel, matching its last speed"}
NEAR_RELEASE_MS = 500
MARK_WINDOW_MS = 5000
LOW_FPS = 30.0
LOW_FPS_SECONDS = 3
SPIKE_MS = 100.0
MATCH_MS = 1000
# A server release and the client's own let-go (its held line turning false) this close are one let-go.
LETGO_MS = 3000
TELEPORT_MS = 1000
TELEPORT_SHARE = 0.1
# A teleport of these causes is a correction, not a deliberate move: it explains nothing away.
NOT_EXCUSED = ("correction",)


def number(text):
    """A CSV field as a float, or None when empty or not a number."""
    if text is None or text == "":
        return None
    try:
        value = float(text)
    except ValueError:
        return None
    return value if math.isfinite(value) else None


def read_csv(path):
    with open(path, newline="", encoding="utf-8") as handle:
        return list(csv.DictReader(handle))


def read_jsonl(path):
    lines = []
    with open(path, encoding="utf-8") as handle:
        for raw in handle:
            raw = raw.strip()
            if not raw:
                continue
            try:
                lines.append(json.loads(raw))
            except json.JSONDecodeError:
                # A crash can cut the last line short: the rest is still worth reading.
                continue
    return lines


def percentile(values, share):
    """The nearest-rank percentile of `values` (0 < share <= 1), or None for none."""
    if not values:
        return None
    ordered = sorted(values)
    rank = max(1, math.ceil(share * len(ordered)))
    return ordered[rank - 1]


def fmt(value, places=1):
    return "-" if value is None else f"{value:.{places}f}"


def by_player(rows):
    players = {}
    for row in rows:
        players.setdefault(row.get("player", ""), []).append(row)
    for list_ in players.values():
        list_.sort(key=lambda row: int(row["t_ms"]))
    return players


def snaps(rows, moves=()):
    """Jumps of over SNAP_BLOCKS between two samples in one dimension that neither the body's top speed nor its last speed explain.
    Returns (snaps, carried): a jump made while riding something (the `riding` column, at either sample), or held at both samples, or
    on the same vessel at both (the `vessel` column: a pilot's Helm, a deck stood on) with its gap within SNAP_BLOCKS of the last
    second's speed, is the vessel's motion, not the body's, and goes to `carried` instead.
    A recording from before the `riding` column reads it as riding nothing."""
    found, carried = [], []
    # The speed a jump is set against: the last second's, or after a snap the second's before it (a snap's own speed explains nothing),
    # for one pair only: a second snap in a row is set against its own last second, so one snap (a /tp onto a moving deck) never makes
    # every later second of a fast ride a snap against the speed from before it. After a deliberate teleport (`moves`: their t_ms) the
    # speed before means nothing at the new place: the next pair has none, and is judged by the body's top speed alone.
    expected, carried_over = None, False
    moves = sorted(moves)
    for before, after in zip(rows, rows[1:]):
        if before["dim"] != after["dim"]:
            expected, carried_over = None, False
            continue
        after_snap = bool(found) and found[-1]["t_ms"] == int(before["t_ms"])
        if after_snap and found[-1].get("teleport"):
            expected, carried_over = None, False
        elif after_snap and not carried_over:
            carried_over = True
        else:
            expected, carried_over = number(before.get("speed_bps")), False
        seconds = (int(after["t_ms"]) - int(before["t_ms"])) / 1000.0
        if seconds <= 0:
            continue
        gap = math.dist([float(before[k]) for k in "xyz"], [float(after[k]) for k in "xyz"])
        if gap <= SNAP_BLOCKS:
            continue
        top = number(after.get("top_bps"))
        too_fast = top is not None and gap > top * seconds * 1.1
        sudden = expected is not None and abs(gap - expected * seconds) > SNAP_BLOCKS
        if too_fast or sudden:
            teleported = any(int(before["t_ms"]) < m <= int(after["t_ms"]) for m in moves)
            move = {"t_ms": int(after["t_ms"]), "from_ms": int(before["t_ms"]), "gap": gap, "held": after.get("held") == "1",
                    "expected": expected or 0.0, "seconds": seconds, "teleport": teleported}
            riding = after.get("riding") or before.get("riding") or ""
            if riding:
                carried.append(dict(move, by=riding))
            elif before.get("held") == "1" and after.get("held") == "1" and not sudden:
                carried.append(dict(move, by="held"))
            elif before.get("vessel") and before.get("vessel") == after.get("vessel") and not sudden:
                carried.append(dict(move, by="vessel"))
            else:
                found.append(move)
    return found, carried


def teleports(events, player):
    """The server's deliberate moves of `player` (`teleport` lines), oldest first."""
    found = []
    for e in events:
        if e.get("type") != "teleport" or e.get("player") != player:
            continue
        data = e.get("data", {})
        distance = data.get("distance")
        found.append({"t": e["t"], "cause": data.get("cause", "other"), "site": data.get("site", ""), "to": data.get("to", ""),
                      "distance": float(distance) if isinstance(distance, (int, float)) else None, "snaps": [], "pullbacks": []})
    return sorted(found, key=lambda tp: tp["t"])


def deliberate(tps):
    """The t_ms of the deliberate teleports among `tps` (every cause but those in NOT_EXCUSED)."""
    return [tp["t"] for tp in tps if tp["cause"] not in NOT_EXCUSED]


def moved_speeds(rows, tps):
    """The samples' speeds, less those whose second holds a deliberate teleport (one not in NOT_EXCUSED): a /tp or a scene's move reads
    as thousands of blocks a second for that sample and would set the top and the average. Returns (speeds, left_out)."""
    moves = deliberate(tps)
    speeds, left_out, last = [], 0, None
    for row in rows:
        t = int(row["t_ms"])
        speed = number(row.get("speed_bps"))
        if speed is not None:
            if last is not None and any(last < m <= t for m in moves):
                left_out += 1
            else:
                speeds.append(speed)
        last = t
    return speeds, left_out


def near_distance(gap, distance, extra=0.0):
    """Whether a jump of `gap` blocks is the teleport's `distance`, give or take a snap's size, a tenth of it and `extra`."""
    return distance is not None and abs(gap - distance) <= SNAP_BLOCKS + TELEPORT_SHARE * distance + extra


def line_up(found, pullbacks, tps):
    """Hangs each snap and pull back that a teleport explains (within TELEPORT_MS of it, the gap its distance) on the nearest such teleport.
    Returns the snaps and pull backs left."""
    excusing = [tp for tp in tps if tp["cause"] not in NOT_EXCUSED]
    snaps_left = []
    for snap in found:
        fits = [tp for tp in excusing if snap["from_ms"] - TELEPORT_MS <= tp["t"] <= snap["t_ms"] + TELEPORT_MS
                and near_distance(snap["gap"], tp["distance"], snap["expected"] * snap["seconds"])]
        if fits:
            min(fits, key=lambda tp: abs(tp["t"] - snap["t_ms"]))["snaps"].append(snap)
        else:
            snaps_left.append(snap)
    pullbacks_left = []
    for pb in pullbacks:
        gap = pb.get("data", {}).get("gap")
        fits = [tp for tp in excusing if abs(pb["t"] - tp["t"]) <= TELEPORT_MS and isinstance(gap, (int, float)) and near_distance(gap, tp["distance"])]
        if fits:
            min(fits, key=lambda tp: abs(tp["t"] - pb["t"]))["pullbacks"].append(pb)
        else:
            pullbacks_left.append(pb)
    return snaps_left, pullbacks_left


def pullback_stats(events, player, pullbacks=None):
    if pullbacks is None:
        pullbacks = [e for e in events if e.get("type") == "pullback" and e.get("player") == player]
    releases = [e["t"] for e in events if e.get("type") == "release" and e.get("player") == player]
    gaps = [g for g in (e.get("data", {}).get("gap") for e in pullbacks) if isinstance(g, (int, float))]
    near = sum(1 for e in pullbacks if any(0 <= e["t"] - r <= NEAR_RELEASE_MS for r in releases))
    held = sum(1 for e in pullbacks if e.get("data", {}).get("held") is True)
    return {"count": len(pullbacks), "biggest": max(gaps) if gaps else None, "near_release": near, "held": held}


# A leave's reason key (`reason_key`, vanilla's translation key) by the kind of leave; any other key, or a reason with no key (a mod's
# literal text), is a kick. A leave with no reason is from a build before record-kicks-grace (2026-12-11).
LEAVE_KINDS = {
    "disconnect.endOfStream": "quit", "disconnect.disconnected": "quit", "disconnect.quitting": "quit",
    "multiplayer.disconnect.generic": "quit", "disconnect.timeout": "timeout", "disconnect.genericReason": "error",
    "multiplayer.disconnect.invalid_packet": "error", "multiplayer.disconnect.server_shutdown": "server stop",
}


def leave_kind(data):
    """A leave line's kind: quit, timeout, error, server stop, kick, or unknown (no reason written)."""
    if "reason" not in data:
        return "unknown"
    return LEAVE_KINDS.get(data.get("reason_key") or "", "kick")


def leave_lines(events, player):
    """The player's leaves: a count by kind, then each kick (and error) with its text, kicks first."""
    leaves = [e for e in events if e.get("type") == "leave" and e.get("player") == player]
    if not leaves:
        return []
    kinds = {}
    for e in leaves:
        kind = leave_kind(e.get("data", {}))
        kinds[kind] = kinds.get(kind, 0) + 1
    out = [f"- left: {len(leaves)} ({', '.join(f'{n} {k}' for k, n in sorted(kinds.items()))})"]
    shown = [e for e in leaves if leave_kind(e.get("data", {})) in ("kick", "error")]
    for e in sorted(shown, key=lambda e: (leave_kind(e["data"]) != "kick", e["t"])):
        data = e["data"]
        out.append(f"  - **{leave_kind(data).upper()}** t_ms {e['t']}: \"{data.get('reason', '')}\"" + (f" ({data['reason_key']})" if data.get("reason_key") else ""))
    return out


GRACE_SHOWN = 10


def grace_lines(events, player):
    """The let-go grace's decisions on the player's too-quick packets (`grace` lines): asked, spared, refused by why, and each refused
    one set beside the nearest pull back of the player within MATCH_MS."""
    asked = [e for e in events if e.get("type") == "grace" and e.get("player") == player]
    if not asked:
        return []
    refused = [e for e in asked if e.get("data", {}).get("spared") is not True]
    whys = {}
    for e in refused:
        why = e.get("data", {}).get("why", "?")
        whys[why] = whys.get(why, 0) + 1
    # A grace opened by Sable's last tick carrying the player on a ship (`after` ship_leave) rather than by a let-go.
    left = [e for e in asked if e.get("data", {}).get("after") == "ship_leave"]
    left_spared = sum(1 for e in left if e.get("data", {}).get("spared") is True)
    out = [f"- let-go grace: asked {len(asked)}, spared {len(asked) - len(refused)}"
           + (f", refused {len(refused)} ({', '.join(f'{w} {n}' for w, n in sorted(whys.items()))})" if refused else "")
           + (f"; {len(left)} of them on leaving a ship, {left_spared} spared" if left else "")]
    pullbacks = [e for e in events if e.get("type") == "pullback" and e.get("player") == player]
    for e in refused[:GRACE_SHOWN]:
        data = e.get("data", {})
        line = (f"  - t_ms {e['t']}: {data.get('why', '?')}, gap {fmt(data.get('gap'), 2)} (carry {fmt(data.get('carry_bpt'), 2)} b/t,"
                f" slack {fmt(data.get('slack'), 2)}, {data.get('since_let_go_ticks', '-')} ticks after "
                + ("Sable last carried it on a ship)" if data.get("after") == "ship_leave" else "the let-go)"))
        near = [p for p in pullbacks if abs(p["t"] - e["t"]) <= MATCH_MS]
        if near:
            best = min(near, key=lambda p: abs(p["t"] - e["t"]))
            line += f"; pull back {best['t'] - e['t']:+d} ms, gap {fmt(best.get('data', {}).get('gap'), 2)}"
        else:
            line += f"; no pull back within {MATCH_MS} ms"
        out.append(line)
    if len(refused) > GRACE_SHOWN:
        out.append(f"  - {len(refused) - GRACE_SHOWN} more refused")
    return out


def track_lines(tracks, releases, whose):
    """Sable's tracking of the player on a ship (`sable_track` lines, record-sable-track): starts and ends, and how many releases found
    the player tracked at the release or within LETGO_MS after (the ship-leave grace needs that). No lines: none written, or older."""
    tracks = sorted(tracks, key=lambda e: e["t"])
    if not tracks:
        return []
    starts = [e for e in tracks if e.get("data", {}).get("ship")]
    line = f"- Sable tracking ({whose}): {plural(len(starts), 'start')}, {plural(len(tracks) - len(starts), 'end')}"
    if releases:
        def tracked(release):
            before = [e for e in tracks if e["t"] <= release["t"]]
            return bool(before and before[-1].get("data", {}).get("ship")) or any(
                0 <= e["t"] - release["t"] <= LETGO_MS for e in starts)
        line += f"; {sum(1 for r in releases if tracked(r))} of {plural(len(releases), 'release')} tracked at it or within {LETGO_MS} ms after"
    return [line]


# The per-player event counts: a crash line is a body's impact (`debug record`'s `crash`), not the game's.
EVENT_COUNTS = {"death": "deaths", "crash": "crashes (body impacts)"}


def plural(count, word):
    return f"{count} {word}" + ("" if count == 1 else "s")


def unrecorded_holds(rows, events, name):
    """Holds the samples show beginning or ending, one second to the next, past the recording's hold and release lines: a hold that posts no
    BodyHoldEvent (debug hold does not), whose let-go the report cannot time."""
    flags = [r.get("held") == "1" for r in rows]
    began = sum(1 for a, b in zip(flags, flags[1:]) if b and not a)
    ended = sum(1 for a, b in zip(flags, flags[1:]) if a and not b)
    holds = sum(1 for e in events if e.get("type") == "hold" and e.get("player") == name)
    releases = sum(1 for e in events if e.get("type") == "release" and e.get("player") == name)
    if began <= holds and ended <= releases:
        return ""
    return (f"; the samples show {plural(began, 'hold')} begin and {ended} end, the recording has {plural(holds, 'hold line')} and"
            f" {plural(releases, 'release line')}: a hold with no event (`debug hold` posts none; else a hold path to look into)")


def player_section(name, rows, events):
    out = [f"### {name or '(no name)'}"]
    pings = [p for p in (number(r.get("ping_ms")) for r in rows) if p is not None and p >= 0]
    held = sum(1 for r in rows if r.get("held") == "1")
    first, last = int(rows[0]["t_ms"]), int(rows[-1]["t_ms"])
    tops = [t for t in (number(r.get("top_bps")) for r in rows) if t is not None]
    tps = teleports(events, name)
    speeds, teleported = moved_speeds(rows, tps)
    all_snaps, carried = snaps(rows, deliberate(tps))
    all_pullbacks = [e for e in events if e.get("type") == "pullback" and e.get("player") == name]
    found, pullbacks = line_up(all_snaps, all_pullbacks, tps)
    pb = pullback_stats(events, name, pullbacks)
    dims = sorted({r["dim"] for r in rows})
    out.append(f"- online: {len(rows)} s sampled, {fmt((last - first) / 60000.0)} min from first to last sample; dimensions: {', '.join(dims)}")
    out.append(f"- speed: top {fmt(max(speeds) if speeds else None)} b/s, average {fmt(sum(speeds) / len(speeds) if speeds else None)} b/s"
               f" (body's top speed {fmt(max(tops) if tops else None)} b/s)"
               + (f"; {plural(teleported, 'sample')} across a teleport left out" if teleported else ""))
    out.append(f"- held: {held} s of {len(rows)}" + unrecorded_holds(rows, events, name))
    out.append(f"- pull backs: {pb['count']} (biggest gap {fmt(pb['biggest'], 2)} blocks, {pb['held']} held,"
               f" {pb['near_release']} within {NEAR_RELEASE_MS} ms of a release)"
               + (f"; {len(all_pullbacks) - len(pullbacks)} more line up with a teleport" if len(pullbacks) < len(all_pullbacks) else ""))
    excused = f"; {len(all_snaps) - len(found)} more line up with a teleport" if len(found) < len(all_snaps) else ""
    if found:
        biggest = max(found, key=lambda s: s["gap"])
        out.append(f"- snaps: {len(found)} (biggest {fmt(biggest['gap'])} blocks at t_ms {biggest['t_ms']}, {sum(1 for s in found if s['held'])} held)"
                   + excused)
    else:
        out.append("- snaps: none" + excused)
    if carried:
        kinds = {}
        for move in carried:
            kinds[move["by"]] = kinds.get(move["by"], 0) + 1
        out.append(f"- carried, not snaps: {len(carried)} (biggest {fmt(max(m['gap'] for m in carried))} blocks; "
                   + ", ".join(f"{n} {CARRIED_BY.get(by) or 'riding ' + by}" for by, n in sorted(kinds.items()))
                   + ")")
    if tps:
        causes = {}
        for tp in tps:
            causes[tp["cause"]] = causes.get(tp["cause"], 0) + 1
        out.append(f"- teleports: {len(tps)} ({', '.join(f'{c} {n}' for c, n in sorted(causes.items()))})")
        for tp in tps[:10]:
            explains = [plural(len(tp["snaps"]), "snap")] if tp["snaps"] else []
            explains += [plural(len(tp["pullbacks"]), "pull back")] if tp["pullbacks"] else []
            out.append(f"  - t_ms {tp['t']}: {tp['cause']}" + (f" ({tp['site']})" if tp["site"] else "")
                       + f", {fmt(tp['distance'])} blocks to {tp['to'] or '-'}" + (f"; explains {', '.join(explains)}" if explains else ""))
        if len(tps) > 10:
            out.append(f"  - {len(tps) - 10} more")
    out.append(f"- ping: min {fmt(min(pings) if pings else None, 0)} ms, p95 {fmt(percentile(pings, 0.95), 0)} ms,"
               f" max {fmt(max(pings) if pings else None, 0)} ms")
    for kind in ("death", "crash", "hold", "release", "dock", "undock", "climb", "dimension", "join", "leave"):
        count = sum(1 for e in events if e.get("type") == kind and e.get("player") == name)
        if count and kind in ("death", "crash"):
            out.append(f"- {EVENT_COUNTS[kind]}: {count}")
    out += track_lines([e for e in events if e.get("type") == "sable_track" and e.get("player") == name],
                       [e for e in events if e.get("type") == "release" and e.get("player") == name], "server")
    out += grace_lines(events, name)
    out += leave_lines(events, name)
    return out


def glance_section(players, events, clients=None):
    """One row a player, to compare them before reading each one's section; the numbers are those of the player's section. Under
    it, the players on the server's recording whom no client recording beside it names (by its rows or its bundle's name): whoever
    collects the zips knows whose bundle to ask for."""
    out = ["## At a glance", "",
           "| Player | Online | Pull backs | Snaps | Carried | Kicks, errors | Deaths | Marks | Ping p95 |",
           "|---|---|---|---|---|---|---|---|---|"]
    for name, rows in sorted(players.items()):
        all_snaps, carried = snaps(rows)
        all_pullbacks = [e for e in events if e.get("type") == "pullback" and e.get("player") == name]
        found, pullbacks = line_up(all_snaps, all_pullbacks, teleports(events, name))
        pings = [p for p in (number(r.get("ping_ms")) for r in rows) if p is not None and p >= 0]
        left = [leave_kind(e.get("data", {})) for e in events if e.get("type") == "leave" and e.get("player") == name]
        deaths = sum(1 for e in events if e.get("type") == "death" and e.get("player") == name)
        marked = sum(1 for e in events if e.get("type") == "mark" and e.get("data", {}).get("by", e.get("player")) == name)
        out.append(f"| {name or '(no name)'} | {fmt(len(rows) / 60.0)} min | {pullback_stats(events, name, pullbacks)['count']} | {len(found)}"
                   f" | {len(carried)} | {sum(1 for k in left if k in ('kick', 'error'))} | {deaths} | {marked} | {fmt(percentile(pings, 0.95), 0)} ms |")
    if clients is not None:
        named = {r.get("player") for c in clients.values() for r in c.get("rows", [])}
        # An empty client file (0 s sampled) lists under every session of a weekend: it names no one.
        named |= {h[h.index(" (") + 2:-1] for h, c in clients.items() if c.get("rows") and " (" in h and h.endswith(")")}
        missing = sorted(name for name in players if name and name not in named)
        if missing:
            out += ["", f"No client recording from: {', '.join(missing)} (on the server's recording, but no client file or bundle "
                        "given names them: ask for their `/vrclient record bundle`; without it their frame rate and marks are missing)"]
    return out


def server_section(rows):
    seconds = {}
    for row in rows:
        seconds.setdefault(row["tick"], row)
    tps = [t for t in (number(r.get("tps")) for r in seconds.values()) if t is not None]
    mspt = [m for m in (number(r.get("mspt")) for r in seconds.values()) if m is not None]
    out = ["## Server"]
    if not tps:
        out.append("- no seconds sampled")
        return out
    low = sorted(seconds.values(), key=lambda r: number(r.get("tps")) or 0.0)[0]
    out.append(f"- TPS: min {fmt(min(tps))} (at t_ms {low['t_ms']}), p5 {fmt(percentile(tps, 0.05))}, mean {fmt(sum(tps) / len(tps))};"
               f" {sum(1 for t in tps if t < 18.0)} s under 18")
    out.append(f"- MSPT: p95 {fmt(percentile(mspt, 0.95))}, max {fmt(max(mspt) if mspt else None)}")
    return out


def mark_section(marks, players, events, clients):
    out = ["## Marks"]
    if not marks:
        out.append("- none")
        return out
    for mark in marks:
        t = mark["t"]
        data = mark.get("data", {})
        out.append(f"### t_ms {t}: \"{data.get('text', '')}\" (by {data.get('by', mark.get('player', ''))})")
        for name, rows in sorted(players.items()):
            near = [r for r in rows if abs(int(r["t_ms"]) - t) <= MARK_WINDOW_MS]
            if not near:
                continue
            speeds, _ = moved_speeds(near, teleports(events, name))
            held = sum(1 for r in near if r.get("held") == "1")
            vessels = sorted({r.get("vessel", "") for r in near if r.get("vessel")})
            happened = [e["type"] for e in events if e.get("player") == name and abs(e["t"] - t) <= MARK_WINDOW_MS and e.get("type") != "mark"]
            last_ping = number(near[-1].get("ping_ms"))
            line = (f"- {name}: speed {fmt(min(speeds) if speeds else None)} to {fmt(max(speeds) if speeds else None)} b/s,"
                    f" held {held}/{len(near)} s, vessel {', '.join(v[:8] for v in vessels) or 'none'}, ping {fmt(last_ping, 0) if last_ping is not None and last_ping >= 0 else '-'} ms")
            if happened:
                line += f"; events: {', '.join(happened)}"
            for client in clients.values():
                crow = [r for r in client["rows"] if r.get("player") == name and abs(int(r["t_ms"]) - t) <= MARK_WINDOW_MS]
                fps = [f for f in (number(r.get("fps")) for r in crow) if f is not None]
                if fps:
                    line += f"; client fps {fmt(min(fps), 0)} to {fmt(max(fps), 0)}"
            out.append(line)
    return out


def stretches(rows, test):
    """Runs of consecutive rows where test(row) holds: (first t_ms, last t_ms, rows)."""
    runs, current = [], []
    for row in rows:
        if test(row):
            current.append(row)
        else:
            if current:
                runs.append(current)
            current = []
    if current:
        runs.append(current)
    return [(int(run[0]["t_ms"]), int(run[-1]["t_ms"]), run) for run in runs]


def client_section(stamp, client, server_events):
    out = [f"## Client {stamp}"]
    rows = sorted(client["rows"], key=lambda r: int(r["t_ms"]))
    events = client["events"]
    names = sorted({r.get("player", "") for r in rows} | {e.get("player", "") for e in events if e.get("player")})
    out.append(f"- player: {', '.join(names) or '(unknown)'}; {len(rows)} s sampled")
    fps = [f for f in (number(r.get("fps")) for r in rows) if f is not None]
    if fps:
        out.append(f"- FPS: min {fmt(min(fps), 0)}, p5 {fmt(percentile(fps, 0.05), 0)}, mean {fmt(sum(fps) / len(fps), 0)}")
    low = [s for s in stretches(rows, lambda r: (number(r.get("fps")) or 0.0) < LOW_FPS) if len(s[2]) >= LOW_FPS_SECONDS]
    out.append(f"- low-FPS stretches (under {LOW_FPS:.0f} for {LOW_FPS_SECONDS} s or more): {len(low)}")
    for first, last, run in low[:10]:
        worst = min(number(r.get("fps")) or 0.0 for r in run)
        out.append(f"  - t_ms {first} to {last} ({len(run)} s, lowest {worst:.0f})")
    spikes = [r for r in rows if (number(r.get("frame_ms_max")) or 0.0) >= SPIKE_MS]
    out.append(f"- frame spikes (a frame of {SPIKE_MS:.0f} ms or more in a second): {len(spikes)}")
    for row in sorted(spikes, key=lambda r: -(number(r.get("frame_ms_max")) or 0.0))[:5]:
        out.append(f"  - t_ms {row['t_ms']}: {row['frame_ms_max']} ms")
    counts = [c for c in (number(r.get("corrections")) for r in rows) if c is not None]
    corrections = [e for e in events if e.get("type") == "correction"]
    total = int(max(counts) - min(counts)) if counts else 0
    out.append(f"- corrections: {len(corrections)} lines, the running count rose by {total}")
    pullbacks = [e for e in server_events if e.get("type") == "pullback"]
    matched = 0
    for correction in corrections[:20]:
        who = correction.get("player")
        near = [p for p in pullbacks if (not who or p.get("player") == who) and abs(p["t"] - correction["t"]) <= MATCH_MS]
        gap = correction.get("data", {}).get("gap")
        if near:
            matched += 1
            best = min(near, key=lambda p: abs(p["t"] - correction["t"]))
            out.append(f"  - t_ms {correction['t']}: gap {fmt(gap, 2) if isinstance(gap, (int, float)) else '-'}; server pull back"
                       f" {best['t'] - correction['t']:+d} ms, gap {fmt(best.get('data', {}).get('gap'), 2)}")
        else:
            out.append(f"  - t_ms {correction['t']}: gap {fmt(gap, 2) if isinstance(gap, (int, float)) else '-'}; no server pull back within {MATCH_MS} ms")
    if corrections:
        out.append(f"- {matched} of {min(len(corrections), 20)} corrections shown had a server pull back within {MATCH_MS} ms")
    out.extend(letgo_lines(names, events, server_events))
    out.extend(track_lines([e for e in events if e.get("type") == "sable_track"],
                           [e for e in server_events if e.get("type") == "release" and e.get("player") in set(names) - {""}],
                           "client, two machines' clocks"))
    long_frames = [e for e in events if e.get("type") == "long_frame"]
    if long_frames:
        out.append(f"- long frames (the client's own lines): {len(long_frames)}")
    gforce = [e for e in events if e.get("type") == "gforce"]
    if gforce:
        peak = max((e.get("data", {}).get("g") or 0.0) for e in gforce)
        out.append(f"- G-force lines: {len(gforce)}, peak {fmt(peak)} g")
    return out


def letgo_lines(names, events, server_events):
    """Each server release of this client's player beside the client's own let-go, the nearest within LETGO_MS: how late the client heard."""
    who = set(names) - {""}
    releases = [e for e in server_events if e.get("type") == "release" and e.get("player") in who]
    letgos = [e for e in events if e.get("type") == "held" and e.get("data", {}).get("held") is False]
    if not releases and not letgos:
        return []
    gaps = []
    motions = []
    for release in releases:
        near = [e for e in letgos if abs(e["t"] - release["t"]) <= LETGO_MS]
        if near:
            letgo = min(near, key=lambda e: abs(e["t"] - release["t"]))
            gaps.append(letgo["t"] - release["t"])
            motion = letgo_motion(release, letgo, events)
            if motion:
                motions.append(motion)
    line = (f"- let-gos: {plural(len(releases), 'server release')}, {plural(len(letgos), 'client let-go')},"
            f" {len(gaps)} paired within {LETGO_MS} ms")
    if gaps:
        gaps.sort()
        middle = gaps[len(gaps) // 2] if len(gaps) % 2 else (gaps[len(gaps) // 2 - 1] + gaps[len(gaps) // 2]) // 2
        line += f"; client minus server: median {middle:+d} ms, min {gaps[0]:+d}, max {gaps[-1]:+d} (two machines' clocks)"
    return [line] + motions[:10] + ([f"  - {len(motions) - 10} more"] if len(motions) > 10 else [])


def vector(text):
    parts = str(text or "").split()
    values = [number(part) for part in parts]
    return values if len(values) == 3 and None not in values else None


def client_motion(release, line):
    """A client line's place and speed beside the server's release, moved on by its carry to the line's moment: (behind, off, speed, carry)."""
    data, own = release.get("data", {}), line.get("data", {})
    pos, vel = vector(data.get("pos")), vector(data.get("vel"))
    mine = [own.get(k) for k in ("x", "y", "z")]
    speed = [own.get(k) for k in ("vx", "vy", "vz")]
    if pos is None or vel is None or not all(isinstance(v, (int, float)) for v in mine + speed):
        return None
    dt = (line["t"] - release["t"]) / 1000.0
    off = [p + v * dt - m for p, v, m in zip(pos, vel, mine)]
    carry = math.sqrt(sum(v * v for v in vel))
    behind = sum(o * v for o, v in zip(off, vel)) / carry if carry > 0 else 0.0
    return behind, math.sqrt(sum(o * o for o in off)), math.sqrt(sum(v * v for v in speed)), carry


def letgo_motion(release, letgo, events=()):
    """Where and how fast the client let go beside the server's carry, moved on to the client's moment (lines since record-letgo-motion),
    then the same 5 and 20 ticks on from its letgo_after lines (record-letgo-after)."""
    motion = client_motion(release, letgo)
    if motion is None:
        return None
    behind, off, speed, carry = motion
    line = (f"  - t_ms {release['t']}: let go {behind:.1f} blocks behind the server's carry ({off:.1f} off it in all), at {speed:.1f} b/s"
            f" against the server's {carry:.1f}")
    after = sorted((e for e in events if e.get("type") == "letgo_after" and 0 < e["t"] - letgo["t"] <= LETGO_MS),
                   key=lambda e: e["t"])
    seen = set()
    for later in after:
        ticks = later.get("data", {}).get("ticks")
        found = client_motion(release, later)
        if found is None or ticks in seen:
            continue
        seen.add(ticks)
        line += f"; {ticks} ticks on, {found[0]:.1f} behind at {found[2]:.1f} b/s"
    return line


def client_files(paths):
    """The client files among `paths` (files or folders), by stamp: {stamp: {"rows": [...], "events": [...]}}."""
    files = []
    for path in map(pathlib.Path, paths):
        if path.is_dir():
            files.extend(sorted(path.glob("*-client.csv")) + sorted(path.glob("*-client-events.jsonl")))
        else:
            files.append(path)
    clients = {}
    for path in files:
        name = path.name
        if name.endswith("-client.csv"):
            clients.setdefault(name[: -len("-client.csv")], {"rows": [], "events": []})["rows"] += read_csv(path)
        elif name.endswith("-client-events.jsonl"):
            clients.setdefault(name[: -len("-client-events.jsonl")], {"rows": [], "events": []})["events"] += read_jsonl(path)
        else:
            raise SystemExit(f"not a client recording: {path} (want *-client.csv or *-client-events.jsonl)")
    return clients


def is_recording(folder):
    return (folder / "samples.csv").exists() or (folder / "events.jsonl").exists()


def read_system(text):
    """A bundle's system.txt as ({key: value}, {mod id: version}); the mods are the indented lines after `mods:`."""
    keys, mods, in_mods = {}, {}, False
    for line in text.splitlines():
        if in_mods and line.startswith(" "):
            mod_id, _, version = line.strip().partition(" ")
            mods[mod_id] = version
            continue
        key, _, value = line.partition(":")
        in_mods = key.strip() == "mods"
        if not in_mods and value:
            keys[key.strip()] = value.strip()
    return keys, mods


def unpack(bundles, into, systems=None, problems=None):
    """Unpacks each bundle's `void_reclaimer/playtest/` under `into`: ({stamp: server folder}, {heading: client}).
    Each bundle's system.txt, read, goes on `systems` as (bundle name, player, keys, mods); its crash reports and the lines of its
    `logs/latest.log` that name the mod go on `problems` as (bundle name, player, [crash], {line: count}) (`read_problems`)."""
    servers, clients = {}, {}
    for index, bundle in enumerate(map(pathlib.Path, bundles)):
        dest = pathlib.Path(into) / str(index)
        try:
            with zipfile.ZipFile(bundle) as zipped:
                if systems is not None and "system.txt" in zipped.namelist():
                    keys, mods = read_system(zipped.read("system.txt").decode("utf-8", "replace"))
                    systems.append((bundle.name, keys.get("player") or bundle_player(bundle), keys, mods))
                if problems is not None:
                    problems.append(read_problems(bundle, zipped))
                for info in zipped.infolist():
                    parts = pathlib.PurePosixPath(info.filename).parts
                    if info.is_dir() or len(parts) < 3 or parts[:2] != ("void_reclaimer", "playtest") or ".." in parts:
                        continue
                    target = dest.joinpath(*parts[2:])
                    target.parent.mkdir(parents=True, exist_ok=True)
                    with zipped.open(info) as source, open(target, "wb") as sink:
                        shutil.copyfileobj(source, sink)
        except (OSError, zipfile.BadZipFile) as error:
            raise SystemExit(f"not a readable bundle: {bundle} ({error})")
        if not dest.is_dir():
            continue
        for folder in sorted(p for p in dest.rglob("*") if p.is_dir() and is_recording(p)):
            if folder.name not in servers or fullness(folder) > fullness(servers[folder.name]):
                servers[folder.name] = folder
        # The bundle's name is <YYYYMMDD-HHMMSS>-<player>.zip: its player heads each of its clients.
        player = bundle_player(bundle)
        for stamp, client in client_files([dest]).items():
            heading = f"{stamp} ({player})"
            same = next((h for h, c in clients.items() if h.startswith(stamp + " (") and one_copy(c, client)), None)
            if same is None:
                clients[heading] = client
                continue
            fuller = client if len(client["rows"]) + len(client["events"]) > len(clients[same]["rows"]) + len(clients[same]["events"]) else clients[same]
            # A player's own bundle names the copy rather than a server bundle beside it: a LAN host's game dir holds both.
            keep = heading if same.endswith("(server)") and player != "server" else same
            del clients[same]
            clients[keep] = fuller
    return servers, clients


def fullness(folder):
    """How much of a recording a bundle's copy holds, to pick among copies of one stamp: a LAN host's own bundle is made while the
    recording runs and its server bundle as the server stops, so both hold it. The copy with the stop line wins, then the longer."""
    events = folder / "events.jsonl"
    stopped = events.exists() and any(e.get("type") == "stop" for e in read_jsonl(events))
    return stopped, sum((folder / n).stat().st_size for n in ("samples.csv", "events.jsonl") if (folder / n).exists())


def one_copy(a, b):
    """Whether two clients of one stamp are copies of one recording, one taken later (its rows and events go on from the other's),
    rather than two players who started recording in the same second (the first lines name the player)."""
    short, long_ = (a, b) if len(a["rows"]) + len(a["events"]) <= len(b["rows"]) + len(b["events"]) else (b, a)
    # The shorter copy's last line may have been cut while it was written: it is left out of the match.
    return all(short[k][:-1] == long_[k][: len(short[k]) - 1] for k in ("rows", "events"))


# The mod's own code, in a stack frame; its logger, in a log line's [logger/marker] (Log4j may shorten it to co.vo.VoidReclaimer).
OUR_FRAME = "com.voidreclaimer."
LOG_LINE = re.compile(r"^(?:\[[^\]]*\] )?\[([^\]]*)/(WARN|ERROR|FATAL)\] \[([^\]]*)\]: ?(.*)$")
EXCEPTION = re.compile(r"^(?:Caused by: )?[\w.$]+(?:Exception|Error|Throwable)\b")


def bundle_player(bundle):
    """Whose a bundle is, by its name `<YYYYMMDD-HHMMSS>-<player>.zip`: a player's name, or `server` for a server's bundle."""
    return bundle.stem.split("-", 2)[2] if bundle.stem.count("-") >= 2 else bundle.stem


def read_problems(bundle, zipped):
    """A bundle's crash reports, each (file, description, exception line, Suspected Mods line, our code in its first trace), and
    the lines of its latest.log worth a look, counted: an ERROR or FATAL line naming the mod, a WARN or worse from the mod's own
    logger, and the first line of an exception whose trace runs through the mod's code."""
    player = bundle_player(bundle)
    crashes, lines = [], collections.Counter()
    for name in sorted(zipped.namelist()):
        if name.startswith("crash-reports/") and name.endswith(".txt"):
            text = zipped.read(name).decode("utf-8", "replace").splitlines()
            described = next((l.split(":", 1)[1].strip() for l in text if l.startswith("Description:")), "")
            at = next((i for i, l in enumerate(text) if l.startswith("Description:")), -1)
            thrown = next((l.strip() for l in text[at + 1:] if l.strip()), "") if at >= 0 else ""
            start = text.index(thrown) if thrown in text else at + 1
            first_trace = []
            for l in text[start + 1:]:
                if not l.strip():
                    break
                first_trace.append(l)
            suspected = next((l.split(":", 1)[1].strip() for l in text if l.strip().startswith("Suspected Mods:")), "")
            crashes.append((name.split("/", 1)[1], described, thrown, suspected, any(OUR_FRAME in l for l in first_trace)))
    # latest.log, and the earlier games' logs a bundle carries (a crashed game's is one once the game starts again).
    for log in [n for n in zipped.namelist() if n == "logs/latest.log"] + sorted(
            n for n in zipped.namelist() if n.startswith("logs/") and n.endswith(".log.gz")):
        data = zipped.read(log)
        if log.endswith(".gz"):
            try:
                data = gzip.decompress(data)
            except (OSError, EOFError):
                continue
        header = None
        for raw in data.decode("utf-8", "replace").splitlines():
            line = raw.rstrip()
            found = LOG_LINE.match(line)
            if found:
                header = None
                _, level, logger, text = found.groups()
                ours = "voidreclaimer" in logger.lower()
                if ours or (level != "WARN" and re.search(r"void_?reclaimer", text, re.I)):
                    lines[f"{level} [{logger}]: {text}"[:200]] += 1
            elif EXCEPTION.match(line):
                header = line[:200]
            elif header and line.lstrip().startswith("at ") and OUR_FRAME in line:
                lines[header] += 1
                header = None
    return bundle.name, player, crashes, lines


def problem_section(problems):
    """Each bundle's crash reports and the log lines worth a look (`read_problems`); a line in a bundle's log shows once, counted."""
    out = ["## Problems"]
    if not any(crashes or lines for _, _, crashes, lines in problems):
        return out + [f"- none in {len(problems)} bundle{'' if len(problems) == 1 else 's'}: no crash report, no log line naming the mod at WARN or worse, no exception through its code"]
    for name, player, crashes, lines in problems:
        if not crashes and not lines:
            out.append(f"- {player} ({name}): none")
            continue
        out.append(f"- {player} ({name}): {len(crashes)} crash reports, {sum(lines.values())} log lines worth a look ({len(lines)} kinds)")
        for file, described, thrown, suspected, ours in crashes:
            said = "; ".join(x for x in (described and f'"{described}"', thrown, suspected and f"suspected: {suspected}",
                                          "our code in the trace" if ours else "") if x)
            out.append(f"  - crash {file}: {said}")
        for line, count in lines.most_common(8):
            out.append(f"  - {count}x {line}")
        if len(lines) > 8:
            out.append(f"  - and {len(lines) - 8} more kinds: the bundle's logs/latest.log")
    return out


def bundle_section(systems):
    out = ["## Bundles"]
    for name, player, keys, mods in systems:
        said = ", ".join(f"{k} {keys[k]}" for k in ("server", "java", "memory", "gpu") if k in keys)
        out.append(f"- {player} ({name}): {said or 'no system.txt'}; {len(mods)} mods")
    listed = [(player, mods) for _, player, _, mods in systems if mods]
    differ = sorted(m for m in {m for _, mods in listed for m in mods} if len({mods.get(m) for _, mods in listed}) > 1)
    if len(listed) > 1:
        out.append(f"Mods not the same in all {len(listed)} bundles: {len(differ)}" + ("" if differ else " (every version matches)"))
        for mod in differ:
            out.append(f"- {mod}: " + ", ".join(f"{player} {mods.get(mod, 'none')}" for player, mods in listed))
    return out


def report(folder, client_paths=(), clients=None, notes=(), systems=(), problems=()):
    folder = pathlib.Path(folder)
    rows = read_csv(folder / "samples.csv") if (folder / "samples.csv").exists() else []
    events = read_jsonl(folder / "events.jsonl") if (folder / "events.jsonl").exists() else []
    clients = {**(clients or {}), **client_files(client_paths)}
    players = by_player(rows)
    out = [f"# Play test {folder.name}", ""] + list(notes)
    if rows:
        span = (int(max(r["t_ms"] for r in rows)) - int(min(r["t_ms"] for r in rows))) / 60000.0
        out.append(f"{len(rows)} samples of {len(players)} players over {span:.1f} min; {len(events)} events.")
    else:
        out.append(f"No samples; {len(events)} events.")
    stop = [e for e in events if e.get("type") == "stop"]
    if not stop:
        out.append("No stop line: the server ended without a clean stop (a crash?), or the recording still runs.")
    # Joining sends every player from the Overworld to deep space in the join's own tick: no sampled move, so not a hint of an old build.
    joins = [(e.get("player"), e["t"]) for e in events if e.get("type") == "join"]
    moved = [e for e in events if e.get("type") in ("pullback", "respawn", "dimension")
             and not (e.get("type") == "dimension" and any(p == e.get("player") and 0 <= e["t"] - t <= 1000 for p, t in joins))]
    if moved and not any(e.get("type") == "teleport" for e in events):
        out.append(f"No teleport lines, but {len(moved)} pull back, respawn or dimension lines: if the server's build is from "
                   "before record-teleports (2026-12-11), its /tp, respawns and other deliberate moves read as snaps and pull backs here.")
    out.append("")
    # A player's own marks (the Backslash key, /vrclient mark) are in their client's events, not the server's: both count.
    client_marks = [{**e, "data": {**e.get("data", {}), "by": e.get("data", {}).get("by") or e.get("player", "")}}
                    for client in clients.values() for e in client.get("events", []) if e.get("type") == "mark" and isinstance(e.get("t"), int)]
    marks = sorted([e for e in events if e.get("type") == "mark"] + client_marks, key=lambda e: e["t"])
    if players:
        out += glance_section(players, events + client_marks, clients) + [""]
    if systems:
        out += bundle_section(systems) + [""]
    if problems:
        out += problem_section(problems) + [""]
    out += server_section(rows) + [""]
    out.append("## Players")
    for name, prows in sorted(players.items()):
        out += player_section(name, prows, events)
    out.append("")
    out += mark_section(marks, players, events, clients)
    for stamp, client in sorted(clients.items()):
        out.append("")
        out += client_section(stamp, client, events)
    return "\n".join(out) + "\n"


def span(rows, events=()):
    """The first and last t_ms of a recording's rows and events, or None with neither."""
    times = [int(r["t_ms"]) for r in rows if str(r.get("t_ms", "")).isdigit()] + [int(e["t"]) for e in events if isinstance(e.get("t"), int)]
    return (min(times), max(times)) if times else None


def clients_of(folder, clients):
    """The clients whose recording overlaps the server recording in `folder` in time: a weekend's bundles hold every session's
    client files, and only one session's belong beside one server recording. A client or a server with no times keeps them all."""
    folder = pathlib.Path(folder)
    rows = read_csv(folder / "samples.csv") if (folder / "samples.csv").exists() else []
    events = read_jsonl(folder / "events.jsonl") if (folder / "events.jsonl").exists() else []
    server = span(rows, events)
    if server is None:
        return dict(clients)
    out = {}
    for heading, client in clients.items():
        own = span(client.get("rows", []), client.get("events", []))
        if own is None or (own[0] <= server[1] and server[0] <= own[1]):
            out[heading] = client
    return out


def main(argv):
    if len(argv) < 2 or argv[1] in ("-h", "--help"):
        print(__doc__.strip())
        return 0 if len(argv) >= 2 else 2
    args = list(argv[1:])
    every = "--all" in args
    args = [a for a in args if a != "--all"]
    pick = None
    if "--recording" in args:
        at = args.index("--recording")
        if at + 1 >= len(args):
            print("--recording takes a server recording's stamp, such as 20261212-010001", file=sys.stderr)
            return 2
        pick = args[at + 1]
        del args[at:at + 2]
    bundles = [a for a in args if a.endswith(".zip")]
    rest = [a for a in args if not a.endswith(".zip")]
    if not bundles:
        if every or pick:
            print("--all and --recording choose among the server recordings in bundles: give the bundle zips", file=sys.stderr)
            return 2
        if not rest:
            print(__doc__.strip())
            return 2
        folder = pathlib.Path(rest[0])
        if not folder.is_dir():
            print(f"no such recording folder: {folder}", file=sys.stderr)
            return 2
        sys.stdout.write(report(folder, rest[1:]))
        return 0
    with tempfile.TemporaryDirectory() as into:
        systems, problems = [], []
        servers, clients = unpack(bundles, into, systems, problems)
        notes = []
        if rest and pathlib.Path(rest[0]).is_dir() and is_recording(pathlib.Path(rest[0])):
            folders = [pathlib.Path(rest.pop(0))]
        elif not servers:
            print("no server recording in the bundles: pass the server's recording folder (or its bundle) too", file=sys.stderr)
            return 2
        elif every:
            folders = [servers[stamp] for stamp in sorted(servers)]
        elif pick:
            if pick not in servers:
                print(f"no server recording {pick} in the bundles; they hold: {', '.join(sorted(servers))}", file=sys.stderr)
                return 2
            folders = [servers[pick]]
        else:
            folders = [servers[max(servers)]]
            if len(servers) > 1:
                notes.append(f"Reporting the newest of {len(servers)} server recordings in the bundles; the others: "
                             f"{', '.join(sorted(s for s in servers if s != folders[0].name))} (`--recording STAMP` reports one, `--all` each in turn).")
        parts = []
        for index, folder in enumerate(folders):
            mine = clients_of(folder, clients)
            # The bundles' systems are the same for every recording: they head the first report only.
            parts.append(report(folder, rest, mine, notes, systems if index == 0 else (), problems if index == 0 else ()))
        sys.stdout.write("\n---\n\n".join(parts))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
