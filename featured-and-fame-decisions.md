# Featured section and fame ranking: decisions (2026-12-06)

Follows `cleveland-move-decisions.md` §4 and §6. Based on the local Wikidata coverage report of 2026-12-06 (numbers below come from it).

**Goal:** the works users see first should be ones they recognise. A loyal user sees roughly 1,000 works in six months (3 sessions a week × 15 swipes), most users far fewer. So what matters is the first few hundred works of each list, not the whole corpus.

## 1. Fame signal: Wikidata sitelinks

- **Decision:** a work's fame = its Wikidata `wikibase:sitelinks` count (how many Wikimedia pages, mostly Wikipedia articles in different languages, exist about that artwork).
- **Why:** museum fields (highlight, on display, points) measure "interesting to the museum", not "known to a regular user". Fame has to come from outside the museum.
- "Mostly empty" is expected and fine: we only need the top few hundred works. A work with no article isn't famous, so its value stays empty and it falls back to points.
- *This reverses the earlier rejection of Wikidata in decisions §6.*

## 2. Threshold: sitelinks ≥ 3

- **Decision:** a work is "famous" when sitelinks ≥ 3.
- **Why:** ≥1 is too loose (one sitelink is often just a Commons page). ≥10 is too tight (59 works in our sections). ≥3 means roughly "articles in at least a couple of languages".
- Report numbers at ≥3: Met 355 in our sections + 102 in other departments; Cleveland 30 + 30 (mostly the same Dürer prints as Met). About 450–500 distinct works after duplicates.

## 3. Fame data is a file, not a live query

- **Decision:** the Wikidata queries are run once and saved as CSV files. An importer reads them, the same pattern as the Met CSV and Cleveland `data.json`.
- **Why:** Wikidata changes daily. A frozen file gives the same order on every rebuild, and the server doesn't depend on Wikidata being up.
- Files: `wikidata_met.csv` (`qid, met_object_id, sitelinks`), `wikidata_cleveland.csv` (`qid, accession_number, sitelinks`). UTF-8 without BOM, one row per key. They stay out of git and out of the Docker build context. Regenerated only on purpose.
- **Produced by `tools/fame/build_fame_files.py`** (Python, standard library only), which is committed in the repo so the files can be rebuilt with one command. It also writes a report of what each cleaning rule (§4) dropped.
- Queries store everything with sitelinks > 0 (raw). The ≥3 threshold is applied in code, so it can be tuned without re-querying.
- **Caveat:** for departments outside the sections, the threshold is also an import filter (§7). There it can be raised freely, but lowering it needs a museum re-import, because works between the new and the old threshold were never imported. Inside sections it can move both ways. Keep the threshold in one constant shared by the importers and the builder.

**Met, query A** (P3634 = "The Met object ID", verified 2026-12-06):

```sparql
SELECT ?item ?metId ?links WHERE {
  ?item wdt:P3634 ?metId ;
        wikibase:sitelinks ?links .
  FILTER(?links > 0)
}
```

**Met, query B** (Met inventory number = CSV "Object Number"):

```sparql
SELECT ?item ?inv ?links WHERE {
  ?item p:P217 ?st ;
        wikibase:sitelinks ?links .
  ?st ps:P217 ?inv ;
      pq:P195 wd:Q160236 .
  FILTER(?links > 0)
}
```

