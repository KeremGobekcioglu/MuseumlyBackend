# Met fame file + codebase questions

Read-only and local-only. No tracked files were changed. There were no migrations, no commits and no DB writes, and the VPS was not touched. The local Postgres was not used, because the code answers Part B. Outputs are in `~/museumly-scratch/`.

- **Wikidata:** `https://query.wikidata.org/sparql` with User-Agent `MuseumlyResearch/0.1 (local research script)` and no email. 3 queries in total, one at a time with a 5 s pause between them.
- **Met CSV:** `~/museumly-data/MetObjects.csv`, which has the same size as the copy in the repo root. Python's csv module reads it as 502,949 records. The earlier report said 503,073; I did not look into the difference.

## Part A: Met fame file

### A1. Property check
`wd:P3634` has the label **"The Met object ID"** and the description "object identifier for artworks at the Metropolitan Museum of Art". The property is correct.

### A2. Query and file
- The query is exactly the one in the task. It returned HTTP 200 in about 11 s.
- File: `~/museumly-scratch/wikidata_met_by_id.csv` (columns `qid, met_object_id, sitelinks`)
- Raw SPARQL output: `~/museumly-scratch/raw_met_by_id.csv`

### A3. Counts

**Mapping**

| | |
|---|---|
| Total rows | **2,967** |
| Distinct object ids / distinct QIDs | 2,964 / 2,767 |
| Object ids → more than one QID | **2**: `437056` → Q22443796, Q3937623, Q3937669 (Portinari portraits); `441672` → Q19911435, Q78632682 |
| QIDs → more than one object id | **108**, max **6** (Q18339642). Next: Q18338533, Q18338546, Q3874565, Q18338466 with 5 each |
| Non-numeric object id | 1: `1999.184.1` (this looks like an Object Number entered as P3634) |

**Against the Met CSV**

| | |
|---|---|
| Object ids found in the CSV | **2,921** (43 not found, e.g. 21387, 21393, 39097, 896688, 267958) |
| …of which `Is Public Domain = True` | **2,677** |
| …public domain and in the 9 section departments | 1,665 |
| CSV `Object Wikidata URL` on the 2,921 rows | 2,805 agree with the QID, 53 disagree, 63 empty |

**Public-domain matches by sitelinks threshold**

An object with several QIDs counts at its max sitelinks. The QID column counts distinct QIDs at or above the threshold.

| Group | Objects ≥3 | QIDs ≥3 | Objects ≥10 | QIDs ≥10 |
|---|---|---|---|---|
| (a) 9 section departments | 315 | 316 | 56 | 56 |
| (b) Other departments | 127 | 105 | 23 | 23 |

The QID count in (a) is one higher than the object count because object 437056 has 3 QIDs. In (b) the object count is higher because of print impressions: Drawings and Prints has 50 objects for 29 QIDs.

**(b) Other departments, distinct QIDs (public domain only)**

| Department | QIDs (any) | QIDs ≥3 | QIDs ≥10 | Top titles (sitelinks) |
|---|---|---|---|---|
| The American Wing | 356 | 42 | 10 | Madame X (27); Washington Crossing the Delaware (24); Beauty Revealed (23); Heart of the Andes (17); The Chess Players (13) |
| Drawings and Prints | 195 | 29 | 5 | Melencolia I (28); Knight, Death, and the Devil (20); The Three Crosses (13); Adam and Eve (11); Arch of Honor (10) |
| Robert Lehman Collection | 107 | 15 | 4 | The Annunciation (15); Princesse de Broglie (13); A Goldsmith in his Shop (12); The Right Hand of God… (10); Christ Carrying the Cross (7) |
| The Cloisters | 51 | 11 | 4 | Merode Altarpiece (19); Belles Heures of Jean de France (13); Hours of Jeanne d'Evreux (11); The Antioch "Chalice" (10); Hebrew Bible (5) |
| Arms and Armor | 12 | 4 | 0 | Helmet of Eight Plates in the Korean Style (6); Armor of Henry II (5); Armor of Ferdinand I (5); Armor of Ashikaga Takauji (3) |
| Photographs | 8 | 2 | 0 | A Harvest of Death, Gettysburg (5); Alice Liddell as "The Beggar Maid" (5) |
| Musical Instruments | 16 | 1 | 0 | Endongo (Lyre) (4) |
| Modern and Contemporary Art | 5 | 1 | 0 | Jeanne Hébuterne (5) |
| Costume Institute | 52 | 0 | 0 | |
| The Libraries | 19 | 0 | 0 | |
| **Total (distinct)** | | **105** | **23** | |

