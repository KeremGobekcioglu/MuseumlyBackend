# Museumly step 3: data importance and numbers (read-only investigation)

Generated 2026-12-06. No project code, migrations or config were changed. Section definitions come from `section/` and `cleveland-move-decisions.md` (repo root, not under `claude/`).

## Assumptions and caveats

- **Cleveland source.** When I started, the local DB had no Cleveland rows and only migrations V1–V4, so I computed Cleveland from `data.json` with the same rules as `ClevelandJsonMapper` (CC0, 13 Cleveland department names, non-blank `images.web.url`, integer id): 19,068 rows (19,322 before the image filter). After you loaded Cleveland into the DB I cross-checked: the DB has 19,068 Cleveland ACCEPTED rows, 19,068 with classification, 19,065 with `era_year`, 10,582 `description`, 5,518 `did_you_know`, 3,720 `Painting` and 1,941 `Sculpture`. All of these match my numbers exactly. Fields the DB does not store (exhibitions, citations, provenance, on view, …) come from `data.json`; the row set is the same 19,068 works.
- **Met = CSV, not DB.** `MetObjects.csv` filtered like `MetCsvImportRunner`: `Is Public Domain = True` and Department in `MetDepartment.csvNames()`. Result: 149,484 rows, equal to the DB's Met row count (149,466 + 18). The CSV has no image info, so every Met count is an **upper bound** (the importer ACCEPTS only rows whose API record has an image).
- **Department mapping** uses the `Section` enum exactly: Egyptian Art + Ancient West Asian Art → egypt_near_east; Greek and Roman Art → greek_roman; Islamic Art → islamic; Medieval Art → medieval; European Paintings + European Sculpture and Decorative Arts → european; Asian Art → asia; Arts of Africa, Oceania, and the Americas → africa_oceania_americas. All 9 CSV names matched.
- **Era rule:** `floor((begin+end)/2)` inclusive on `Era` ranges, as the `era_year` column does. Met rows with begin = end = 0 are treated as date unknown, like `MetCsvMapper` (84 rows). A work counts in an era list only if that era is within the section's era range (`Section.eras()`; 60 pairs in total). Cleveland rows with no `creation_date_latest`: 3.
- **Painting / sculpture definitions.** Cleveland: `type == "Painting"` / `"Sculpture"` (this is what the importer stores as `classification`). Met: the CSV `Classification` can hold several values separated by `|` (199 distinct combined strings); a work is a painting if any value contains `Paintings` (includes `Paintings-Decorative`, `Paintings-Panels`, `Miscellaneous-Paintings`, …), a sculpture if any value contains `Sculpture` (includes `Stone Sculpture`, `Sculpture-Bronze`, `Metal-Sculpture`, `Ceramics-Sculpture`, …). `Bronzes` and `Terracottas` are NOT counted as sculpture (shown separately in Q4). In Q4 the Met classification shown is the first value of a combined string.
- **Tier** = highlight OR painting OR sculpture. Cleveland has no highlight flag, so for Cleveland the tier is painting OR sculpture; Met uses `Is Highlight = True` too.

## 1. What we store today

| Question | Answer |
|---|---|
| Column for highlight or similar on `artworks` (V1–V8)? | **No.** Columns: source, source_id, department, title, object_name, artist_*, object_date, begin/end_year, classification, medium, dimensions, credit_line, culture, period, status/attempts/…, image_url, image_small_url, additional_images, constituents, measurements, era_year (V5), image dimensions (V6), description + did_you_know (V8). |
| Met importer reads `Is Highlight`? | **No.** `MetCsvImportRunner` only reads `Is Public Domain` and `Department`; `MetCsvMapper` reads 14 other columns (Object ID, Title, Object Name, Artist*, Object Date, Begin/End Date, Classification, Medium, Dimensions, Credit Line, Culture, Period). |
| Met importer reads `Is Timeline Work`? | **No.** (Also no `Gallery Number`.) `grep -i highlight\|timeline` in `src/main` finds nothing; only two test JSON fixtures contain `isHighlight` / `isTimelineWork`. |
| Cleveland importer reads a highlight-like field? | **No.** It reads `description` and `did_you_know` only for texts. |

Classification fill rate (rows with non-blank classification):

