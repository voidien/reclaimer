#!/usr/bin/env python3
"""What an agent probably cost, estimated from its transcript's token counts (the owner's go, 2026-12-04, mission-cost). Read only,
standard library only, no model tokens. The prices are in prices.json beside this file (US dollars per million tokens, with their source
and date); a model family with no price there is counted in tokens and named, never guessed at.

A transcript's assistant lines each carry the turn's usage: input tokens (what is not cached), cache read, cache writes (5 minutes and
1 hour) and output tokens. A turn written over several lines repeats its usage, so each message id counts once (its largest figures).
The estimate is tokens times price: no discount, no plan limit and no tool charge are known, so the page calls it an estimate.

The main sessions (the top-level <session>.jsonl transcripts, n1204l-i-main-cost) are priced the same way but only for the messages written
inside the window, since one session runs for days: main_usage. A message id counts once across files and never when an agent's
transcript already counted it. A main transcript grows while its session runs, so it is read on from where the last read stopped.

    python3 tools/mission/cost.py PATH...      the estimate of each transcript file, one line each
"""
import datetime
import json
import os
import re
import sys

sys.dont_write_bytecode = True

HERE = os.path.dirname(os.path.abspath(__file__))
PRICES_FILE = os.path.join(HERE, "prices.json")
RATES = ("input", "output", "cache_read", "cache_write_5m", "cache_write_1h")
ASSISTANT = re.compile(rb'"type"\s*:\s*"assistant"')
_CACHE = {}  # path -> (size, mtime_ns, usage): a transcript that did not change is not read again
_MAIN = {}  # path -> {size, mtime_ns, offset, messages}: a main session's lines read so far (it grows, so only its new lines are read)


_TOUCHED = set()  # the paths a read asked for since the last sweep(): what the snapshot in progress still needs


def sweep(*caches):
    """Forget the cache entries of files nothing asked for since the last sweep (they fell out of every window the snapshot reads) or that
    no longer exist, so a Mission server that runs for days holds only the files of the current window; the touched set starts over. An
    evicted file that comes back is read whole again. With no `caches` it sweeps the two module caches. Returns how many entries went."""
    caches = caches or (_CACHE, _MAIN)
    gone = 0
    for cache in caches:
        for path in list(cache):
            if path not in _TOUCHED or not os.path.exists(path):
                del cache[path]
                gone += 1
    _TOUCHED.clear()
    return gone


def as_int(value):
    return int(value) if isinstance(value, (int, float)) and not isinstance(value, bool) else 0


def load_prices(path=PRICES_FILE):
    """The prices file as a dict, or a ValueError that says what is wrong with it (a model family needs its `match` words and every rate)."""
    try:
        with open(path, encoding="utf-8") as handle:
            data = json.load(handle)
    except (OSError, ValueError) as error:
        raise ValueError("prices file %s: %s" % (path, error)) from None
    models = data.get("models") if isinstance(data, dict) else None
    if not isinstance(models, dict) or not models:
        raise ValueError("prices file %s: no \"models\"" % path)
    for name, rates in models.items():
        if not isinstance(rates, dict) or not rates.get("match") or not all(isinstance(word, str) for word in rates["match"]):
            raise ValueError("prices file %s: %s needs a \"match\" list of words" % (path, name))
        for key in RATES:
            if isinstance(rates.get(key), bool) or not isinstance(rates.get(key), (int, float)) or rates[key] < 0:
                raise ValueError("prices file %s: %s needs a number for \"%s\"" % (path, name, key))
    return data


def family(model, prices):
    """The name of the price family a model id belongs to (its id holds one of the family's `match` words), or None."""
    text = str(model or "").lower()
    for name, rates in prices["models"].items():
        if any(word.lower() in text for word in rates["match"]):
            return name
    return None


def empty_usage():
    return {"turns": 0, "max_context": 0, "models": {}, "ids": set()}


def message_of(record):
    """(message id or None, model, figures, timestamp text or None) of one parsed assistant line with a usage, else None. `figures` are the
    five RATES counts of that line."""
    message = record.get("message") if isinstance(record, dict) and record.get("type") == "assistant" else None
    usage = message.get("usage") if isinstance(message, dict) else None
    if not isinstance(usage, dict):
        return None
    model = message.get("model")
    if not isinstance(model, str) or not model or model == "<synthetic>":
        return None
    created = usage.get("cache_creation") if isinstance(usage.get("cache_creation"), dict) else None
    total_write = as_int(usage.get("cache_creation_input_tokens"))
    if created is not None:
        write_1h = as_int(created.get("ephemeral_1h_input_tokens"))
        write_5m = as_int(created.get("ephemeral_5m_input_tokens"))
        if write_1h + write_5m < total_write:  # a split that does not add up: the rest is a 5-minute write, the cheaper reading
            write_5m += total_write - write_1h - write_5m
    else:
        write_5m, write_1h = total_write, 0
    figures = {"input": as_int(usage.get("input_tokens")), "output": as_int(usage.get("output_tokens")),
               "cache_read": as_int(usage.get("cache_read_input_tokens")), "cache_write_5m": write_5m, "cache_write_1h": write_1h}
    key = message.get("id")
    stamp = record.get("timestamp")
    return (key if isinstance(key, str) else None), model, figures, (stamp if isinstance(stamp, str) else None)


