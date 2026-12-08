#!/usr/bin/env python3
"""Builds wikidata_met.csv, wikidata_cleveland.csv and fame_report.md.
Rules: featured-and-fame-decisions.md §3 (queries, files) and §4 (matching).
Hand-checked exceptions live in overrides.csv next to this script."""

import argparse
import csv
import json
import re
import time
import urllib.error
import urllib.parse
import urllib.request
from collections import Counter, defaultdict
from pathlib import Path

USER_AGENT = ("artwork-fame-builder/1.0 "
              "(https://github.com/KeremGobekcioglu/MuseumlyBackend) python-urllib")
SPARQL_URL = "https://query.wikidata.org/sparql"
API_URL = "https://www.wikidata.org/w/api.php"
FAMOUS = 3  # only used by the report; the files keep everything > 0
OVERRIDES = Path(__file__).with_name("overrides.csv")

# Copied from MetDepartment.java (csvName) and Section.java (Cleveland names). Keep in step.
MET_SECTION_DEPARTMENTS = {
    "Ancient West Asian Art", "Arts of Africa, Oceania, and the Americas", "Asian Art",
    "Egyptian Art", "European Paintings", "European Sculpture and Decorative Arts",
    "Greek and Roman Art", "Islamic Art", "Medieval Art",
}
CLEVELAND_SECTION_DEPARTMENTS = {
    "Egyptian and Ancient Near Eastern Art", "Greek and Roman Art", "Islamic Art", "Medieval Art",
    "European Painting and Sculpture", "Modern European Painting and Sculpture",
    "Chinese Art", "Japanese Art", "Korean Art", "Indian and Southeast Asian Art",
    "African Art", "Oceania", "Art of the Americas",
}

QUERY_MET_A = """SELECT ?item ?metId ?links WHERE {
  ?item wdt:P3634 ?metId ; wikibase:sitelinks ?links .
  FILTER(?links > 0)
}"""
# Q160236 = the Met, Q657415 = Cleveland. The pq:P195 qualifier skips other museums' numbers.
QUERY_INVENTORY = """SELECT ?item ?inv ?links WHERE {
  ?item p:P217 ?st ; wikibase:sitelinks ?links .
  ?st ps:P217 ?inv ; pq:P195 wd:%s .
  FILTER(?links > 0)
}"""


def fetch_json(url, params):
    """POSTs one request, then pauses so Wikidata gets at most one per second."""
    request = urllib.request.Request(
        url, data=urllib.parse.urlencode(params).encode(),
        headers={"User-Agent": USER_AGENT, "Accept": "application/json"})
    for attempt in range(1, 5):
        try:
            with urllib.request.urlopen(request, timeout=120) as response:
                result = json.load(response)
            time.sleep(1)
            return result
        except urllib.error.HTTPError as error:
            if attempt == 4 or error.code not in (429, 500, 502, 503, 504):
                raise
            time.sleep(int(error.headers.get("Retry-After") or 10 * attempt))


def sparql(query, key_name):
    """Returns a set of (qid, key, sitelinks)."""
    result = fetch_json(SPARQL_URL, {"query": query, "format": "json"})
    return {(row["item"]["value"].rsplit("/", 1)[-1], row[key_name]["value"].strip(),
             int(row["links"]["value"]))
            for row in result["results"]["bindings"]}


def fetch_entities(qids, props):
    """wbgetentities, 50 ids per call. Keyed by the requested qid, also when it redirects."""
    entities = {}
    ordered = sorted(qids)
    for start in range(0, len(ordered), 50):
        result = fetch_json(API_URL, {"action": "wbgetentities", "format": "json",
                                      "props": props, "ids": "|".join(ordered[start:start + 50])})
        if "error" in result:
            raise RuntimeError(f"wbgetentities failed: {result['error']}")
        for key, entity in result["entities"].items():
            entities[entity.get("redirects", {}).get("from", key)] = entity
    missing = set(ordered) - set(entities)
    if missing:
        raise RuntimeError(f"wbgetentities returned nothing for: {sorted(missing)[:10]}")
    return entities