| Museum | Rows | Classification filled | Fill rate | Source |
|---|---|---|---|---|
| Cleveland (importer row set) | 19,068 | 19,068 | 100.0% | `classification` in DB = `type` in data.json (identical counts) |
| Met (CSV, filtered) | 149,484 | 135,751 | 90.8% | CSV; matches the local DB (135,751 of 149,484) |

## 2. Highlights, per section and per museum

Met (upper bound, no image filter). `Gallery Number` filled is a related on-view signal.

| Section | Met rows | Is Highlight = True | Is Timeline Work = True | Both | Gallery Number filled |
|---|---|---|---|---|---|
| egypt_near_east | 19,943 | 179 | 621 | 132 | 9,679 |
| greek_roman | 30,183 | 110 | 525 | 80 | 6,294 |
| islamic | 13,492 | 119 | 468 | 89 | 1,053 |
| medieval | 6,910 | 54 | 362 | 45 | 1,167 |
| european | 41,065 | 199 | 1,272 | 168 | 4,425 |
| asia | 31,662 | 232 | 742 | 120 | 1,788 |
| africa_oceania_americas | 6,229 | 71 | 444 | 64 | 853 |
| **all** | **149,484** | **964** | **4,434** | **698** | **25,259** |

Highlights are 0.6% of Met rows; timeline works 3.0%.

Cleveland: **no highlight-like field.** The 41 top-level keys of data.json (listed in Q3) contain nothing named highlight, featured, favorite, masterpiece or similar. Closest proxies: `current_location` (on view), `exhibitions`, `citations`, `did_you_know`, `artlens_description`, 3D models (all in Q3). Counts of highlights: 0 in every section.

## 3. Fame-like fields in Cleveland data.json (section rows only)

Population: 19,068 rows. Fill rate = % of rows where the field is non-empty (null, blank string, empty list/object count as empty; for `exhibitions` and `external_resources` the sub-lists are checked).

| Field | Fill | Fame signal? |
|---|---|---|
| `id` | 100.0% |  |
| `accession_number` | 100.0% |  |
| `share_license_status` | 100.0% |  |
| `tombstone` | 100.0% |  |
| `current_location` | 27.1% | **yes** |
| `title` | 100.0% |  |
| `title_in_original_language` | 10.1% |  |
| `series` | 0.1% | maybe |
| `series_in_original_language` | 0.5% |  |
| `creation_date` | 100.0% |  |
| `creation_date_earliest` | 100.0% |  |
| `creation_date_latest` | 100.0% |  |
| `artists_tags` | 31.7% |  |
| `culture` | 100.0% |  |
| `technique` | 99.8% |  |
| `support_materials` | 0.2% |  |
| `department` | 100.0% |  |
| `collection` | 100.0% | maybe |
| `type` | 100.0% |  |
| `measurements` | 95.8% |  |
| `dimensions` | 96.1% |  |
| `state_of_the_work` | 0.0% |  |
| `edition_of_the_work` | 0.2% |  |
| `copyright` | 0.0% |  |
| `inscriptions` | 17.4% | maybe |
| `exhibitions` | 48.7% | **yes** |
| `provenance` | 78.0% | **yes** |
| `find_spot` | 0.1% |  |
| `related_works` | 5.8% | **yes** |
| `former_accession_numbers` | 14.2% |  |
| `did_you_know` | 28.9% | **yes** |
| `early_education_description` | 0.0% |  |
| `artlens_description` | 0.1% | **yes** |
| `description` | 55.5% | **yes** |
| `external_resources` | 99.2% | **yes** |
| `citations` | 53.2% | **yes** |
| `catalogue_raisonne` | 0.0% | **yes** |
| `url` | 100.0% |  |
| `images` | 100.0% |  |
| `alternate_images` | 59.9% | maybe |
| `creditline` | 100.0% |  |
| `image_credit` | 0.0% |  |
| `sketchfab_id` | 2.1% | **yes** |
| `sketchfab_url` | 2.1% |  |
| `models` | 2.0% | **yes** |
| `gallery_donor_text` | 3.3% | maybe |
| `creators` | 31.8% |  |
| `updated_at` | 100.0% |  |

Not shown as separate fields above: `exhibitions` = `{current[], legacy[]}`, `external_resources` = `{wikidata[], internet_archive[], …}`, `images` = `{web, print, full, annotation}` (always present).

### Flagged fields: one real example each

