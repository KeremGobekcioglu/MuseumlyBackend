# Wikidata "fame" coverage for Museumly artworks

Read-only, local-only measurement. No tracked files were changed, no migrations were run, and nothing was written to the DB. The local Postgres container was stopped, so I started it for read-only queries and stopped it again afterward. The production server was never touched. Generated files are in `~/museumly-scratch/`.

Caveats:
- **User-Agent:** `MuseumlyResearch/0.1 (local research script)`, with no email.
- **Query variant:** the numbers use the `pq:P195` variant ("qual"). The plain variant pulls in inventory numbers from other museums (see Part B), so it is comparison only.

## Part A: codebase

**A1. Is there an accession column?** No.
- The `artworks` table (V3, V4, V5, V6, V8) has no accession or inventory column.
- Neither `MetCsvMapper` nor `ClevelandJsonMapper`/`ClevelandJsonRow` carries the value, so neither importer writes it.
- `source_id` holds Met "Object ID" and Cleveland `id`.

**A2. Where the values live.**
- **Met:** the CSV column `Object Number` (e.g. `1979.486.1`) sits next to `Object ID`.
  - Object Numbers are not unique: 3,093 numbers are shared by more than one Object ID. For example, `43.106.1` is both "Blouse" (European Sculpture and Decorative Arts) and "Melencolia I" (Drawings and Prints).
  - I disambiguated with the CSV's `Object Wikidata URL` where it was filled.
- **Cleveland:** `data.json` has `accession_number` next to `id`. All 68,832 records have a distinct accession number.
- I joined through the source files to `source_id`.

**A3. `ON CONFLICT (source, source_id) DO UPDATE SET` column lists.**

Met, `MetArtworkWriter`:
```
department, title, object_name, artist_display_name, artist_display_bio,
object_date, begin_year, end_year, classification, medium, dimensions,
credit_line, culture, period, updated_at = now()
```

Cleveland, `ClevelandArtworkWriter`:
```
department, title, artist_display_name, artist_display_bio, object_date,
period, begin_year, end_year, classification, medium, dimensions,
credit_line, culture, image_small_url, image_url, image_width, image_height,
description, did_you_know, status, updated_at = now()
```
(The Cleveland INSERT hardcodes `status = 'ACCEPTED'`.)

**A4. Local DB contents.**

| source | status | rows |
|---|---|---|
| met | DISCOVERED | 149,466 |
| met | ACCEPTED | 18 |
| cleveland | ACCEPTED | 19,068 |

Met rows by department (all statuses, 149,484 total):

| Department | Rows |
|---|---|
| European Sculpture and Decorative Arts | 38,700 |
| Asian Art | 31,662 |
| Greek and Roman Art | 30,183 |
| Egyptian Art | 13,732 |
| Islamic Art | 13,492 |
| Medieval Art | 6,910 |
| Arts of Africa, Oceania, and the Americas | 6,229 |
| Ancient West Asian Art | 6,211 |
| European Paintings | 2,365 |

The Met import filter is public domain plus those 9 departments. The 13 Cleveland departments are the ones `Section` lists.

## Part B: Wikidata queries

Endpoint: `https://query.wikidata.org/sparql`, CSV output, one query at a time with a 5-second pause between them.

| Query | HTTP | Time | Rows | Distinct inventory numbers | Distinct QIDs |
|---|---|---|---|---|---|
| Met, qual | 200 | 4s | 3,343 | 3,338 | 3,029 |
| Met, plain | 200 | 9s | 4,776 | 4,756 | 3,058 |
| Cleveland, qual | 200 | 7s | 684 | 684 | 628 |
| Cleveland, plain | 200 | 3s | 2,047 | 2,030 | 628 |

No query timed out.

**Many-to-many mappings (qual):**
- Inventory numbers mapping to more than one QID: Met 5, Cleveland 0.
- QIDs mapping to more than one inventory number: Met 175 (max 7), Cleveland 46 (max 4).
- For plain, those counts are Met 7 and 246, Cleveland 5 and 184, with up to 33 numbers per QID.