**Cleveland** (keyed by accession number; the `pq:P195` qualifier keeps only Cleveland's own number):

```sparql
SELECT ?item ?inv ?links WHERE {
  ?item p:P217 ?st ;
        wikibase:sitelinks ?links .
  ?st ps:P217 ?inv ;
      pq:P195 wd:Q657415 .
  FILTER(?links > 0)
}
```

- Send a descriptive User-Agent. One query at a time.

## 4. Matching

- **Met: both queries, merged, then cleaned (decided 2026-12-07).** The result is keyed by Met object ID = `source_id`.
  - **A (P3634)** gives object IDs directly.
  - **B (P217)** gives Object Numbers, turned into object IDs through the Met CSV. The Object Number isn't unique (3,093 numbers are shared, e.g. `43.106.1` is both a blouse and *Melencolia I*). When a number belongs to several objects, only the object whose CSV `Object Wikidata URL` is that QID is kept; otherwise the number is skipped.
  - **Why both:** A alone missed 240 works in the section departments, 43 of them famous (*The Burghers of Calais*, the Boscoreale bedroom, Hokusai prints) plus *The Rhinoceros* outside. B alone misses works whose Wikidata inventory number is formatted differently from the CSV ("MET 31.3.166", "2006.272a" vs "2006.272a, b").
  - **Cleaning rules:**
    1. If the CSV `Object Wikidata URL` is filled and that item (after following redirects) has sitelinks > 0, only that QID counts for the object. **If the CSV item has 0 sitelinks, the matched pairs are kept** ("rule 1 fallback", revised 2026-12-07): such items are usually Met-created duplicates of the famous item (*The Burghers of Calais*' CSV item has 0, the real item 31).
    2. Items that are humans (P31 = Q5) are dropped. (Some editors put a work's Met object ID on the artist's item.)
    3. Only numeric object IDs are accepted (one P3634 value held an Object Number).
  - **Hand-checked overrides, applied last:** `tools/fame/overrides.csv` (`museum,key,qid,reason`, committed). An empty `qid` means "not famous"; a QID sets that item. Current rows (2026-12-07):

    | Key | Work | Override | Why |
    |---|---|---|---|
    | met 544531 | Facsimile Painting of Geese | not famous | a 20th-century facsimile, not the Meidum original |
    | met 337500 | Lady Lilith | not famous | the Met's is a drawing; the famous item is the painting |
    | met 454662 | Folio from the "Blue Qur'an" | Q2997010 (20) | part of a famous whole |
    | met 435773 | The Weeders | Q113946251 (3) | the CSV URL points at a different painting |

    Every script run lists rule 1 fallbacks, remaining rule 1 drops and overrides with sitelinks ≥3 in `fame_report.md`. That list is what to review after a rerun.
  - **Verified on a sample (2026-12-07, seed 20261207, 111 rows):** pairs found by both methods 30/30 correct; only-B 27/30; only-A 7/15; every WRONG case is covered by the rules above. Shared numbers skipped by B: 22, none with sitelinks ≥3. Union before cleaning: 526 objects with sitelinks ≥3 (360 in section departments, 166 outside).
  - Remaining part/whole cases (a leaf of the *Hours of Étienne Chevalier*, the Boscoreale room whose item is the villa) are accepted: they are parts of genuinely famous wholes.
  - **Final files (script run 2026-12-07 02:40), sitelinks ≥3:** Met 521 works / 447 distinct QIDs (section departments 357 / 335, other departments 164 / 112, of which Drawings and Prints 86 works / 35 QIDs); Cleveland 69 works / 57 QIDs (sections 30 / 27, other 39 / 30). 21 famous QIDs are in both museums (Dürer prints, one Hokusai). Expected `featured` size: about 480 works before the crawler's image check.
- **Cleveland:** by `accession_number`, which is unique in `data.json` (68,832 distinct).
- **New column `accession_number`**, filled by both importers (Met "Object Number", Cleveland `accession_number`). It's the Cleveland join key and is useful for display later. **V10** indexes `(source, accession_number)` (not unique: Met numbers repeat), so the Cleveland fame match doesn't scan the whole table.
- **Rejected:** the plain `wdt:P195` + `wdt:P217` query. It pulls in other museums' inventory numbers attached to the same item (contamination; it added only 11 Met / 13 Cleveland real matches).

## 5. One Wikidata item = one work, across museums

- Several rows can share one item: the four parts of the Cleveland Apollo, several impressions of one Dürer print, and the same print in both Met and Cleveland.
- **Decision:** raw `wikidata_id` and `sitelinks` are stored on every matching row (the data stays truthful). **The builder** makes sure each item counts as famous only once, on one winner row. The other rows sharing that item are treated as not famous (they fall back to points).
- **Winner rule (default, can change before the first build):** Met before Cleveland → shortest accession number (the main piece: `2004.30` over `2004.30.a`) → lowest `source_id`.

## 6. Featured section

- **Decision:** a new section, id `featured`. The app label is not decided yet (e.g. "Öne Çıkanlar", "Tanıyabileceğiniz eserler").
- **Members:** every ACCEPTED work that is famous (≥3, winner row only), from any imported department.
- **No museum turns inside featured.** Cleveland has only ~30 famous works, so 20/20 turns would run Cleveland dry within ~60 positions anyway.
- **Order:** sitelinks, highest first, with two variety rules:
  1. The same artist doesn't appear again within the last 5 works (unknown/blank artist is exempt).
  2. No more than 3 works in a row from the same group. Group = the work's section id, or its department if it has no section.
  - Greedy: take the highest remaining work that breaks neither rule; if none qualifies, take the highest remaining.
- **List key:** `featured`. No era lists for now (67 lists + 1 = 68).
- **After release:** append-only like every list. Because featured is short (~500), works appended later (e.g. from a new museum) are still reachable.

## 7. Departments outside the sections: famous works only

- **Decision:** no new American section. From departments that belong to no section, **only famous works are imported**, and they live only in `featured`.
- Examples: *Madame X*, *Washington Crossing the Delaware* (American Wing), *The Rhinoceros*, *Melencolia I* (Drawings and Prints), the Mérode Altarpiece (The Cloisters), Robert Lehman works.
- **Why:** these departments are huge and mostly dull (Drawings and Prints is tens of thousands of prints). Famous-only import brings the ~100 works that matter without flooding anything. The Met crawler only has to handle about 100 new rows.
- **Importer rule:** a row is imported when its department is in a section, **or** it appears in the fame file with sitelinks ≥3. Public domain / CC0 and the web-image rule still apply. So both museum importers read the fame file too.
- Section lists are built by the department rule, so these works never appear in a section list.

## 8. Famous works also stay in their own sections

- **Decision:** a famous work in a section department appears in `featured` **and** in its section (and era) lists. The `placements` model already allows one work in many lists.
- **Why:** a section without its best works would feel wrong. A user entering "Egypt" should still meet William the hippo.

## 9. Order inside section piles (updates decisions §6)

The 20/20 museum turns stay. Inside each department pile:

1. Boring types last: `Bound Volume`, `Coins`.
2. **Famous (≥3, winner rows), by sitelinks, highest first.**
3. Points (decisions §6 table).
4. Fixed-seed shuffle for equal points.

- **Rejected: a "famous head" at the start of every section list** (famous works first regardless of museum, then turns). The featured section replaces it.
- **Builder note:** the Met `Gallery Number` holds a few text values. `Watson Library` (28 rows) is the Met's library, not a gallery, so it doesn't earn the "on display" point. Other text values (`Petrie Ct. Café`, `in Great Hall`, `on Fifth Avenue`) are public spaces and count.

## 10. V9 columns (final)

`gallery`, `is_highlight`, `is_timeline_work`, `exhibition_count` (from decisions §6), plus `accession_number` TEXT, `wikidata_id` TEXT, `sitelinks` INTEGER (all nullable).

- **Trap, hard rule:** `wikidata_id` and `sitelinks` never go into either museum importer's `ON CONFLICT ... DO UPDATE SET` list. Otherwise re-running a museum import would wipe the fame data. (Same rule as the crawler columns.)

## Build order (replaces handoff step 3a)

| # | Step |
|---|---|
| 3a-1 | `tools/fame/build_fame_files.py`: both Met queries + merge + cleaning rules, the Cleveland query, both fame files and a report |
| 3a-2 | V9 migration (columns above) |
| 3a-3 | Both importers: read the new fields + `accession_number`; import outside-department rows only if famous |
| 3a-4 | Fame importer: per museum, in one transaction, first clear `wikidata_id` / `sitelinks`, then `UPDATE artworks SET wikidata_id, sitelinks WHERE source = ? AND (source_id or accession_number) = ?`. A full refresh, so a work that loses its fame in a newer file is cleared. Runs after the museum imports (`@Order`) |
| 3a-5 | V10: index on `(source, accession_number)` |
| 3b | Builder: section lists (pile order §9) + `featured` list (§6), with the winner rule (§5) |

On the server: deploy, re-run the museum imports, the Met crawler for the new rows, then the fame importer, then the builder.

**Work split between the two chats (2026-12-06, updated 2026-12-07):** the Met chat writes V9 (all 7 columns, once, on `feature/clevelandToServer`), the script (3a-1), the Met half of 3a-3, the shared fame-file reader both importers use, and 3a-4 for both museums. The Cleveland chat writes the Cleveland half of 3a-3, reusing that reader, and 3b.

**Status (2026-12-07):** V9 and the Met importer's four new fields are done and checked locally (highlight 964, timeline 4,434, gallery filled 25,228; status and image data untouched). The Met CSV starts with a UTF-8 BOM, which the importer now skips. The script (3a-1) is done and both fame files are built.

**Status (2026-12-08): the Met side is done and checked locally.** Met import with the fame file: 149,621 rows (149,457 section + 164 famous outside, per department exactly as the fame report). Fame import (3a-4): 2,065 Met rows updated, 521 with sitelinks ≥3, 447 distinct QIDs; *Burghers of Calais* = Q978987 (31), facsimile geese empty, *Blue Qur'an* = Q2997010 (20); a second run changed nothing (row checksum identical). The two PCs have different Met CSV versions, so row totals differ between them; build the fame file and run the import with the same CSV (on the server too).

**Status (2026-12-08): the Cleveland side is done and checked locally, so all of 3a is done.** Cleveland import: 19,105 rows (19,066 section + 39 famous outside, exactly the fame report's 39). Fame import: 364 Cleveland rows updated (of 654 entries; the rest were never imported), 69 with sitelinks ≥3. Gallery filled 5,155 (checked row by row against today's `data.json`), exhibition_count ≥3 = 3,043. V10 index added. Next: 3b.

- **Known behaviour:** a work outside the sections that later drops below the threshold keeps its row (rows are never deleted); it simply appears in no list. The fame importer skips a museum whose fame file has no entries, so an empty file can't wipe the fame columns.

## Later, not decided

- **Full import** of Robert Lehman (→ `european`) and The Cloisters (→ `medieval`): small departments that fit existing sections. Suggested, not decided.
- **Famous-artist tier** (an unknown Monet is still a Monet): only if the sections need it.
- **Cleveland highlights:** the API's `highlight=1` filter works, though the dump has no field. A one-off ID list would fill `is_highlight` for Cleveland.
- **New museums** (Rijksmuseum, National Gallery of Art, SMK, Paris Musées): measure each with the same query (sitelinks ≥3 / ≥10 per collection), plus a check that Coil can load its images. Louvre, Uffizi, Prado, National Gallery London are not open access. AIC images are still blocked by Cloudflare in the app.
- **Featured pool as a shared source** for the game, the daily pick and the timeline's per-era preview.