| Field | Example |
|---|---|
| `current_location` | "102D Pre-Roman" (id 94968) |
| `exhibitions (current + legacy)` | 1 current + 6 legacy, e.g. "Inaugural Exposition of French Art. California Palace of the Legion of Honor, San Francisco (1…" (id 74228) |
| `citations` | 11 entries, e.g. "California Palace of the Legion of Honor. Catalogue, Inaugural Exposition of French Art in the…" (id 74228) |
| `provenance` | 11 entries, e.g. "Possibly Georges Petit [1856-1920] Paris, France" (id 74228) |
| `did_you_know` | "Pissarro painted this work from an upper level hotel room in Dieppe. He was suffering from a recurring eye in…" (id 74228) |
| `description` | "This impressive view of a bustling fish market belongs to a series of paintings that Pissarro made during the…" (id 74228) |
| `related_works` | 1 entries, e.g. "Returning Sails off a Distant Shore, from Eight Views of Xiao-Xiang (瀟湘八景の内 遠浦帰…" (id 86110) |
| `artlens_description` | "INTERACTIVE Reveal the colors of another artwork with Paint the Past See the vivid colors, similar …" (id 94136) |
| `sketchfab_id / models (3D)` | "ead841ad0125426b8de404924e7dfa9b" (id 93992) |
| `external_resources.wikidata` | https://www.wikidata.org/wiki/Q87480807 (id 74228) |
| `catalogue_raisonne` | "Newland, Perree, and Schapp K41.15" (id 293239) |

### Exhibitions per work (current + legacy)

| Section | Rows | 0 | 1–2 | 3–5 | 6+ |
|---|---|---|---|---|---|
| egypt_near_east | 1,066 | 650 (61.0%) | 324 (30.4%) | 83 (7.8%) | 9 (0.8%) |
| greek_roman | 672 | 304 (45.2%) | 311 (46.3%) | 54 (8.0%) | 3 (0.4%) |
| islamic | 294 | 101 (34.4%) | 118 (40.1%) | 55 (18.7%) | 20 (6.8%) |
| medieval | 4,810 | 2,855 (59.4%) | 1,566 (32.6%) | 248 (5.2%) | 141 (2.9%) |
| european | 1,212 | 178 (14.7%) | 408 (33.7%) | 343 (28.3%) | 283 (23.3%) |
| asia | 9,584 | 5,065 (52.8%) | 2,996 (31.3%) | 1,167 (12.2%) | 356 (3.7%) |
| africa_oceania_americas | 1,430 | 633 (44.3%) | 545 (38.1%) | 204 (14.3%) | 48 (3.4%) |
| **all** | 19,068 | 9,786 (51.3%) | 6,268 (32.9%) | 2,154 (11.3%) | 860 (4.5%) |

### Citations (publications) per work

| Section | Rows | 0 | 1–2 | 3–5 | 6+ |
|---|---|---|---|---|---|
| egypt_near_east | 1,066 | 198 (18.6%) | 694 (65.1%) | 112 (10.5%) | 62 (5.8%) |
| greek_roman | 672 | 280 (41.7%) | 197 (29.3%) | 84 (12.5%) | 111 (16.5%) |
| islamic | 294 | 134 (45.6%) | 82 (27.9%) | 34 (11.6%) | 44 (15.0%) |
| medieval | 4,810 | 2,592 (53.9%) | 744 (15.5%) | 375 (7.8%) | 1,099 (22.8%) |
| european | 1,212 | 218 (18.0%) | 371 (30.6%) | 247 (20.4%) | 376 (31.0%) |
| asia | 9,584 | 4,798 (50.1%) | 3,035 (31.7%) | 998 (10.4%) | 753 (7.9%) |
| africa_oceania_americas | 1,430 | 709 (49.6%) | 532 (37.2%) | 100 (7.0%) | 89 (6.2%) |
| **all** | 19,068 | 8,929 (46.8%) | 5,655 (29.7%) | 1,950 (10.2%) | 2,534 (13.3%) |

### Provenance entries per work

