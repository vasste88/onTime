"""
Rebuilds the line list app/src/main/assets/lines.json from BKK's GTFS feed.

Usage, from the root of the repository:
    python -I tools/lines.py path/to/budapest_gtfs.zip            # write the list, print what changed
    python -I tools/lines.py path/to/budapest_gtfs.zip --dry-run  # only print what would change

The feed: https://go.bkk.hu/api/static/v1/public-gtfs/budapest_gtfs.zip (about 70 MB). Its
feed_info.txt says until when it is valid; BKK publishes a new one every few weeks.

What goes in: every metro, tram, trolleybus and bus line with a regular (4-digit) route id, so no
special services (the "❆" holiday routes, replacement buses, depot runs). For each: its two termini,
from route_desc ("Kelenföld vasútállomás M / Bécsi út / Vörösvári út"), split where both halves are
stop names, BKK's colors, and the route id as BKK's API writes it ("BKK_" + the feed's id).
Order: BKK's route_sort_order.

lines.json is built into the app. An app built with ontime.linesUrl (see gradle.properties) also downloads the
file from that address about once a week, so a new list reaches users without an app release.
"""
import argparse
import collections
import csv
import io
import json
import os
import re
import sys
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "app", "src", "main", "assets", "lines.json")
TYPES = {"1": "SUBWAY", "0": "TRAM", "11": "TROLLEYBUS", "3": "BUS"}


def read(z, name):
    return list(csv.DictReader(io.StringIO(z.read(name).decode("utf-8-sig"))))


def termini(desc, names, heads):
    """'A / B' -> [A, B], choosing among the ' / ' positions the split whose halves are stop names."""
    parts = desc.split(" / ")
    if len(parts) == 1:
        return [desc.strip(), ""]
    best, best_score = None, -1
    for i in range(1, len(parts)):
        a, b = " / ".join(parts[:i]).strip(), " / ".join(parts[i:]).strip()
        score = sum(2 if x in names else (1 if any(h.startswith(x[:8]) for h in heads) else 0) for x in (a, b))
        if score > best_score:
            best, best_score = [a, b], score
    return best


def build(zip_path):
    z = zipfile.ZipFile(zip_path)
    info = read(z, "feed_info.txt")[0]
    names = {s["stop_name"] for s in read(z, "stops.txt")}
    heads = collections.defaultdict(set)
    for t in read(z, "trips.txt"):
        heads[t["route_id"]].add(t["trip_headsign"])
    lines = {}
    for r in sorted(read(z, "routes.txt"), key=lambda r: int(r["route_sort_order"] or 0)):
        if r["route_type"] not in TYPES or not re.fullmatch(r"\d{4}", r["route_id"]):
            continue
        key = TYPES[r["route_type"]] + ":" + r["route_short_name"]
        if key in lines:  # the same line under a second route id: keep the first
            continue
        a, b = termini(r["route_desc"], names, heads[r["route_id"]])
        lines[key] = [a, b, r["route_color"].upper() or "009EE3", r["route_text_color"].upper() or "FFFFFF", "BKK_" + r["route_id"]]
    return info, lines


def write_json(info, lines):
    """One line of text per BKK line, so a diff shows what changed."""
    end = info["feed_end_date"]
    rows = []
    for k, (a, b, c, t, route) in lines.items():
        typ, sn = k.split(":", 1)
        rows.append(json.dumps({"type": typ, "sn": sn, "route": route, "ends": [x for x in (a, b) if x], "color": c, "text": t},
                               ensure_ascii=False))
    return ('{"version": %s, "validTo": "%s-%s-%s", "lines": [\n' % (json.dumps(info["feed_version"]), end[:4], end[4:6], end[6:])
            + ",\n".join(rows) + "\n]}\n")


def old_json():
    """The list now in lines.json, to report what changes."""
    if not os.path.exists(OUT):
        return {}
    old = json.load(open(OUT, encoding="utf-8"))
    return {f"{l['type']}:{l['sn']}": (l["ends"] + ["", ""])[:2] + [l["color"], l["text"], l["route"]] for l in old["lines"]}


def main():
    ap = argparse.ArgumentParser(description="Rebuild the line table from the BKK GTFS feed")
    ap.add_argument("zip", help="budapest_gtfs.zip")
    ap.add_argument("--dry-run", action="store_true", help="only report the changes")
    args = ap.parse_args()
    sys.stdout.reconfigure(encoding="utf-8")

    info, lines = build(args.zip)
    old = old_json()
    added = [k for k in lines if k not in old]
    removed = [k for k in old if k not in lines]
    changed = [k for k in lines if k in old and lines[k] != old[k]]
    print(f"Feed {info['feed_version']}, valid {info['feed_start_date']}..{info['feed_end_date']}: {len(lines)} lines")
    print("  added:  ", ", ".join(added) or "-")
    print("  removed:", ", ".join(removed) or "-")
    for k in changed:
        print(f"  changed: {k}: {old[k]} -> {lines[k]}")
    if args.dry_run:
        return

    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    open(OUT, "w", encoding="utf-8", newline="\n").write(write_json(info, lines))
    print("wrote", os.path.normpath(OUT))


if __name__ == "__main__":
    main()