def find_humans(qids):
    humans = set()
    for qid, entity in fetch_entities(qids, "claims").items():
        for claim in entity.get("claims", {}).get("P31", []):
            value = claim["mainsnak"].get("datavalue", {}).get("value", {})
            if claim["rank"] != "deprecated" and value.get("id") == "Q5":
                humans.add(qid)
    return humans


def read_met(path):
    """All CSV rows (public domain or not), by Object ID and by Object Number."""
    objects, ids_by_number = {}, defaultdict(set)
    with open(path, encoding="utf-8-sig", newline="") as file:
        for row in csv.DictReader(file):
            object_id, number = row["Object ID"].strip(), row["Object Number"].strip()
            url = row["Object Wikidata URL"].strip()
            objects[object_id] = {
                "title": row["Title"], "artist": row["Artist Display Name"].replace("|", "; "),
                "department": row["Department"], "public": row["Is Public Domain"] == "True",
                "url_qid": url.rstrip("/").rsplit("/", 1)[-1] if url else None}
            ids_by_number[number].add(object_id)
    return objects, ids_by_number


def read_cleveland(path):
    """CC0 records that have a web image, by accession number."""
    with open(path, encoding="utf-8-sig") as file:
        records = json.load(file)
    works = {}
    for record in records:
        web_url = ((record.get("images") or {}).get("web") or {}).get("url")
        if record.get("share_license_status") != "CC0" or not (web_url or "").strip():
            continue
        creators = record.get("creators") or []
        works[record["accession_number"].strip()] = {
            "title": record.get("title") or "", "department": record.get("department") or "",
            "artist": creators[0].get("description", "") if creators else ""}
    return works, len(records)


def resolve_inventory(rows_b, objects, ids_by_number):
    """Turns Object Numbers into object ids; a shared number needs the CSV URL to decide."""
    pairs, stats = [], Counter()
    for qid, number, links in sorted(rows_b):
        ids = ids_by_number.get(number, set())
        if not ids:
            stats["number not in CSV"] += 1
            continue
        if len(ids) > 1:
            ids = {i for i in ids if objects[i]["url_qid"] == qid}
            if len(ids) != 1:
                stats["shared number skipped"] += 1
                stats["shared number skipped, ≥3"] += links >= FAMOUS
                continue
            stats["shared number resolved by URL"] += 1
        pairs.append((next(iter(ids)), qid, links))
    return pairs, stats


def merge_pairs(pairs):
    """One entry per (object, qid): {object_id: {qid: sitelinks}}."""
    merged = defaultdict(dict)
    for object_id, qid, links in pairs:
        merged[object_id][qid] = max(links, merged[object_id].get(qid, 0))
    return merged


def drop_non_numeric(merged, dropped):
    """Rule 3."""
    for object_id in [i for i in merged if not re.fullmatch(r"[0-9]+", i)]:
        for qid, links in merged.pop(object_id).items():
            dropped.append({"rule": 3, "key": object_id, "qid": qid, "links": links})


def apply_csv_url(merged, objects, dropped, fallbacks, stats):
    """Rule 1: a CSV QID with sitelinks beats every other; with none, the matches stay."""
    wanted = {}
    for object_id, candidates in merged.items():
        url_qid = objects.get(object_id, {}).get("url_qid")
        if not url_qid:
            continue
        if re.fullmatch(r"Q[0-9]+", url_qid):
            wanted[object_id] = url_qid
        else:
            stats["CSV URL not a QID (ignored)"] += 1
    entities = fetch_entities({q for i, q in wanted.items() if q not in merged[i]}, "sitelinks")

    for object_id, url_qid in wanted.items():
        candidates = merged[object_id]
        links = candidates.get(url_qid)
        if links is None:
            entity = entities[url_qid]
            # A merged item keeps its old id in the CSV; follow it to the current one.
            if "redirects" in entity:
                stats["CSV QID was a redirect"] += 1
                url_qid = entity["redirects"]["to"]
            links = candidates.get(url_qid)
            if links is None:
                links = len(entity.get("sitelinks", {}))
                if not links:
                    stats["rule 1 fallback"] += 1
                    fallbacks.extend({"key": object_id, "qid": q, "links": n, "csv_qid": url_qid}
                                     for q, n in candidates.items())
                    continue
                stats["URL QID added"] += 1
        for qid, other in candidates.items():
            if qid != url_qid:
                dropped.append({"rule": 1, "key": object_id, "qid": qid, "links": other,
                                "replacement": f"{url_qid} ({links})"})
        merged[object_id] = {url_qid: links}