| Section | Rows | 0 | 1–2 | 3–5 | 6+ |
|---|---|---|---|---|---|
| egypt_near_east | 1,066 | 360 (33.8%) | 684 (64.2%) | 22 (2.1%) | 0 (0.0%) |
| greek_roman | 672 | 337 (50.1%) | 248 (36.9%) | 70 (10.4%) | 17 (2.5%) |
| islamic | 294 | 33 (11.2%) | 220 (74.8%) | 37 (12.6%) | 4 (1.4%) |
| medieval | 4,810 | 542 (11.3%) | 2,126 (44.2%) | 1,187 (24.7%) | 955 (19.9%) |
| european | 1,212 | 141 (11.6%) | 566 (46.7%) | 283 (23.3%) | 222 (18.3%) |
| asia | 9,584 | 2,127 (22.2%) | 5,066 (52.9%) | 2,231 (23.3%) | 160 (1.7%) |
| africa_oceania_americas | 1,430 | 662 (46.3%) | 389 (27.2%) | 364 (25.5%) | 15 (1.0%) |
| **all** | 19,068 | 4,202 (22.0%) | 9,299 (48.8%) | 4,194 (22.0%) | 1,373 (7.2%) |

### Related works per work

| Section | Rows | 0 | 1–2 | 3+ |
|---|---|---|---|---|
| egypt_near_east | 1,066 | 1,057 (99.2%) | 9 (0.8%) | 0 (0.0%) |
| greek_roman | 672 | 651 (96.9%) | 15 (2.2%) | 6 (0.9%) |
| islamic | 294 | 286 (97.3%) | 8 (2.7%) | 0 (0.0%) |
| medieval | 4,810 | 3,855 (80.1%) | 915 (19.0%) | 40 (0.8%) |
| european | 1,212 | 1,203 (99.3%) | 9 (0.7%) | 0 (0.0%) |
| asia | 9,584 | 9,490 (99.0%) | 77 (0.8%) | 17 (0.2%) |
| africa_oceania_americas | 1,430 | 1,417 (99.1%) | 1 (0.1%) | 12 (0.8%) |
| **all** | 19,068 | 17,959 (94.2%) | 1,034 (5.4%) | 75 (0.4%) |

### Alternate images per work

| Section | Rows | 0 | 1–2 | 3+ |
|---|---|---|---|---|
| egypt_near_east | 1,066 | 315 (29.5%) | 528 (49.5%) | 223 (20.9%) |
| greek_roman | 672 | 197 (29.3%) | 203 (30.2%) | 272 (40.5%) |
| islamic | 294 | 92 (31.3%) | 144 (49.0%) | 58 (19.7%) |
| medieval | 4,810 | 3,385 (70.4%) | 1,007 (20.9%) | 418 (8.7%) |
| european | 1,212 | 248 (20.5%) | 463 (38.2%) | 501 (41.3%) |
| asia | 9,584 | 3,255 (34.0%) | 3,898 (40.7%) | 2,431 (25.4%) |
| africa_oceania_americas | 1,430 | 148 (10.3%) | 542 (37.9%) | 740 (51.7%) |
| **all** | 19,068 | 7,640 (40.1%) | 6,785 (35.6%) | 4,643 (24.3%) |

### Yes/no fields (count and % of section rows)

| Section | Rows | on view (`current_location`) | `did_you_know` | `description` | wikidata link | internet_archive link | 3D model | `artlens_description` | `inscriptions` | `catalogue_raisonne` |
|---|---|---|---|---|---|---|---|---|---|---|
| egypt_near_east | 1,066 | 351 (32.9%) | 106 (9.9%) | 365 (34.2%) | 1,065 (99.9%) | 1,057 (99.2%) | 27 (2.5%) | 3 (0.3%) | 23 (2.2%) | 0 (0.0%) |
| greek_roman | 672 | 264 (39.3%) | 370 (55.1%) | 343 (51.0%) | 666 (99.1%) | 669 (99.6%) | 82 (12.2%) | 0 (0.0%) | 114 (17.0%) | 0 (0.0%) |
| islamic | 294 | 40 (13.6%) | 109 (37.1%) | 201 (68.4%) | 293 (99.7%) | 246 (83.7%) | 2 (0.7%) | 0 (0.0%) | 175 (59.5%) | 0 (0.0%) |
| medieval | 4,810 | 2,940 (61.1%) | 1,375 (28.6%) | 3,866 (80.4%) | 4,711 (97.9%) | 4,182 (86.9%) | 33 (0.7%) | 1 (0.0%) | 391 (8.1%) | 0 (0.0%) |
| european | 1,212 | 414 (34.2%) | 368 (30.4%) | 825 (68.1%) | 1,196 (98.7%) | 1,139 (94.0%) | 22 (1.8%) | 2 (0.2%) | 592 (48.8%) | 0 (0.0%) |
| asia | 9,584 | 765 (8.0%) | 2,711 (28.3%) | 4,232 (44.2%) | 8,713 (90.9%) | 8,929 (93.2%) | 191 (2.0%) | 6 (0.1%) | 2,020 (21.1%) | 1 (0.0%) |
| africa_oceania_americas | 1,430 | 384 (26.9%) | 479 (33.5%) | 750 (52.4%) | 1,375 (96.2%) | 1,198 (83.8%) | 42 (2.9%) | 1 (0.1%) | 5 (0.3%) | 0 (0.0%) |
| **all** | 19,068 | 5,158 (27.1%) | 5,518 (28.9%) | 10,582 (55.5%) | 18,019 (94.5%) | 17,420 (91.4%) | 399 (2.1%) | 13 (0.1%) | 3,320 (17.4%) | 1 (0.0%) |