**Plain-variant contamination.**
- Plain adds about 1,400 Met rows and about 1,350 Cleveland rows.
- In the union with qual, 1,476 Met inventory numbers and 1,323 Cleveland ones don't exist in the museum's own source file at all. Examples are `1895,0122.707`, `D 7781` and `A 984`.
- The same QIDs recur with dozens of numbers, e.g. Q3898508 with 33 and Q1755464 with 31.
- I read this as other museums' numbers attached to the same QID, but I did not verify it item by item.

**One item can cover many physical objects.**
- Qual itself has this: Q1362177 (Melencolia I) is tied to 4 Met impressions.
- A single Wikidata item and its sitelink count therefore applies to every impression or fragment.

**Met `Object Wikidata URL` cross-check.**
- 71,278 of 503,073 Met CSV rows have the column filled.
- Among the 1,903 matched imported rows, 1,685 have the URL filled.
  - **Agree:** 1,604 carry a QID that is among the query's QIDs for that number.
  - **Disagree:** 81 carry a different QID.
  - **Empty:** 218 have no URL.
- Across all CSV rows whose number appears in the qual results: 3,386 rows, 505 with no URL, 2,766 agree and 115 disagree. I did not look into why they disagree.

**Files** (columns `qid, inventory_number, sitelinks`):
- Qual: `~/museumly-scratch/wikidata_met.csv`, `~/museumly-scratch/wikidata_cleveland.csv`
- Plain: `~/museumly-scratch/wikidata_met_plain.csv`, `~/museumly-scratch/wikidata_cleveland_plain.csv`
- Union: `~/museumly-scratch/wikidata_met_union.csv`, `~/museumly-scratch/wikidata_cleveland_union.csv`
- Matches: `~/museumly-scratch/matched_met.csv`, `~/museumly-scratch/matched_cleveland.csv` (the `*_union.csv` versions are from an earlier run, not the final disambiguated one)

## Part C: matching and counts

**Filters used:**
- **Met:** all 149,484 imported rows, any status.
- **Cleveland:** the 19,068 imported rows.
- **Key:** exact string match on inventory number. A whitespace/case-normalised match added nothing.
- **Duplicates:** where a number maps to several QIDs I kept the max sitelinks.
- **Met disambiguation:** when a number is shared by several Object IDs, I used the row whose `Object Wikidata URL` equals the QID.
- **Departments:** mapped with the server's `Section`.

### C1. Matched and unmatched (qual)

| | Wikidata inventory numbers | Matched | Unmatched |
|---|---|---|---|
| Met | 3,338 | 1,903 | 1,435 |
| Cleveland | 684 | 325 | 359 |

**Why the unmatched rows missed:**

| Reason | Met | Cleveland |
|---|---|---|
| In source file, department outside our sections | 1,338 | 344 |
| In source file, section department, not public domain (Met) | 38 | n/a |
| In source file, section department, not imported (Cleveland) | n/a | 9 |
| Not found in the source file | 59 | 6 |

The 9 Cleveland rows are in section departments, with `share_license_status` "Copyrighted" and no images in the 5 I inspected.

Examples, 10 per museum:

| Museum | Number | QID | Sitelinks | Reason |
|---|---|---|---|---|
| Met | `2009.300.338a–c` | Q100379809 | 1 | outside sections |
| Met | `C.I.69.14.3a, b` | Q100706163 | 1 | outside sections |
| Met | `2009.300.43` | Q100379984 | 1 | outside sections |
| Met | `1990.171` | Q116240650 | 1 | not public domain |
| Met | `25.3.27` | Q116255984 | 1 | not public domain |
| Met | `1988.143.23` | Q116407071 | 3 | not public domain |
| Met | `13.228.1-2` | Q109100182 | 1 | not found (range format) |
| Met | `34.72; 35.48` | Q113626882 | 1 | not found (list format) |
| Met | `46.157a-f` | Q131557370 | 1 | not found (range format) |
| Met | `2020.216` | Q104127634 | 1 | not found (no cause established) |
| Cleveland | `1972.29` | Q1198912 | 19 | outside sections (Prints) |
| Cleveland | `2014.421` | Q104846931 | 4 | outside sections |
| Cleveland | `1934.339` | Q1211814 | 4 | outside sections |
| Cleveland | `1945.24` | Q1799228 | 13 | not imported (section department, copyrighted) |
| Cleveland | `1972.8` | Q4949030 | 3 | not imported (section department, copyrighted) |
| Cleveland | `2022.44` | Q117247208 | 1 | not imported (section department, copyrighted) |
| Cleveland | `1133.1922` | Q3425144 | 4 | not found |
| Cleveland | `363.1915` | Q60482605 | 2 | not found |
| Cleveland | `18.2014` | Q123124935 | 1 | not found |
| Cleveland | `1986.5` | Q60757100 | 1 | not found |