The Rhinoceros (34) appeared under Drawings and Prints in the earlier report but is not in this file. Its QID, Q748518, has no P3634 among items with sitelinks > 0. It was matched earlier through Object Numbers `19.73.159` and `60.708.157`.

**(a) Section departments, for reference (distinct QIDs)**

| Department | QIDs (any) | ≥3 | ≥10 |
|---|---|---|---|
| European Paintings | 856 | 260 | 48 |
| European Sculpture and Decorative Arts | 201 | 6 | 1 |
| Asian Art | 171 | 17 | 3 |
| Islamic Art | 140 | 4 | 0 |
| Greek and Roman Art | 139 | 9 | 1 |
| Medieval Art | 78 | 2 | 0 |
| Egyptian Art | 65 | 11 | 3 |
| Arts of Africa, Oceania, and the Americas | 8 | 4 | 0 |
| Ancient West Asian Art | 6 | 3 | 0 |

The full per-department output, including top-5 lists, is in `~/museumly-scratch/analysis.json`.

### A4. Comparison with the inventory-number match

**`matched_met.csv` no longer exists.** Neither it nor any of the earlier `wikidata_met*.csv` files is on this machine; `~/museumly-scratch/` did not exist before this run. I rebuilt it this way:
- I re-ran the earlier qual query (P217 with `pq:P195 wd:Q160236`, sitelinks > 0) once. It returned **3,343 rows, 3,338 inventory numbers and 3,029 QIDs**, the same as the earlier report. Raw output: `~/museumly-scratch/raw_met_qual_rerun.csv`.
- I applied the earlier method to the CSV rows that the importer keeps (public domain and the 9 departments, 149,457 rows):
  - an exact Object Number match;
  - when the number is shared by several Object IDs, only the row whose `Object Wikidata URL` is one of the QIDs.
- Result: **1,883 objects** (the earlier report had 1,903, counted against the 149,484 DB rows). Rebuilt file: `~/museumly-scratch/matched_met_rebuilt.csv`.

**Comparison by Met object id (public domain, 9 section departments)**

| | Objects | ≥3 | ≥10 |
|---|---|---|---|
| Found by both | 1,643 (1,639 with the same QID) | 311 | 56 |
| Found now (P3634), not then | **22** | 4 | 0 |
| Found then (inventory number), not now | **240** | 43 | 1 |

- **Found then but not now:** for all 240, the QID has no P3634 statement among items with sitelinks > 0.
- **Found now but not then:** 19 of the 22 have an Object Number that isn't in the qual results, and the other 3 have one that is.

**Found now, not then (top 10 by sitelinks)**

| Object ID | QID | Sitelinks | Department | Title | Object Number |
|---|---|---|---|---|---|
| 73299 | Q43253299 | 6 | Asian Art | Ten Thousand Miles along the Yellow River | 2006.272a, b |
| 314034 | Q55625155 | 5 | Arts of Africa, Oceania, and the Americas | Lupona (royal seat) | 1979.290 |
| 326623 | Q29384509 | 4 | Ancient West Asian Art | Rhyton terminating in the forepart of a wild cat | 1979.447a, b |
| 544442 | Q5839573 | 3 | Egyptian Art | Sphinx of Hatshepsut | 31.3.166 |
| 544232 | Q6067946 | 2 | Egyptian Art | Pectoral and Necklace of Sithathoryunet | 16.1.3a, b |
| 40525 | Q44741449 | 2 | Asian Art | Clothing box decorated with peony scrolls | 2015.500.3.3a, b |
| 231788 | Q56599585 | 2 | European Sculpture and Decorative Arts | Woman from the French Colonies | 2006.112a–c |
| 446540 | Q109100182 | 1 | Islamic Art | Qur'an of Ibrahim Sultan | 13.228.2 |
| 441373 | Q59296803 | 1 | European Paintings | Girl in a Courtyard, Algiers | 2016.806 |
| 910384 | Q135231266 | 1 | European Paintings | A Book Peddler | 2024.303 |