## 4. Classification mix, top 8 per section and museum

Cleveland = `type`; Met = first CSV classification value. `(blank)` = empty. Paint/Sculpt = works counted as painting / sculpture under the definitions above (Met may count a work in both columns if it has several values).

### Cleveland

| Section | Rows | Top 8 (count) | Paint | Sculpt |
|---|---|---|---|---|
| egypt_near_east | 1,066 | Funerary Equipment 281; Sculpture 181; Jewelry 134; Tools and Equipment 116; Amulets 101; Vessels 78; Metalwork 43; Ceramic 35 | 3 (0.3%) | 181 (17.0%) |
| greek_roman | 672 | Sculpture 182; Coins 177; Ceramic 139; Jewelry 68; Metalwork 48; Glass 33; Stone 6; Ivory 6 | 1 (0.1%) | 182 (27.1%) |
| islamic | 294 | Manuscript 128; Ceramic 63; Metalwork 29; Drawing 26; Glass 10; Calligraphy 9; Lacquer 8; Sculpture 8 | 0 (0.0%) | 8 (2.7%) |
| medieval | 4,810 | Bound Volume 2,999; Arms and Armor 467; Manuscript 328; Coins 320; Sculpture 181; Jewelry 105; Painting 103; Metalwork 96 | 103 (2.1%) | 181 (3.8%) |
| european | 1,212 | Painting 631; Sculpture 459; Portrait Miniature 122 | 631 (52.1%) | 459 (37.9%) |
| asia | 9,584 | Painting 2,976; Ceramic 1,463; Print 770; Manuscript 632; Arms and Armor 598; Sculpture 579; Metalwork 567; Bound Volume 404 | 2,976 (31.1%) | 579 (6.0%) |
| africa_oceania_americas | 1,430 | Sculpture 351; Ceramic 244; Jewelry 157; Metalwork 146; Arms and Armor 126; Basketry 124; Tools and Equipment 43; Mask 38 | 6 (0.4%) | 351 (24.5%) |

### Met (upper bound)

| Section | Rows | Top 8 (count) | Paint | Sculpt | Bronzes + Terracottas (not in Sculpt) |
|---|---|---|---|---|---|
| egypt_near_east | 19,943 | (blank) 13,732; Ceramics-Vessels 862; Stone-Stamp Seals 613; Metalwork-Ornaments 546; Clay-Tablets-Inscribed 534; Stone-Cylinder Seals 445; Metalwork-Implements 295; Clay-Sealings 233 | 8 (0.0%) | 363 (1.8%) | 0 |
| greek_roman | 30,183 | Vases 20,215; Glass 2,468; Gold and Silver 1,792; Bronzes 1,650; Terracottas 1,370; Stone Sculpture 937; Gems 691; Miscellaneous-Lead 164 | 66 (0.2%) | 937 (3.1%) | 3,062 |
| islamic | 13,492 | Ceramics 2,913; Stucco 1,737; Textiles 1,697; Codices 1,247; Glass 730; Coins 681; Jewelry 525; Textiles-Woven 522 | 17 (0.1%) | 239 (1.8%) | 0 |
| medieval | 6,910 | Ceramics 975; Glass-Vessels 694; Glass-Stained 543; Metalwork-Copper alloy 519; Metalwork-Iron 403; Metalwork-Silver 331; Metalwork-Gold 264; Ivories-Elephant 254 | 8 (0.1%) | 482 (7.0%) | 0 |
| european | 41,065 | Textiles-Laces 4,247; Ceramics-Porcelain 3,942; Textiles-Woven 3,414; Metalwork-Silver 2,709; Ceramics-Pottery 2,610; Textiles-Embroidered 2,518; Paintings 2,034; Textiles-Trimmings 1,871 | 2,143 (5.2%) | 1,573 (3.8%) | 0 |
| asia | 31,662 | Ceramics 5,410; Prints 4,468; Textiles-Woven 3,878; Paintings 3,423; Sculpture 1,766; Metalwork 1,739; Jade 1,281; Jewelry 1,074 | 3,450 (10.9%) | 1,766 (5.6%) | 0 |
| africa_oceania_americas | 6,229 | Metal-Ornaments 1,633; Ceramics-Containers 975; Textiles-Woven 501; Stone-Implements 384; Stone-Sculpture 296; Metal-Implements 272; Ceramics-Sculpture 265; Ceramics-Implements 208 | 6 (0.1%) | 889 (14.3%) | 0 |

