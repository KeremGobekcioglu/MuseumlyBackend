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
- Files: `wikidata_met.csv`, `wikidata_cleveland.csv`. They stay out of git and out of the Docker build context. Regenerated only on purpose.
- Queries store everything with sitelinks > 0 (raw). The ≥3 threshold is applied in code, so it can be tuned without re-querying.
- **Caveat:** for departments outside the sections, the threshold is also an import filter (§7). There it can be raised freely, but lowering it needs a museum re-import, because works between the new and the old threshold were never imported. Inside sections it can move both ways. Keep the threshold in one constant shared by the importers and the builder.

**Met** (keyed by Met object ID = our `source_id`; verify the property id before use, believed to be P3634 "The Met object ID"):

```sparql
SELECT ?item ?metId ?links WHERE {
  ?item wdt:P3634 ?metId ;
        wikibase:sitelinks ?links .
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

- **Met:** by Met object ID → `source_id`. *Why not the Met "Object Number":* it isn't unique (3,093 numbers are shared, e.g. `43.106.1` is both a blouse and *Melencolia I*).
- **Cleveland:** by `accession_number`, which is unique in `data.json` (68,832 distinct).
- **New column `accession_number`**, filled by both importers (Met "Object Number", Cleveland `accession_number`). It's the Cleveland join key and is useful for display later.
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

## 10. V9 columns (final)

`gallery`, `is_highlight`, `is_timeline_work`, `exhibition_count` (from decisions §6), plus `accession_number` TEXT, `wikidata_id` TEXT, `sitelinks` INTEGER (all nullable).

- **Trap, hard rule:** `wikidata_id` and `sitelinks` never go into either museum importer's `ON CONFLICT ... DO UPDATE SET` list. Otherwise re-running a museum import would wipe the fame data. (Same rule as the crawler columns.)

## Build order (replaces handoff step 3a)

| # | Step |
|---|---|
| 3a-1 | Re-run the Met query with Met object ID (verify the property), save both fame files |
| 3a-2 | V9 migration (columns above) |
| 3a-3 | Both importers: read the new fields + `accession_number`; import outside-department rows only if famous |
| 3a-4 | Fame importer: `UPDATE artworks SET wikidata_id, sitelinks WHERE source = ? AND (source_id or accession_number) = ?`, run after the museum imports |
| 3b | Builder: section lists (pile order §9) + `featured` list (§6), with the winner rule (§5) |

On the server: deploy, re-run the museum imports, the Met crawler for the new rows, then the fame importer, then the builder.

**Work split between the two chats (2026-12-06):** the Met chat writes V9 (all 7 columns, once, on `feature/clevelandToServer`), the Met half of 3a-3, a small shared fame-file reader both importers use, and 3a-4 for both museums. The Cleveland chat writes the Cleveland half of 3a-3, reusing that reader.

## Later, not decided

- **Full import** of Robert Lehman (→ `european`) and The Cloisters (→ `medieval`): small departments that fit existing sections. Suggested, not decided.
- **Famous-artist tier** (an unknown Monet is still a Monet): only if the sections need it.
- **Cleveland highlights:** the API's `highlight=1` filter works, though the dump has no field. A one-off ID list would fill `is_highlight` for Cleveland.
- **New museums** (Rijksmuseum, National Gallery of Art, SMK, Paris Musées): measure each with the same query (sitelinks ≥3 / ≥10 per collection), plus a check that Coil can load its images. Louvre, Uffizi, Prado, National Gallery London are not open access. AIC images are still blocked by Cloudflare in the app.
- **Featured pool as a shared source** for the game, the daily pick and the timeline's per-era preview.