Range and list formats (`13.228.1-2`, `34.72; 35.48`) don't match single numbers. I did not try to match these approximately.

### C2. Works with sitelinks ≥1 / ≥3 / ≥10, by section and museum (qual, matched works)

| Section | Met ≥1 | Met ≥3 | Met ≥10 | Cleveland ≥1 | Cleveland ≥3 | Cleveland ≥10 |
|---|---|---|---|---|---|---|
| egypt_near_east | 71 | 13 | 3 | 10 | 0 | 0 |
| greek_roman | 145 | 10 | 1 | 39 | 4 | 0 |
| islamic | 140 | 5 | 1 | 5 | 0 | 0 |
| medieval | 251 | 2 | 0 | 57 | 4 | 0 |
| european | 1,062 | 266 | 49 | 149 | 19 | 2 |
| asia | 227 | 56 | 3 | 63 | 3 | 0 |
| africa_oceania_americas | 7 | 3 | 0 | 2 | 0 | 0 |
| **Total** | **1,903** | **355** | **57** | **325** | **30** | **2** |

Matched counts are by inventory number. Several numbers can share one QID, for example the 4 Cleveland Apollo parts.

### C3. Top 30 per museum (matched, in our sections)

**Met** (title, artist, section, department, sitelinks):

| # | Title | Artist | Section | Department | Sitelinks |
|---|---|---|---|---|---|
| 1 | The Death of Socrates | Jacques Louis David | european | European Paintings | 52 |
| 2 | The Burghers of Calais | Auguste Rodin / Coubertin Foundry | european | European Sculpture and Decorative Arts | 31 |
| 3 | View of Toledo | El Greco | european | European Paintings | 28 |
| 4 | The Musicians | Caravaggio | european | European Paintings | 24 |
| 5 | The Harvesters | Pieter Bruegel the Elder | european | European Paintings | 24 |
| 6 | Woman with a Parrot | Gustave Courbet | european | European Paintings | 24 |
| 7 | Aristotle with a Bust of Homer | Rembrandt | european | European Paintings | 23 |
| 8 | The Woman in the Waves | Gustave Courbet | european | European Paintings | 23 |
| 9 | Young Woman with a Water Pitcher | Johannes Vermeer | european | European Paintings | 23 |
| 10 | A Maid Asleep | Johannes Vermeer | european | European Paintings | 21 |
| 11 | The Vision of Saint John | El Greco | european | European Paintings | 20 |
| 12 | Folio from the "Blue Qur'an" | (none) | islamic | Islamic Art | 20 |
| 13 | Allegory of the Catholic Faith | Johannes Vermeer | european | European Paintings | 19 |
| 14 | Study of a Young Woman | Johannes Vermeer | european | European Paintings | 18 |
| 15 | Juan de Pareja (ca. 1608–1670) | Velázquez | european | European Paintings | 17 |
| 16 | Hippopotamus ("William") | (none) | egypt_near_east | Egyptian Art | 16 |
| 17 | The Temple of Dendur | (none) | egypt_near_east | Egyptian Art | 16 |
| 18 | The Spanish Singer | Edouard Manet | european | European Paintings | 16 |
| 19 | 唐 韓幹 照夜白圖 卷 / Night-Shining White | Han Gan | asia | Asian Art | 16 |
| 20 | The Horse Fair | Rosa Bonheur | european | European Paintings | 16 |
| 21 | The Source | Gustave Courbet | european | European Paintings | 16 |
| 22 | Young Woman with a Lute | Johannes Vermeer | european | European Paintings | 16 |
| 23 | Ia Orana Maria (Hail Mary) | Paul Gauguin | european | European Paintings | 15 |
| 24 | Manuel Osorio Manrique de Zuñiga (1784–1792) | Goya | european | European Paintings | 15 |
| 25 | The Crucifixion; The Last Judgment | Jan van Eyck | european | European Paintings | 15 |
| 26 | Oedipus and the Sphinx | Gustave Moreau | european | European Paintings | 14 |
| 27 | Portrait of a Carthusian | Petrus Christus | european | European Paintings | 14 |
| 28 | Two Tahitian Women | Paul Gauguin | european | European Paintings | 14 |
| 29 | Madame Georges Charpentier and Her Children | Auguste Renoir | european | European Paintings | 13 |
| 30 | Antoine Laurent Lavoisier and Marie Anne Lavoisier | Jacques Louis David | european | European Paintings | 13 |