## 5. Can a "good" tier fill 200?

Tier = highlight OR painting OR sculpture (Met highlight flag only; Cleveland has none). Met numbers are upper bounds (no image filter); the real Met tier will be smaller. **Short** = tier total < 200 using the upper bound, so a list marked short is certainly short. Extra columns show how many more Cleveland works a fame proxy would add to the tier: `+on view` = not in tier but `current_location` filled; `+3ex` = not in tier, not on view, but ≥ 3 exhibitions.

| List | Cle works | Met works (≤) | Cle tier | Met tier (≤) | Tier total | <200? | Cle +on view | Cle +3ex |
|---|---|---|---|---|---|---|---|---|
| egypt_near_east | 1,066 | 19,943 | 184 | 527 | 711 |  | 243 | 19 |
| egypt_near_east@prehistoric | 28 | 955 | 1 | 28 | 29 | **SHORT** | 10 | 0 |
| egypt_near_east@3000bc | 55 | 1,503 | 25 | 83 | 108 | **SHORT** | 4 | 0 |
| egypt_near_east@2000bc | 447 | 10,191 | 42 | 139 | 181 | **SHORT** | 87 | 16 |
| egypt_near_east@1000bc | 317 | 3,576 | 47 | 149 | 196 | **SHORT** | 99 | 2 |
| egypt_near_east@500bc | 96 | 1,688 | 49 | 61 | 110 | **SHORT** | 20 | 0 |
| egypt_near_east@ad0 | 104 | 1,700 | 18 | 53 | 71 | **SHORT** | 17 | 1 |
| egypt_near_east@ad500 | 8 | 231 | 1 | 9 | 10 | **SHORT** | 6 | 0 |
| greek_roman | 672 | 30,183 | 183 | 1,070 | 1,253 |  | 145 | 4 |
| greek_roman@prehistoric | 3 | 1,131 | 0 | 3 | 3 | **SHORT** | 2 | 0 |
| greek_roman@3000bc | 1 | 449 | 1 | 19 | 20 | **SHORT** | 0 | 0 |
| greek_roman@2000bc | 38 | 1,373 | 3 | 20 | 23 | **SHORT** | 12 | 0 |
| greek_roman@1000bc | 112 | 5,269 | 30 | 195 | 225 |  | 35 | 1 |
| greek_roman@500bc | 378 | 18,148 | 93 | 488 | 581 |  | 69 | 3 |
| greek_roman@ad0 | 126 | 3,739 | 54 | 334 | 388 |  | 27 | 0 |
| islamic | 294 | 13,492 | 8 | 373 | 381 |  | 38 | 59 |
| islamic@ad500 | 41 | 3,554 | 3 | 178 | 181 | **SHORT** | 3 | 2 |
| islamic@ad1000 | 40 | 2,920 | 1 | 38 | 39 | **SHORT** | 8 | 7 |
| islamic@ad1200 | 81 | 1,677 | 2 | 35 | 37 | **SHORT** | 12 | 16 |
| islamic@1400s | 39 | 320 | 0 | 7 | 7 | **SHORT** | 0 | 14 |
| islamic@1500s | 50 | 786 | 0 | 38 | 38 | **SHORT** | 7 | 14 |
| islamic@1600s | 23 | 925 | 0 | 23 | 23 | **SHORT** | 2 | 6 |
| islamic@1700s | 3 | 910 | 0 | 9 | 9 | **SHORT** | 2 | 0 |
| islamic@1800s | 15 | 961 | 0 | 14 | 14 | **SHORT** | 4 | 0 |
| islamic@1900s | 2 | 50 | 2 | 0 | 2 | **SHORT** | 0 | 0 |
| medieval | 4,810 | 6,910 | 284 | 531 | 815 |  | 2,739 | 161 |
| medieval@ad0 | 106 | 1,499 | 24 | 47 | 71 | **SHORT** | 61 | 1 |
| medieval@ad500 | 170 | 1,897 | 16 | 26 | 42 | **SHORT** | 93 | 1 |
| medieval@ad1000 | 986 | 358 | 17 | 61 | 78 | **SHORT** | 934 | 12 |
| medieval@ad1200 | 693 | 1,487 | 66 | 117 | 183 | **SHORT** | 89 | 60 |
| medieval@1400s | 2,026 | 960 | 124 | 146 | 270 |  | 1,300 | 72 |
| medieval@1500s | 446 | 486 | 28 | 126 | 154 | **SHORT** | 136 | 12 |
| european | 1,212 | 41,065 | 1,090 | 3,768 | 4,858 |  | 12 | 70 |
| european@ad1200 | 0 | 75 | 0 | 70 | 70 | **SHORT** | 0 | 0 |
| european@1400s | 50 | 762 | 50 | 345 | 395 |  | 0 | 0 |
| european@1500s | 161 | 4,210 | 156 | 694 | 850 |  | 0 | 5 |
| european@1600s | 195 | 5,584 | 174 | 746 | 920 |  | 1 | 13 |
| european@1700s | 269 | 17,864 | 209 | 811 | 1,020 |  | 8 | 36 |
| european@1800s | 456 | 12,382 | 420 | 1,011 | 1,431 |  | 3 | 16 |
| european@1900s | 80 | 173 | 80 | 86 | 166 | **SHORT** | 0 | 0 |
| asia | 9,584 | 31,662 | 3,555 | 5,273 | 8,828 |  | 501 | 478 |
| asia@2000bc | 44 | 278 | 3 | 2 | 5 | **SHORT** | 19 | 3 |
| asia@1000bc | 39 | 338 | 3 | 4 | 7 | **SHORT** | 10 | 2 |
| asia@500bc | 182 | 795 | 20 | 78 | 98 | **SHORT** | 63 | 22 |
| asia@ad0 | 260 | 990 | 95 | 302 | 397 |  | 34 | 15 |
| asia@ad500 | 381 | 1,995 | 214 | 713 | 927 |  | 41 | 22 |
| asia@ad1000 | 908 | 1,041 | 521 | 420 | 941 |  | 72 | 21 |
| asia@ad1200 | 513 | 921 | 296 | 353 | 649 |  | 35 | 25 |
| asia@1400s | 342 | 791 | 229 | 411 | 640 |  | 24 | 23 |
| asia@1500s | 1,055 | 1,144 | 889 | 365 | 1,254 |  | 5 | 24 |
| asia@1600s | 1,184 | 2,732 | 439 | 728 | 1,167 |  | 79 | 64 |
| asia@1700s | 2,228 | 10,070 | 448 | 786 | 1,234 |  | 93 | 124 |
| asia@1800s | 1,845 | 9,352 | 358 | 1,007 | 1,365 |  | 12 | 120 |
| asia@1900s | 585 | 1,107 | 40 | 98 | 138 | **SHORT** | 6 | 10 |
| asia@2000s | 0 | 0 | 0 | 0 | 0 | **SHORT** | 0 | 0 |
| africa_oceania_americas | 1,430 | 6,229 | 357 | 927 | 1,284 |  | 290 | 84 |
| africa_oceania_americas@500bc | 61 | 662 | 22 | 35 | 57 | **SHORT** | 29 | 0 |
| africa_oceania_americas@ad0 | 167 | 918 | 62 | 291 | 353 |  | 68 | 3 |
| africa_oceania_americas@ad500 | 258 | 1,079 | 66 | 97 | 163 | **SHORT** | 54 | 10 |
| africa_oceania_americas@ad1000 | 56 | 502 | 11 | 20 | 31 | **SHORT** | 10 | 6 |
| africa_oceania_americas@ad1200 | 114 | 1,158 | 12 | 96 | 108 | **SHORT** | 35 | 9 |
| africa_oceania_americas@1400s | 49 | 753 | 10 | 74 | 84 | **SHORT** | 7 | 4 |
| africa_oceania_americas@1500s | 25 | 209 | 10 | 47 | 57 | **SHORT** | 2 | 4 |
| africa_oceania_americas@1600s | 3 | 126 | 1 | 43 | 44 | **SHORT** | 2 | 0 |
| africa_oceania_americas@1700s | 7 | 157 | 6 | 59 | 65 | **SHORT** | 0 | 0 |
| africa_oceania_americas@1800s | 298 | 376 | 54 | 82 | 136 | **SHORT** | 36 | 21 |
| africa_oceania_americas@1900s | 353 | 34 | 88 | 14 | 102 | **SHORT** | 39 | 25 |