**Found then, not now (top 10 by sitelinks)**

| Object ID | QID | Sitelinks | Department | Title | Object Number |
|---|---|---|---|---|---|
| 207812 | Q978987 | 31 | European Sculpture and Decorative Arts | The Burghers of Calais | 1989.407 |
| 247017 | Q682404 | 9 | Greek and Roman Art | Cubiculum from the Villa of P. Fannius Synistor at Boscoreale | 03.14.13a–g |
| 544531 | Q3349925 | 8 | Egyptian Art | Facsimile Painting of Geese, Tomb of Nefermaat and Itet | 31.6.8 |
| 55227 | Q18173387 | 6 | Asian Art | Surugadai in Edo (Thirty-six Views of Mount Fuji) | JP1287 |
| 56395 | Q18173387 | 6 | Asian Art | Surugadai in Edo (same print, second impression) | JP2995 |
| 55289 | Q18173386 | 5 | Asian Art | Under the Mannen Bridge at Fukagawa | JP1332 |
| 56387 | Q18173386 | 5 | Asian Art | Under the Mannen Bridge at Fukagawa (second impression) | JP2983 |
| 55740 | Q18173408 | 4 | Asian Art | Sazai Hall at the Temple of the Five Hundred Arhats | JP2984 |
| 37321 | Q18173408 | 4 | Asian Art | Sazai Hall… (second impression) | JP1335 |
| 56390 | Q18173389 | 4 | Asian Art | Senju in Musashi Province | JP2988 |

## Part B: codebase (`feature/clevelandToServer` @ 6ab6c2d)

### B1. How `department` is stored, and where the filter runs
- **Storage:** the raw CSV `Department` string, stripped of whitespace. Blank values become null.
  - `MetCsvMapper.toRow` calls `clean(record.get("Department"))` (`src/main/java/com/kg/museumly/backend/parser/MetCsvMapper.java:23`).
  - `MetArtworkWriter` writes it to `artworks.department` (`parser/MetArtworkWriter.java:49`).
  - The column is `TEXT NOT NULL` (`V3__create_artworks_table.sql:9`). The only CHECK constraint is on `status`; there is none on department.
  - No department id or enum name is stored.
- **Filter location:** only `MetCsvImportRunner.run`, before the mapper is called (`parser/MetCsvImportRunner.java:71-79`):
  - `Is Public Domain` must equal `"True"`;
  - `Department` must be in `DEPARTMENTS`.
  - The mapper and the writer don't filter.
- **Driven by `MetDepartment`:** yes. `DEPARTMENTS = MetDepartment.csvNames()` (`MetCsvImportRunner.java:29`), the set of the 9 enum `csvName` strings.
- **A row from "The American Wing":**
  - The runner skips it silently with `continue`. It isn't counted in `kept` and is never mapped.
  - If it reached the mapper or writer directly, neither would reject it, and the DB has no constraint on the value.
  - Downstream code would not serve it:
    - `GET /artworks` takes an int `department` and resolves it through `MetDepartment.fromMetId`. Unknown ids return 400 `INVALID_DEPARTMENT` (`controller/MetArtworkController.java:33-37`).
    - `MetArtworkService` queries by `department.getCsvName()` (`service/MetArtworkService.java:33`).
    - `Section` lists only `MetDepartment` values (`section/Section.java:14-32`).

