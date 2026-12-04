#!/usr/bin/env python3
"""What an agent probably cost, estimated from its transcript's token counts (the owner's go, 2026-12-04, mission-cost). Read only,
standard library only, no model tokens. The prices are in prices.json beside this file (US dollars per million tokens, with their source
and date); a model family with no price there is counted in tokens and named, never guessed at.

A transcript's assistant lines each carry the turn's usage: input tokens (what is not cached), cache read, cache writes (5 minutes and
1 hour) and output tokens. A turn written over several lines repeats its usage, so each message id counts once (its largest figures).
The estimate is tokens times price: no discount, no plan limit and no tool charge are known, so the page calls it an estimate.

    python3 tools/mission/cost.py PATH...      the estimate of each transcript file, one line each
"""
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
    return {"turns": 0, "max_context": 0, "models": {}}


def usage_of(records):
    """{turns, max_context, models: {model id: {input, output, cache_read, cache_write_5m, cache_write_1h, messages}}} from parsed lines (only
    assistant lines with a usage count). A message id seen on several lines counts once, with the largest of each figure."""
    by_message = {}
    anon = 0
    for record in records:
        message = record.get("message") if isinstance(record, dict) and record.get("type") == "assistant" else None
        usage = message.get("usage") if isinstance(message, dict) else None
        if not isinstance(usage, dict):
            continue
        model = message.get("model")
        if not isinstance(model, str) or not model or model == "<synthetic>":
            continue
        key = message.get("id")
        if not isinstance(key, str):
            anon += 1
            key = "anon%d" % anon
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
        seen = by_message.setdefault(key, {"model": model, **{name: 0 for name in figures}})
        for name, value in figures.items():
            seen[name] = max(seen[name], value)
    out = empty_usage()
    for seen in by_message.values():
        bucket = out["models"].setdefault(seen["model"], {"input": 0, "output": 0, "cache_read": 0, "cache_write_5m": 0,
                                                          "cache_write_1h": 0, "messages": 0})
        for name in RATES:
            bucket[name] += seen[name]
        bucket["messages"] += 1
        out["turns"] += 1
        out["max_context"] = max(out["max_context"], seen["input"] + seen["cache_read"] + seen["cache_write_5m"] + seen["cache_write_1h"])
    return out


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