def merge_message(by_message, key, model, figures, stamp=None):
    """One line's figures into `by_message` ({key: {model, figures..., ts}}): a message id seen again keeps the largest of each figure
    and its first time."""
    seen = by_message.setdefault(key, {"model": model, "ts": stamp, **{name: 0 for name in figures}})
    for name, value in figures.items():
        seen[name] = max(seen[name], value)
    if seen.get("ts") is None:
        seen["ts"] = stamp


def fold(by_message):
    """The usage dict ({turns, max_context, models, ids}) of `by_message` entries. `ids` holds the real message ids (not the made-up ones
    of a line with none), so a reader of another file can leave out what this one counted."""
    out = empty_usage()
    for key, seen in by_message.items():
        if not key.startswith("\x00"):
            out["ids"].add(key)
        bucket = out["models"].setdefault(seen["model"], {"input": 0, "output": 0, "cache_read": 0, "cache_write_5m": 0,
                                                          "cache_write_1h": 0, "messages": 0})
        for name in RATES:
            bucket[name] += seen[name]
        bucket["messages"] += 1
        out["turns"] += 1
        out["max_context"] = max(out["max_context"], seen["input"] + seen["cache_read"] + seen["cache_write_5m"] + seen["cache_write_1h"])
    return out


def usage_of(records):
    """{turns, max_context, models: {model id: {input, output, cache_read, cache_write_5m, cache_write_1h, messages}}, ids} from parsed lines
    (only assistant lines with a usage count). A message id seen on several lines counts once, with the largest of each figure."""
    by_message = {}
    anon = 0
    for record in records:
        found = message_of(record)
        if found is None:
            continue
        key, model, figures, stamp = found
        if key is None:
            anon += 1
            key = "\x00anon%d" % anon
        merge_message(by_message, key, model, figures, stamp)
    return fold(by_message)


def cost_of(usage, prices):
    """The estimate of one usage (usage_of's dict), or None when `prices` is None (no prices file):
    {usd, output, max_context, turns, by_family: {family: {usd, output}}, unpriced: [model ids with no price]}. `usd` counts the priced
    models only; an unpriced model's tokens are in `output` and named in `unpriced`."""
    if prices is None or not isinstance(usage, dict):
        return None
    out = {"usd": 0.0, "output": 0, "max_context": usage.get("max_context", 0), "turns": usage.get("turns", 0), "by_family": {}, "unpriced": []}
    for model, tokens in sorted((usage.get("models") or {}).items()):
        out["output"] += tokens["output"]
        name = family(model, prices)
        if name is None:
            out["unpriced"].append(model)
            continue
        rates = prices["models"][name]
        usd = sum(tokens[key] * rates[key] for key in RATES) / 1_000_000
        slot = out["by_family"].setdefault(name, {"usd": 0.0, "output": 0})
        slot["usd"] += usd
        slot["output"] += tokens["output"]
        out["usd"] += usd
    out["usd"] = round(out["usd"], 4)
    for slot in out["by_family"].values():
        slot["usd"] = round(slot["usd"], 4)
    return out


def read_usage(path, cache=_CACHE):
    """The usage of a transcript file, whole (the figures are exact, not a tail's); one that did not change since the last read comes from
    `cache`. An unreadable file is the empty usage."""
    _TOUCHED.add(path)
    try:
        info = os.stat(path)
    except OSError:
        return empty_usage()
    stamp = (info.st_size, info.st_mtime_ns)
    kept = cache.get(path)
    if kept and kept[:2] == stamp:
        return kept[2]
    records = []
    try:
        with open(path, "rb") as handle:
            for line in handle:
                if ASSISTANT.search(line):
                    try:
                        records.append(json.loads(line))
                    except ValueError:
                        continue
    except OSError:
        return empty_usage()
    usage = usage_of(records)
    cache[path] = (stamp[0], stamp[1], usage)
    return usage


def time_of(text):
    """Seconds since 1970 of an ISO time such as 2026-12-04T02:18:34.872Z, or None."""
    try:
        return datetime.datetime.fromisoformat(text.replace("Z", "+00:00")).timestamp() if isinstance(text, str) else None
    except ValueError:
        return None