**Cleveland** (title, artist, section, department, sitelinks):

| # | Title | Artist | Section | Department | Sitelinks |
|---|---|---|---|---|---|
| 1 | Cupid and Psyche | Jacques-Louis David | european | Modern European Painting and Sculpture | 12 |
| 2 | The Red Kerchief | Claude Monet | european | Modern European Painting and Sculpture | 10 |
| 3 | The Large Plane Trees (Road Menders at Saint-Rémy) | Vincent van Gogh | european | Modern European Painting and Sculpture | 9 |
| 4 | The Call | Paul Gauguin | european | Modern European Painting and Sculpture | 8 |
| 5 | The Crucifixion of Saint Andrew | Caravaggio | european | European Painting and Sculpture | 8 |
| 6 | Rest | William Adolphe Bouguereau | european | Modern European Painting and Sculpture | 8 |
| 7 | Portrait of the Jester Calabazas | Diego Velázquez | european | European Painting and Sculpture | 7 |
| 8 | Adeline Ravoux | Vincent van Gogh | european | Modern European Painting and Sculpture | 7 |
| 9 | Portrait of Agostino Barbarigo | Paolo Veronese | european | European Painting and Sculpture | 6 |
| 10 | Fuji from Surugadai, in Yedo | Katsushika Hokusai | asia | Japanese Art | 6 |
| 11 | The Cleveland Apollo: Apollo Sauroktonos (Lizard-Slayer) | Praxiteles | greek_roman | Greek and Roman Art | 6 |
| 12 | Detached Left Forearm and Hand of the Cleveland Apollo | Praxiteles | greek_roman | Greek and Roman Art | 6 |
| 13 | The Cleveland Apollo (part `2004.30.a`) | Praxiteles | greek_roman | Greek and Roman Art | 6 |
| 14 | Detached Creature from the Cleveland Apollo | Praxiteles | greek_roman | Greek and Roman Art | 6 |
| 15 | Christ and the Virgin in the House at Nazareth | Francisco de Zurbarán | european | European Painting and Sculpture | 5 |
| 16 | Romaine Lacaux | Pierre-Auguste Renoir | european | Modern European Painting and Sculpture | 5 |
| 17 | The Holy Family with Mary Magdalen | El Greco | european | European Painting and Sculpture | 5 |
| 18 | A Hare and a Leg of Lamb | Jean-Baptiste Oudry | european | European Painting and Sculpture | 4 |
| 19 | Landscape with a Windmill | Jacob van Ruisdael | european | European Painting and Sculpture | 4 |
| 20 | Triumphant Youth | Auguste Rodin | european | Modern European Painting and Sculpture | 4 |
| 21 | Virgin and Child with the Young Saint John the Baptist | Sandro Botticelli | medieval | Medieval Art | 4 |
| 22 | Portrait of Don Juan Antonio Cuervo | Francisco de Goya | european | Modern European Painting and Sculpture | 3 |
| 23 | Sweet Melancholy | Joseph-Marie Vien | european | European Painting and Sculpture | 3 |
| 24 | Virgin and Child with Saints and Donors | Cima da Conegliano | european | European Painting and Sculpture | 3 |
| 25 | Saint Nicholas of Bari | Carlo Crivelli | medieval | Medieval Art | 3 |
| 26 | Pair of Panels from a Triptych: Archangel Michael and St. Anthony Abbot | Fra Filippo Lippi | medieval | Medieval Art | 3 |
| 27 | Fuji from Ushibori, Province of Hitachi | Katsushika Hokusai | asia | Japanese Art | 3 |
| 28 | Lumber Yard | Katsushika Hokusai | asia | Japanese Art | 3 |
| 29 | Fight Between a Tiger and a Buffalo | Henri Rousseau | european | Modern European Painting and Sculpture | 3 |
| 30 | Hours of Charles the Noble, King of Navarre (1361-1425) | Master of the Brussels Initials | medieval | Medieval Art | 3 |

