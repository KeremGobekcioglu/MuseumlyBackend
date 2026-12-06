# Museumly step 3: `current_location` meaning and importer re-run safety (read-only)

Generated 2026-12-06. No project code, migrations or config were changed.

## Check 1: what does Cleveland `current_location` mean?

Population: the 19,068 section rows (same filter as `ClevelandJsonMapper`). 5,158 (27.1%) have `current_location` filled, across 78 distinct values.

### Top 30 values

| # | Value | Count | # | Value | Count |
|---|---|---|---|---|---|
| 1 | 105 Byzantine | 920 | 16 | 108A African | 65 |
| 2 | 109 Gothic Painting and Sculpture | 705 | 17 | 102C Greek | 59 |
| 3 | 110B Late Gothic | 604 | 18 | 117A Italian Renaissance | 57 |
| 4 | 107 Egyptian | 258 | 19 | 102D Pre-Roman | 50 |
| 5 | 210A Armor Court | 230 | 20 | 241A Arts of Ancient China | 49 |
| 6 | 233 Mesoamerican and Intermediate Region | 177 | 21 | 116 Islamic | 44 |
| 7 | 238 Chinese Ceramics | 111 | 22 | 239 Chinese Ceramics and Metalwork | 43 |
| 8 | 242A Ancient India | 107 | 23 | 237 Himalayan | 42 |
| 9 | 106C Medieval Treasury | 105 | 24 | 243 Indian and Southeast Asian | 42 |
| 10 | 106A Migration Period & Coptic | 96 | 25 | 003 Special Exhibition Hall | 41 |
| 11 | 232 Andean | 93 | 26 | 235A Japanese | 40 |
| 12 | 104 Late Antiquity | 80 | 27 | 240A Chinese Paintings and Calligraphy | 38 |
| 13 | 102A Ancient Near East | 71 | 28 | 111 German and Austrian Gothic | 36 |
| 14 | 102B Greek | 70 | 29 | 110A Italian Gothic | 34 |
| 15 | 103 Roman | 68 | 30 | 244 Indian and Southeast Asian | 34 |

### Three groups

| Group | Distinct values | Works |
|---|---|---|
| Gallery (a number such as `102D`, plus a name) | 73 | 5,152 |
| Not a gallery (library, storage, on loan, conservation) | 0 | 0 |
| Unclear (public spaces: Art Allée East/West, Asian Lobby, Atrium, South Entrance) | 5 | 6 |

No storage, library, loan or conservation values exist among the 78 values. The distribution suggests the dump fills the field only for works with a gallery assignment, and an empty field means not on view. The dump has no "not on view" value, so this cannot be confirmed from the data.

### Top `current_location` values for three types

| Type | Rows | Filled | Values (count) |
|---|---|---|---|
| Bound Volume | 3,403 | 2,080 (61%) | 105 Byzantine 857; 109 Gothic Painting and Sculpture 659; 110B Late Gothic 561; 101A Prints & Drawings 1; 003 Special Exhibition Hall 1; 210A Armor Court 1 |
| Manuscript | 1,088 | 32 (3%) | 113 French Tapestries & Illuminated Manuscripts 20; 115 Manuscripts & Textiles 9; 105 Byzantine 2; 116 Islamic 1 |
| Coins | 541 | 52 (10%) | 104 Late Antiquity 27; 242A Ancient India 13; 106C Medieval Treasury 6; 102A Ancient Near East 6 |

Each type has fewer than 10 distinct values, so the lists are shorter than 10.

### medieval@ad1000 (midpoint era rule)

986 works, of which 948 have `current_location` filled. By group: gallery 948, not a gallery 0, unclear 0.

| Type (top 5 by filled) | Works | Filled | Where |
|---|---|---|---|
| Bound Volume | 857 | 857 | all in 105 Byzantine |
| Metalwork | 34 | 34 | 106C Medieval Treasury 26, 105 Byzantine 8 |
| Enamel | 22 | 20 | 106C Medieval Treasury 20 |
| Sculpture | 17 | 14 | 106B Romanesque & Gothic Sculpture 13, 106C 1 |
| Ivory | 10 | 10 | 106C Medieval Treasury 9, 105 Byzantine 1 |

### Plain answer

"`current_location` is filled" can be used as "on display" as-is. No value needs excluding, except possibly the 6 public-space rows, which are still visible to visitors. It is not a "this is interesting" signal on its own: in medieval@ad1000, 857 of the 948 filled rows are bound volumes in one gallery, and across the section rows 2,080 of 3,403 Bound Volumes are "on view". Any points given for `current_location` need the Bound Volume push-down to outweigh them.

## Check 2: is re-running the importers safe after adding new columns?

Code read only; nothing was run against any DB.

### Met writer (`MetArtworkWriter`)

`INSERT ... ON CONFLICT (source, source_id) DO UPDATE`. It overwrites only these 14 catalogue columns plus `updated_at = now()`: department, title, object_name, artist_display_name, artist_display_bio, object_date, begin_year, end_year, classification, medium, dimensions, credit_line, culture, period.

If the Met CSV import ran again over rows the crawler already ACCEPTED:

| Column | Effect |
|---|---|
| status | Untouched. The insert does not name it, so new rows get the default `DISCOVERED` and existing rows keep theirs. |
| attempts | Untouched |
| image_url, image_small_url | Untouched |
| image sizes (image_width, image_height) | Untouched (the Met writer does not reference them) |
| additional_images | Untouched |
| constituents | Untouched |
| measurements | Untouched |
| updated_at | Overwritten with `now()` on every CSV row, whatever its status |

The crawler (`MetEnrichmentWriter`) writes only status, image_url, image_small_url, the three JSON columns, last_error, next_attempt_at, attempts and updated_at. The importer touches none of these except `updated_at`. Nothing in `src/main` reads `updated_at`; it is only written, so the overwrite loses only the "last crawler touch" time.

### Cleveland writer (`ClevelandArtworkWriter`)

Also `DO UPDATE`. It overwrites 17 catalogue and image columns (the Met list minus object_name, plus image_small_url, image_url, image_width, image_height, description, did_you_know), plus `status = 'ACCEPTED'` and `updated_at`. Safe because Cleveland rows are written only by this importer and the dump is the source of truth. One side effect: it would force any Cleveland row back to ACCEPTED, for example one rejected by hand. attempts, last_error and the Met JSON columns are untouched.

### Plain answer

Yes. New columns such as `is_highlight` can be added to the Met insert and to its `DO UPDATE` list, and filled by re-running the Met CSV import, without hurting crawler data, because the `DO UPDATE` names only catalogue columns. The rule to keep is not to add status, attempts or image columns to that `SET` list.

## Assumptions

- "On display" means the gallery is the museum's current assignment; the dump cannot verify this.
- Groups were assigned by pattern: three digits plus an optional letter counts as a gallery.
- The 41 "003 Special Exhibition Hall" rows are counted as gallery.
- The importer-row set is the same 19,068 rows as in `dataimportanceandnumber.md`.
- The SQL was read from the repo's current code, not the server's deployed version.