def drop_humans(merged, dropped):
    """Rule 2."""
    humans = find_humans({qid for candidates in merged.values() for qid in candidates})
    for key in list(merged):
        for qid in [q for q in merged[key] if q in humans]:
            dropped.append({"rule": 2, "key": key, "qid": qid, "links": merged[key].pop(qid)})
        if not merged[key]:
            del merged[key]


def read_overrides():
    with open(OVERRIDES, encoding="utf-8-sig", newline="") as file:
        rows = list(csv.DictReader(file))
    unknown = {row["museum"] for row in rows} - {"met", "cleveland"}
    if unknown:
        raise ValueError(f"unknown museum in {OVERRIDES.name}: {unknown}")
    return rows


def apply_overrides(museum, merged, known_links):
    """Last word per key: an empty qid removes it, otherwise that QID replaces the matches."""
    rows = [row for row in read_overrides() if row["museum"] == museum]
    fetched = fetch_entities({r["qid"] for r in rows if r["qid"] and r["qid"] not in known_links},
                             "sitelinks")
    applied = []
    for row in rows:
        key, qid = row["key"], row["qid"]
        before = ", ".join(f"{q} ({n})" for q, n in merged.pop(key, {}).items()) or "not matched"
        after = "removed"
        if qid:
            links = known_links.get(qid)
            if links is None:
                links = len(fetched[qid].get("sitelinks", {}))
                qid = fetched[qid].get("redirects", {}).get("to", qid)
            after = f"{qid} ({links})"
            if links:
                merged[key] = {qid: links}
            else:
                after += ", no sitelinks so not written"
        applied.append({"key": key, "before": before, "after": after, "reason": row["reason"]})
    return applied


def best_per_key(merged):
    """{key: (qid, sitelinks)}; most sitelinks wins, then the lowest QID."""
    return {key: min(c.items(), key=lambda item: (-item[1], int(item[0][1:])))
            for key, c in merged.items()}


def count_step(steps, name, merged):
    pairs = [links for candidates in merged.values() for links in candidates.values()]
    steps.append((name, len(pairs), len(merged), sum(links >= FAMOUS for links in pairs)))


def build_met(args):
    objects, ids_by_number = read_met(args.met_csv)
    rows_a = sparql(QUERY_MET_A, "metId")
    rows_b = sparql(QUERY_INVENTORY % "Q160236", "inv")
    pairs_a = [(object_id, qid, links) for qid, object_id, links in rows_a]
    pairs_b, stats = resolve_inventory(rows_b, objects, ids_by_number)

    notes = [f"CSV rows: {len(objects)}; public domain: {sum(o['public'] for o in objects.values())}",
             f"Query A rows: {len(rows_a)}; query B rows: {len(rows_b)}; B resolved: {len(pairs_b)}"]
    steps, dropped, fallbacks = [], [], []
    merged = merge_pairs(pairs_a + pairs_b)
    count_step(steps, "Union of A and B", merged)
    drop_non_numeric(merged, dropped)
    count_step(steps, "After rule 3 (numeric id)", merged)
    apply_csv_url(merged, objects, dropped, fallbacks, stats)
    count_step(steps, "After rule 1 (CSV URL)", merged)
    drop_humans(merged, dropped)
    count_step(steps, "After rule 2 (human)", merged)
    applied = apply_overrides("met", merged, {qid: links for qid, _, links in rows_a | rows_b})
    count_step(steps, "After overrides", merged)

    final = {k: v for k, v in best_per_key(merged).items() if k in objects and objects[k]["public"]}
    stats["objects not in CSV"] = sum(k not in objects for k in merged)
    stats["objects not public domain"] = sum(k in objects and not objects[k]["public"] for k in merged)
    count_step(steps, "Final (public domain, one row per object)",
               {k: dict([v]) for k, v in final.items()})
    return {"name": "Met", "final": final, "info": objects, "steps": steps, "dropped": dropped,
            "stats": stats, "notes": notes, "sections": MET_SECTION_DEPARTMENTS,
            "fallbacks": fallbacks, "applied": applied}