Departments are as the server stores them, so Botticelli, Crivelli and Lippi sit in "Medieval Art".

### C4. Famous works we lose

These are the top 20 Wikidata works per museum that exist in the source files but whose department is in no section. For Met this includes non-public-domain rows. Several Met rows share a title and QID because they are different impressions.

**Met** (title, department, sitelinks, inventory number):

| Title | Department | Sitelinks | Number |
|---|---|---|---|
| The Rhinoceros | Drawings and Prints | 34 | `19.73.159` |
| The Rhinoceros | Drawings and Prints | 34 | `60.708.157` |
| Melencolia I | Drawings and Prints | 28 | `19.73.85` |
| Melencolia I | Drawings and Prints | 28 | `2003.446.1` |
| Melencolia I | Drawings and Prints | 28 | `43.106.1` |
| Melencolia I | Drawings and Prints | 28 | `1984.1201.18` |
| Madame X (Virginie Amélie Avegno Gautreau) | The American Wing | 27 | `16.53` |
| Washington Crossing the Delaware | The American Wing | 24 | `97.34` |
| Beauty Revealed | The American Wing | 23 | `2006.235.74` |
| Knight, Death, and the Devil | Drawings and Prints | 20 | `19.73.110` |
| Knight, Death, and the Devil | Drawings and Prints | 20 | `43.106.2` |
| Knight, Death, and the Devil | Drawings and Prints | 20 | `65.690.1` |
| Knight, Death and the Devil | Drawings and Prints | 20 | `1984.1203.40` |
| Knight, Death, and the Devil | Drawings and Prints | 20 | `66.521.95` |
| Knight, Death and the Devil | Drawings and Prints | 20 | `20.46.23` |
| Saint Jerome in His Study | Drawings and Prints | 19 | `20.46.27` |
| Saint Jerome in His Study | Drawings and Prints | 19 | `33.79.8` |
| Saint Jerome in His Study | Drawings and Prints | 19 | `19.73.68` |
| Saint Jerome in His Study | Drawings and Prints | 19 | `68.793.28` |
| Annunciation Triptych (Merode Altarpiece) | The Cloisters | 19 | `56.70a–c` |

In total, 1,350 Met numbers outside our sections have sitelinks ≥1, and 46 have ≥10.

**Cleveland** (title, department, sitelinks, inventory number):

| Title | Department | Sitelinks | Number |
|---|---|---|---|
| The Rhinoceros | Prints | 34 | `1993.9` |
| Melencolia I | Prints | 28 | `1926.211` |
| Knight, Death, and the Devil | Prints | 20 | `1965.231` |
| St. Jerome in his Study | Prints | 19 | `1972.29` |
| St. Jerome in His Study | Prints | 19 | `1989.232` |
| Adam and Eve | Prints | 11 | `1958.111` |
| Adam and Eve | Prints | 11 | `1944.473` |
| Imperial Red Cross Easter Egg | Decorative Art and Design | 9 | `1963.673` |
| Holy Family with the Butterfly | Prints | 8 | `1989.231` |
| The Holy Family with the Butterfly | Prints | 8 | `1925.73` |
| Holy Family with the Three Hares | Prints | 8 | `1922.81` |
| Twilight in the Wilderness | American Painting and Sculpture | 7 | `1965.233` |
| The Meeting of Joachim and Anna at the Golden Gate | Prints | 7 | `1959.99.4` |
| Life of the Virgin: Joachim and Anna Embracing under the Golden Gate | Prints | 7 | `1922.287` |
| The Sea Monster | Prints | 7 | `1934.340` |
| Battle of the Nudes | Prints | 6 | `1967.127` |
| View of Florence | American Painting and Sculpture | 6 | `1961.39` |
| Lapis Lazuli Easter Egg | Decorative Art and Design | 6 | `1966.436.a` |
| Miniature Crown Surprise from the Lapis Lazuli Easter Egg | Decorative Art and Design | 6 | `1966.436.b` |
| Lapis Lazuli Easter Egg | Decorative Art and Design | 6 | `1966.436` |