### B2. How the Met crawler picks rows
- `MetEnrichmentWorker.tick()` runs every 1 s (`@Scheduled(fixedDelay = 1000)`). It calls `MetCandidatePicker.pickNext(targetPerDepartment)`.
- `PICK_SQL` (`crawler/MetCandidatePicker.java:14-29`) does the following:
  - `source = 'met'`, and status `DISCOVERED`, or `FAILED` with `next_attempt_at <= now()`;
  - `a.department IN (SELECT d.department FROM artworks d WHERE d.source='met' GROUP BY d.department HAVING COUNT(*) FILTER (WHERE d.status='ACCEPTED') < ?)`;
  - `DISTINCT ON (a.department) … ORDER BY a.department, a.id`, which gives one row per department per tick, lowest id first.
- **Target per department:** `museumly.crawler.met.target-per-department` is `2` in `application.yaml`. `application-prod.yaml` doesn't override it, and the crawler is `enabled: true`.
- **Department list:** comes from the department values in the DB, not from `MetDepartment`. Neither the picker, `MetObjectClassifier` nor `MetEnrichmentWriter` refers to department.
- **Answer:** yes. DISCOVERED rows from a department outside `MetDepartment` would be picked up, one per tick, until that department reaches `target` ACCEPTED rows. Today none exist, because the importer never writes them.

### B3. Met CSV columns read today
- `MetCsvMapper` reads these columns:
  - `Object ID`, `Department`, `Title`, `Object Name`
  - `Artist Display Name`, `Artist Display Bio`
  - `Object Date`, `Object Begin Date`, `Object End Date`
  - `Classification`, `Medium`, `Dimensions`, `Credit Line`, `Culture`, `Period`
- `MetCsvImportRunner` also reads `Is Public Domain` and `Department` for the filter.
- None of `Is Highlight`, `Is Timeline Work`, `Gallery Number`, `Object Number` or `Object Wikidata URL` is read.
- The runner and mapper match header names exactly, case-sensitive, via `record.get("…")`.

These are the exact headers in the file, counted over all 502,949 records:

| Header | Values |
|---|---|
| `Is Highlight` | `True` 2,280 / `False` 500,669. No blanks and no other values |
| `Is Timeline Work` | `True` 7,946 / `False` 495,003. No blanks and no other values |
| `Is Public Domain` (for reference) | `True` 260,409 / `False` 242,540 |
| `Gallery Number` | blank 458,119; digits only 44,796; 34 text values: `Watson Library` 28, `Petrie Ct. Café` 4, `in Great Hall` 1, `on Fifth Avenue` 1 |
| `Object Number` | never blank. Free text, e.g. `1979.486.1`, `67.265.10`, `2006.272a, b`, `03.14.13a–g` (en dash), `JP1287`. Not unique across Object IDs |

The header order begins `Object Number, Is Highlight, Is Timeline Work, Is Public Domain, Object ID, Gallery Number, Department, …`. The full list is in `analysis.json` under `csv_header`.

### B4. Flyway versions
Local refs, not fetched:

| Branch | Latest migration |
|---|---|
| `feature/clevelandToServer` (and `origin/`) | `V8__add_cleveland_texts.sql` |
| `main` (and `origin/main`) | `V7__add_user_profile_fields.sql` |
| other local branches | metCrawler and integration-tests V4, feature/artworksEndpoint V6, feature/userProfileImprovements V7 |

**V9 is free on both.** No branch has a V9 file.

## Files
- `~/museumly-scratch/wikidata_met_by_id.csv`: the deliverable (qid, met_object_id, sitelinks)
- `~/museumly-scratch/raw_met_by_id.csv`, `~/museumly-scratch/raw_met_qual_rerun.csv`: raw SPARQL output
- `~/museumly-scratch/matched_met_rebuilt.csv`: rebuilt inventory-number match (stands in for the missing `matched_met.csv`)
- `~/museumly-scratch/analysis.json`: every number in this report
- The analysis script is outside the repo: `C:\Users\Kerem\AppData\Local\Temp\claude\s\035192890611\scratchpad\met_fame.py`