def build_cleveland(args):
    works, total = read_cleveland(args.cleveland_json)
    rows = sparql(QUERY_INVENTORY % "Q657415", "inv")
    notes = [f"data.json records: {total}; CC0 with web image: {len(works)}",
             f"Query rows: {len(rows)}"]
    steps, dropped, stats = [], [], Counter()
    everything = merge_pairs((number, qid, links) for qid, number, links in rows)
    count_step(steps, "Query result", everything)
    merged = {k: v for k, v in everything.items() if k in works}
    stats["accession numbers not in CC0 + image records"] = len(everything) - len(merged)
    count_step(steps, "Accession number in CC0 + image records", merged)
    drop_humans(merged, dropped)
    count_step(steps, "After rule 2 (human)", merged)
    applied = apply_overrides("cleveland", merged, {qid: links for qid, _, links in rows})
    count_step(steps, "After overrides", merged)
    # An override must not bring in a record that is not CC0 with a web image.
    final = {k: v for k, v in best_per_key(merged).items() if k in works}
    count_step(steps, "Final (one row per accession number)",
               {k: dict([v]) for k, v in final.items()})
    return {"name": "Cleveland", "final": final, "info": works, "steps": steps, "dropped": dropped,
            "stats": stats, "notes": notes, "sections": CLEVELAND_SECTION_DEPARTMENTS,
            "fallbacks": [], "applied": applied}


def write_fame_csv(path, key_column, final, sort_key):
    with open(path, "w", encoding="utf-8", newline="") as file:
        writer = csv.writer(file, lineterminator="\n")
        writer.writerow(["qid", key_column, "sitelinks"])
        for key in sorted(final, key=sort_key):
            writer.writerow([final[key][0], key, final[key][1]])


def table(header, rows):
    def line(cells):
        return "| " + " | ".join(" ".join(str(c).split()).replace("|", "\\|") for c in cells) + " |"
    return [line(header), "|" + "---|" * len(header)] + [line(r) for r in rows] + [""]