In total, 344 Cleveland numbers outside our sections have sitelinks ≥1, and 7 have ≥10.

### C5. `european` section only (qual, matched)

| Museum | Works with sitelinks ≥3 | Works with sitelinks ≥10 |
|---|---|---|
| Met | 266 | 49 |
| Cleveland | 19 | 2 |

## Sensitivity: union of qual and plain

The union is contaminated by cross-museum numbers (see Part B), so it is comparison only.

| | Wikidata numbers | Matched | Reason breakdown of unmatched |
|---|---|---|---|
| Met | 4,786 | 1,914 | 1,357 outside sections; 1,476 not found in source; 39 not public domain |
| Cleveland | 2,031 | 338 | 361 outside sections; 1,323 not found in source; 9 not imported |

The union adds only 11 Met and 13 Cleveland matches over qual.

## Addendum: works outside every Section, by department (distinct QIDs)

This uses only the qual files in `~/museumly-scratch/` plus the Met CSV and Cleveland `data.json`. There were no new Wikidata queries and no DB or code changes.

**Filters:**
- **Met:** `Is Public Domain = True` and a department outside the 9 mapped ones (110,953 rows).
- **Cleveland:** `share_license_status = CC0`, a non-empty `images.web.url`, and a department outside the 13 section departments (22,804 rows).
- **Matching:** by inventory number against the qual CSVs. For Met, when the CSV row has an `Object Wikidata URL`, the row counts only if it equals the QID.
- **Counting:** each QID is counted once per department, however many impressions it has. A QID that appears in two departments would count in both.
- **Zero-count departments:** departments with no QID at ≥3 are not listed.

### Met (public domain only)

| Department | QIDs ≥3 | QIDs ≥10 | Top 5 titles (sitelinks) |
|---|---|---|---|
| The American Wing | 41 | 10 | Madame X (Virginie Amélie Avegno Gautreau) (27); Washington Crossing the Delaware (24); Beauty Revealed (23); Heart of the Andes (17); The Chess Players (13) |
| Drawings and Prints | 32 | 7 | The Rhinoceros (34); Melencolia I (28); Knight, Death, and the Devil (20); Saint Jerome in His Study (19); Perspectiva Literaria (14) |
| Robert Lehman Collection | 15 | 4 | The Annunciation (15); Joséphine-Éléonore-Marie-Pauline de Galard de Bras (13); A Goldsmith in his Shop (12); The Right Hand of God Protecting the Faithful against the Rain of Fire (10); The Annunciation (7) (a different QID from the first) |
| The Cloisters | 8 | 2 | Annunciation Triptych (Merode Altarpiece) (19); The Hours of Jeanne d'Evreux, Queen of France (11); Hebrew Bible (5); The Cloisters Apocalypse (4); The Cloisters Playing Cards (4) |
| Arms and Armor | 3 | 0 | Helmet of Eight Plates in the Korean Style (6); Armor of Emperor Ferdinand I (1503–1564) (5); Armor of Henry II, King of France (5) |
| Photographs | 2 | 0 | Alice Liddell as "The Beggar Maid" (5); A Harvest of Death, Gettysburg, Pennsylvania (5) |
| Modern and Contemporary Art | 1 | 0 | Jeanne Hébuterne (5) |
| **Total (distinct QIDs)** | **102** | **23** | |

### Cleveland (CC0 with a web image only)

| Department | QIDs ≥3 | QIDs ≥10 | Top 5 titles (sitelinks) |
|---|---|---|---|
| Prints | 24 | 5 | The Rhinoceros (34); Melencolia I (28); Knight, Death, and the Devil (20); St. Jerome in his Study (19); Adam and Eve (11) |
| American Painting and Sculpture | 3 | 0 | Twilight in the Wilderness (7); View of Florence (6); Stag at Sharkey's (4) |
| Decorative Art and Design | 2 | 0 | Imperial Red Cross Easter Egg (9); Lapis Lazuli Easter Egg (6) |
| Drawings | 1 | 0 | Landscape with Wheelbarrow (3) |
| **Total (distinct QIDs)** | **30** | **5** | |

Cleveland's Photography department has none at ≥3 under these filters. Its earlier "Melencolia I"-style hits (`2012.16`, `2006.80`) were from the contaminated plain/union variant.