Lists with tier < 200: **41 of 67**.

Short lists: `egypt_near_east@prehistoric`, `egypt_near_east@3000bc`, `egypt_near_east@2000bc`, `egypt_near_east@1000bc`, `egypt_near_east@500bc`, `egypt_near_east@ad0`, `egypt_near_east@ad500`, `greek_roman@prehistoric`, `greek_roman@3000bc`, `greek_roman@2000bc`, `islamic@ad500`, `islamic@ad1000`, `islamic@ad1200`, `islamic@1400s`, `islamic@1500s`, `islamic@1600s`, `islamic@1700s`, `islamic@1800s`, `islamic@1900s`, `medieval@ad0`, `medieval@ad500`, `medieval@ad1000`, `medieval@ad1200`, `medieval@1500s`, `european@ad1200`, `european@1900s`, `asia@2000bc`, `asia@1000bc`, `asia@500bc`, `asia@1900s`, `asia@2000s`, `africa_oceania_americas@500bc`, `africa_oceania_americas@ad500`, `africa_oceania_americas@ad1000`, `africa_oceania_americas@ad1200`, `africa_oceania_americas@1400s`, `africa_oceania_americas@1500s`, `africa_oceania_americas@1600s`, `africa_oceania_americas@1700s`, `africa_oceania_americas@1800s`, `africa_oceania_americas@1900s`