def museum_report(museum):
    name, final, info = museum["name"], museum["final"], museum["info"]
    out = [f"## {name}", ""] + [f"- {n}" for n in museum["notes"]] + [""]
    out += table(["Step", "Pairs", "Keys", "Pairs ≥3"], museum["steps"])
    by_rule = Counter(d["rule"] for d in museum["dropped"])
    famous_by_rule = Counter(d["rule"] for d in museum["dropped"] if d["links"] >= FAMOUS)
    rules = (3, 1, 2) if name == "Met" else (2,)
    out += table(["Rule", "Pairs dropped", "of which ≥3"],
                 [(r, by_rule[r], famous_by_rule[r]) for r in rules])
    out += table(["Other counts", "Value"], sorted(museum["stats"].items()))

    def work(key):
        return info.get(key, {})

    def section(title, header, rows):
        return [f"### {name}: {title}", ""] + (table(header, rows) if rows else ["None.", ""])

    def drops(rules):
        found = [d for d in museum["dropped"] if d["rule"] in rules and d["links"] >= FAMOUS]
        return [(d["rule"], work(d["key"]).get("title", "—"), work(d["key"]).get("department", "—"),
                 d["key"], d["qid"], d["links"], d.get("replacement", ""))
                for d in sorted(found, key=lambda d: (d["rule"], -d["links"], d["key"]))]

    header = ["Rule", "Title", "Department", "Key", "QID", "Links", "Replaced by (links)"]
    out += section("remaining rule 1 drops, sitelinks ≥3", header, drops((1,)))
    out += section("rule 2 and 3 drops, sitelinks ≥3", header, drops((2, 3)))
    kept = sorted((f for f in museum["fallbacks"] if f["links"] >= FAMOUS),
                  key=lambda f: (-f["links"], f["key"]))
    out += section(
        "rule 1 fallbacks, sitelinks ≥3",
        ["Title", "Department", "Key", "Matched QID", "Links", "CSV QID (0 links)", "In file"],
        [(work(f["key"]).get("title", "—"), work(f["key"]).get("department", "—"), f["key"],
          f["qid"], f["links"], f["csv_qid"], final.get(f["key"], ("no",))[0]) for f in kept])
    out += section("overrides applied", ["Key", "Title", "Before → after", "Reason"],
                   [(a["key"], work(a["key"]).get("title", "—"),
                     f"{a['before']} → {a['after']}", a["reason"]) for a in museum["applied"]])

    famous = {k: v[0] for k, v in final.items() if v[1] >= FAMOUS}

    def counts(label, keys):
        return (label, len(keys), len({famous[k] for k in keys}))

    inside = [k for k in famous if info[k]["department"] in museum["sections"]]
    outside = [k for k in famous if info[k]["department"] not in museum["sections"]]
    departments = Counter(info[k]["department"] for k in outside)
    out += section(
        "final works with sitelinks ≥3", ["Departments", "Works", "Distinct QIDs ≥3"],
        [counts("All", list(famous)), counts("Section departments", inside),
         counts("Other departments", outside)]
        + [counts(f"Other: {d}", [k for k in outside if info[k]["department"] == d])
           for d, _ in departments.most_common()])

    out += [f"### {name}: top 30", ""]
    top = sorted(final, key=lambda k: (-final[k][1], k))[:30]
    out += table(["#", "Title", "Artist", "Department", "Links"],
                 [(i, info[k]["title"], info[k]["artist"], info[k]["department"], final[k][1])
                  for i, k in enumerate(top, 1)])
    return out


def shared_report(met, cleveland):
    def by_qid(museum):
        result = {}
        for key, (qid, links) in sorted(museum["final"].items()):
            result.setdefault(qid, (links, museum["info"][key]["title"]))
        return result

    in_met, in_cleveland = by_qid(met), by_qid(cleveland)
    shared = sorted(set(in_met) & set(in_cleveland), key=lambda q: (-in_met[q][0], q))
    famous = sum(in_met[q][0] >= FAMOUS for q in shared)
    return ["## QIDs in both files", "", f"{len(shared)} QIDs, {famous} of them with ≥3.", ""] + table(
        ["QID", "Met title", "Cleveland title", "Links"],
        [(q, in_met[q][1], in_cleveland[q][1], in_met[q][0]) for q in shared[:10]])


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--met-csv", required=True, type=Path)
    parser.add_argument("--cleveland-json", required=True, type=Path)
    parser.add_argument("--out-dir", required=True, type=Path)
    args = parser.parse_args()
    args.out_dir.mkdir(parents=True, exist_ok=True)

    met, cleveland = build_met(args), build_cleveland(args)
    write_fame_csv(args.out_dir / "wikidata_met.csv", "met_object_id", met["final"], int)
    write_fame_csv(args.out_dir / "wikidata_cleveland.csv", "accession_number",
                   cleveland["final"], str)
    report = ["# Fame files report", "", f"Generated {time.strftime('%Y-%m-%d %H:%M')}.", ""]
    report += museum_report(met) + museum_report(cleveland) + shared_report(met, cleveland)
    (args.out_dir / "fame_report.md").write_text("\n".join(report), encoding="utf-8")
    print(f"Wrote 3 files to {args.out_dir.resolve()}")


if __name__ == "__main__":
    main()