def read_messages(path, cache=_MAIN):
    """The messages of one main session's transcript, {key: {model, ts, figures}}, each message id once (the largest of each figure). The file
    grows while the session runs, so a read goes on from where the last one stopped (whole lines only); a file that got smaller, or was
    changed without growing, is read again from its start. An unreadable file has none."""
    _TOUCHED.add(path)
    try:
        info = os.stat(path)
    except OSError:
        return {}
    kept = cache.get(path)
    if kept and kept["size"] == info.st_size and kept["mtime_ns"] == info.st_mtime_ns:
        return kept["messages"]
    if not kept or info.st_size <= kept["size"]:
        kept = {"size": 0, "mtime_ns": 0, "offset": 0, "messages": {}}
    messages, offset = kept["messages"], kept["offset"]
    try:
        with open(path, "rb") as handle:
            handle.seek(offset)
            for line in handle:
                if not line.endswith(b"\n"):
                    break  # a line the session is still writing: read whole next time
                if ASSISTANT.search(line):
                    try:
                        found = message_of(json.loads(line))
                    except ValueError:
                        found = None
                    if found is not None:
                        key, model, figures, stamp = found
                        merge_message(messages, key if key is not None else "\x00%s:%d" % (path, offset), model, figures, stamp)
                offset += len(line)
    except OSError:
        return {}
    cache[path] = {"size": info.st_size, "mtime_ns": info.st_mtime_ns, "offset": offset, "messages": messages}
    return messages


def main_usage(paths, since, exclude=(), cache=_MAIN):
    """The usage of the main sessions' transcripts `paths` for the messages written at or after `since` (seconds since 1970; a message
    with no time counts). A message id seen in two files (a resumed or copied session) counts once, and one in `exclude` (the ids an
    agent's transcript already counted) not at all. Returns usage_of's dict plus `sessions`: the files with a message counted."""
    merged, sessions = {}, 0
    for path in paths:
        counted = False
        for key, seen in read_messages(path, cache).items():
            when = time_of(seen["ts"])
            if (when is not None and when < since) or key in exclude:
                continue
            merge_message(merged, key, seen["model"], {name: seen[name] for name in RATES}, seen["ts"])
            counted = True
        sessions += counted
    out = fold(merged)
    out["sessions"] = sessions
    return out


def spend(agents, main, hours):
    """What the page's spend block shows, or None when nothing was priced: the agents' cost and the main sessions' cost (each cost_of of
    main_usage, with `agents` or `sessions`), and the total of both (usd, output, the models with no price). `hours` is the window."""
    agents = agents if isinstance(agents, dict) else None
    main = main if isinstance(main, dict) else None
    if agents is None and main is None:
        return None
    parts = [part for part in (agents, main) if part]
    return {"hours": hours, "agents": agents, "main": main,
            "total": {"usd": round(sum(part.get("usd") or 0 for part in parts), 2), "output": sum(part.get("output") or 0 for part in parts),
                      "unpriced": sorted({model for part in parts for model in part.get("unpriced") or []}),
                      "priced": any(part.get("by_family") for part in parts)}}


def lane_cost(costs):
    """One lane's cost from its agents' `cost` dicts (None for an agent with none): the total, the output tokens, the largest context of
    any turn, each price family's share, and the models with no price. None when no agent has a cost."""
    costs = [cost for cost in costs if isinstance(cost, dict)]
    if not costs:
        return None
    out = {"usd": 0.0, "output": 0, "largest_context": 0, "agents": len(costs), "by_family": {}, "unpriced": []}
    for cost in costs:
        out["usd"] += cost.get("usd") or 0
        out["output"] += cost.get("output") or 0
        out["largest_context"] = max(out["largest_context"], cost.get("max_context") or 0)
        for name, part in (cost.get("by_family") or {}).items():
            slot = out["by_family"].setdefault(name, {"usd": 0.0, "output": 0, "agents": 0})
            slot["usd"] += part["usd"]
            slot["output"] += part["output"]
            slot["agents"] += 1
        for model in cost.get("unpriced") or []:
            if model not in out["unpriced"]:
                out["unpriced"].append(model)
    out["usd"] = round(out["usd"], 2)
    for slot in out["by_family"].values():
        slot["usd"] = round(slot["usd"], 2)
    out["unpriced"].sort()
    return out


def note(prices):
    """One plain sentence for the page: what the figures are and where the prices come from (None without prices)."""
    if prices is None:
        return None
    return "An estimate from token counts at the list prices of %s (tools/mission/prices.json), not a bill." % prices.get("as_of", "an unknown date")


def main(argv=None):
    paths = (argv if argv is not None else sys.argv[1:])
    if not paths:
        print(__doc__)
        return 2
    prices = load_prices()
    for path in paths:
        cost = cost_of(read_usage(path), prices)
        print("%s: about $%.2f, output %d tokens, largest context %d, %s%s" % (
            os.path.basename(path), cost["usd"], cost["output"], cost["max_context"],
            ", ".join("%s $%.2f" % (name, part["usd"]) for name, part in sorted(cost["by_family"].items())) or "no priced model",
            (" (no price for %s)" % ", ".join(cost["unpriced"])) if cost["unpriced"] else ""))
    return 0


if __name__ == "__main__":
    sys.exit(main())