Lists with fewer than 200 works in total (any type): **5**: `islamic@1900s`, `european@ad1200`, `asia@2000s`, `africa_oceania_americas@1600s`, `africa_oceania_americas@1700s`.

## Notes: surprises, gaps, useful fields

- **Most lists are short.** 41 of 67 lists have fewer than 200 works in (highlight OR painting OR sculpture), even with Met counted as an upper bound. Only european, greek_roman (from 1000bc), the middle asia eras and a few others clear 200. All of islamic's era lists, most of africa_oceania_americas and the early egypt_near_east lists fail. Only 5 lists have under 200 works of any kind (islamic@1900s, european@ad1200, asia@2000s, africa_oceania_americas@1600s and @1700s).
- **Met highlights are few and uneven:** 964 in total (0.6%), 4,434 timeline works. Cleveland has no highlight flag at all. Neither importer reads these columns today (`Is Highlight`, `Is Timeline Work`, `Gallery Number` are in the CSV only).
- **Cleveland section rows are mostly not paintings or sculpture.** Medieval is 62% Bound Volume (2,999 of 4,810); islamic is 2.7% sculpture and 0% paintings; egypt_near_east and africa_oceania_americas have almost no paintings. Met is similar: islamic is mostly ceramics/stucco/textiles, and Met's blank classification is 13,732 rows in egypt_near_east.
- **Useful Cleveland fields beyond the importer:** `current_location` (on view, 27%, but 61% of medieval and only 8% of asia), `exhibitions` (4.5% have 6+, 23% of european), `citations` (13% have 6+; 31% of european), `did_you_know` (29%), `description` (56%), 3D models (2%). They are strongest in european and medieval and thin elsewhere. The two extra columns in Q5 show how much `on view` and `3+ exhibitions` would add to the tier; for medieval@ad1000 `on view` adds 934.
- **Met gallery number is a possible on-view signal** (25,259 of 149,484 rows have one; 9,679 in egypt_near_east), but it was not part of the question and is not counted in the tier.
