# Wikidata ↔ Met match verification (sample)

Read-only and local-only. No code changes, no commits, no DB writes; the VPS was not touched. Wikidata was read with `wbgetentities` only (`props=labels|claims`, `languages=en`, ≤50 ids per call, User-Agent `MuseumlyResearch/0.1 (local research script)`, one call at a time with a 2 s pause, 7 calls). No SPARQL was needed.

- **Seed:** `20261207` (Python `random.Random`)
- **Sample file:** `~/museumly-scratch/match_sample.csv`. It has 111 rows, with every CSV and Wikidata field, each check, the verdict and the reason.
- **Inputs:** all three scratch files were present and none was rebuilt. Met CSV: `~/museumly-data/MetObjects.csv` (502,949 records, 260,409 with `Is Public Domain = True`).

## How the pairs were built

- **Method A:** rows of `wikidata_met_by_id.csv` whose `met_object_id` is a public-domain Object ID. This gives 2,680 pairs (2,677 objects). The one non-numeric value, `1999.184.1`, is handled in group 5.
- **Method B:** `matched_met_rebuilt.csv` covers only the 9 section departments. I recomputed method B from `raw_met_qual_rerun.csv` over **all** public-domain rows, so groups 4 and 2b and the union could be counted.
  - "Shared by several Object IDs" counts every CSV row with that number, public domain or not. This is the rule that reproduces the rebuilt file; a public-domain-only rule gives 13 more objects.
  - With that rule, the 9-department subset has exactly the rebuilt file's **1,883 objects**. It has 4 more pairs: inventory numbers 49.24, 49.7.21, 55.44 and 2004.88 each have 2 QIDs, and the rebuilt file kept one row per object.
  - Method B over all public-domain rows: **3,034 pairs, 3,029 objects**. 78 pairs were resolved through `Object Wikidata URL`.
- **Groups:** groups 1–3 come from the 9 section departments and group 4 from the other departments, so groups 1–4 don't overlap. "Only A" and "only B" are set at the (Object ID, QID) pair level.

### Deviations from the requested sample
- **Group 2:** it could not contain the 10 pairs resolved through `Object Wikidata URL`. **All 78 such pairs are also found by method A**, so none is "only B". I added **group 2b**: 10 of these pairs drawn from both methods, half with sitelinks ≥3.
- **Group 3:** the pool has only 25 "only A" pairs in the section departments, and only 6 of them have sitelinks ≥3. So group 3 has 6 at ≥3, not about 7–8.
- **Group 4:** it drew from 5 departments: American Wing, Drawings and Prints, Robert Lehman Collection, Costume Institute, and Modern and Contemporary Art. The draw contained no Cloisters or Arms and Armor pair.
- **Overlaps:** 437056 (2 QIDs) and 441672/Q19911435 were drawn into group 3 and also appear in group 5. 436446/Q3235403 is in both group 1 and group 2b. That leaves 107 distinct pairs in the 111 rows.

## 1. Summary: group × verdict

| Group | Pairs | Sitelinks ≥3 | Departments | CORRECT | SUSPICIOUS | WRONG |
|---|---|---|---|---|---|---|
| 1 Both methods (section depts) | 30 | 15 | 9 | 30 | 0 | 0 |
| 2 Only method B (section depts) | 30 | 15 | 5 | 27 | 2 | 1 |
| 2b Resolved through `Object Wikidata URL` (all also method A) | 10 | 5 | 5 | 10 | 0 | 0 |
| 3 Only method A (section depts) | 15 | 6 | 8 | 7 | 6 | 2 |
| 4 Outside the 9 section depts (either method) | 20 | 10 | 5 | 18 | 2 | 0 |
| 5 Special cases | 6 | 2 | 2 | 2 | 3 | 1 |
| **Total (rows)** | **111** | | | **94** | **13** | **4** |

**Check results over all 111 rows**

| Check | Result |
|---|---|
| Title | same 66, similar 35, different 9, CSV title empty 1 |
| Creator | same 46, similar 12, both empty 30, one empty 14, different 9 |
| Date | inside 84, missing 27, outside 0 |
| IDs | P3634 = Object ID in 79 rows; Met-qualified P217 = Object Number in 92 rows |
| CSV `Object Wikidata URL` | equals the QID 70, different 10, empty 31 |

Notes on these counts:
- **Creator "different":** 8 of the 9 are Dürer prints, where `wbgetentities` returned **no English label for Q5580**. The CSV `Artist Wikidata URL` on those rows is Q5580, so the creator ID matches. The other one is #64 ("anonymous work" vs "Unidentified artist"). #95 has a real attribution difference, but the automatic check scored it "similar" because both names contain "van der" (see the notes).
- **Date "missing":** almost all are items without P571, mostly the recent Q131557xxx batch items and Q116xxxxxx Met-created items.
- **Date "inside":** includes 23 dates at century or decade precision, checked against the century or decade with slack.

**What the groups show**
- **Group 2 (only B):**
  - 13 of 30 pairs are **Hokusai print impressions**. The Wikidata item lists several JP numbers in P217, but P3634 is on one impression only or missing. All of these are CORRECT.
  - 14 are recent `Q131557xxx` items with 1 sitelink that have no P3634. At least one (#59) duplicates a Met-created item that has P3634 (see the notes).
- **Group 3 (only A):** method B missed these for two reasons. Either the item has no Met-qualified P217, or the P217 is formatted differently from the CSV ("2006.272a" and "2006.272b" vs "2006.272a, b"; "1979.447" vs "1979.447a, b"; "MET 31.3.166"; "13.228.1-2").
- **Part vs whole:** most SUSPICIOUS rows are part/whole mismatches. The Wikidata item covers a larger whole (a book, a manuscript, a group of objects, a site) or a smaller part (one panel, one side) than the Met object. Its sitelinks therefore may belong to something other than the Met object.

## 2. SUSPICIOUS and WRONG pairs in full

`#` is the row index in the run. Dates are CSV `Object Begin Date`–`Object End Date` (CSV `Object Date`) and the Wikidata P571 year(s).

### WRONG

| # | Group | Object ID | Object Number | QID | Sitelinks | CSV title / artist / date | Wikidata label / creator / date | Reason |
|---|---|---|---|---|---|---|---|---|
| 33 | 2_onlyB | 544531 | 31.6.8 | Q3349925 | 8 | Facsimile Painting of Geese, Tomb of Nefermaat and Itet / Charles K. Wilkinson / -2575–-2575 (ca. 2575–2551 BCE) | Meidum Geese / — / -2550 | Item is the original Meidum Geese fresco (P31 fresco, P195 Egyptian Museum Cairo); the Met object is a 20th-century facsimile by Charles K. Wilkinson. The CSV URL points to Q116235412 'Facsimile Painting of Geese…'. |
| 60 | 3_onlyA | 314034 | 1979.290 | Q55625155 | 5 | Lupona (royal seat) / Ngongo ya Chintu, formerly known as the "Buli Master" / 1835–1875 (ca. 1840–1870) | Ngongo ya Chintu / — / — | Item is a human (P31 human), the artist Ngongo ya Chintu, and carries P3634 = 314034. The CSV URL points to Q81385532 'Prestige Stool: Female Caryatid'. |
| 68 | 3_onlyA | 910384 | 2024.303 | Q135231266 | 1 | A Book Peddler / Master of the Canesso Peddler / 1665–1695 (ca. 1670–90) | Master of the Canesso Peddler / — / — | Item is a human (P31 human), the 'Master of the Canesso Peddler', and carries P3634 = 910384. |
| 110 | 5_special | 512837 | 1999.184.1 | Q87664688 | 2 | Five Men / Lutterodt and Son Studio/Albert George Lutterodt/George A. G. Lutterodt / 1875–1885 (ca. 1880–85) | Lutterodt photographers / — / — | P3634 holds an Object Number (1999.184.1), and the item is a photographic studio (P31 photographic studio), not the photograph 'Five Men' (object 512837). |

### SUSPICIOUS

| # | Group | Object ID | Object Number | QID | Sitelinks | CSV title / artist / date | Wikidata label / creator / date | Reason |
|---|---|---|---|---|---|---|---|---|
| 44 | 2_onlyB | 247017 | 03.14.13a–g | Q682404 | 9 | Cubiculum (bedroom) from the Villa of P. Fannius Synistor at Boscoreale / — / -50–-40 (ca. 50–40 BCE) | Villa Boscoreale / — / — | Wikidata item is the archaeological site (P31 archaeological site), not the bedroom; the CSV URL also points to it. Its sitelinks are for the villa. |
| 58 | 2_onlyB | 37846 | 1972.238 | Q115863983 | 1 | (empty title) / Sa Nana / 1510–1540 (ca. 1520–30) | Dispersed Bhagavata Purana / — / 1520 | Item is the whole dispersed Bhagavata Purana manuscript (P217 lists 28 numbers in about 20 collections); the Met object is one page. The CSV URL points to the page item Q78915130. |
| 61 | 3_onlyA | 544442 | 31.3.166 | Q5839573 | 3 | Sphinx of Hatshepsut / — / -1473–-1458 (ca. 1473–1458 BCE) | Sphinxes of Hatshepsut / — / -1479, -1458 | Item 'Sphinxes of Hatshepsut' covers the group of sphinxes; the CSV URL points to the single-object item Q29385787. Method B missed it because the item's P217 is 'MET 31.3.166'. |
| 62 | 3_onlyA | 437056 | 14.40.626–27 | Q3937623 | 11 | Tommaso di Folco Portinari (1428–1501); Maria Portinari (Maria Maddalena Baroncelli, born 1456) / Hans Memling / 1465–1475 (ca. 1470) | Portrait of Maria Portinari / Hans Memling / 1470, 1470 | The Met object is the pair of panels (14.40.626–27); the item is only the Maria panel (P217 14.40.627). The CSV URL points to Q22443796. |
| 63 | 3_onlyA | 437056 | 14.40.626–27 | Q22443796 | 6 | Tommaso di Folco Portinari (1428–1501); Maria Portinari (Maria Maddalena Baroncelli, born 1456) / Hans Memling / 1465–1475 (ca. 1470) | Portrait of Tommaso di Folco Portinari / Hans Memling / 1470 | The Met object is the pair of panels (14.40.626–27); the item is only the Tommaso panel (P217 14.40.626). The CSV URL agrees with this QID. |
| 66 | 3_onlyA | 446539 | 13.228.1 | Q109100182 | 1 | Qur'an of Ibrahim Sultan / Ibrahim Sultan / 1426–1428 (dated 830 AH/1427 CE) | Qur'an of Ibrahim Sultan / Ibrahim Sultan / 1427 | Item covers both volumes (P3634 446539 and 446540, P217 13.228.1-2); the Met object is volume 13.228.1. |
| 67 | 3_onlyA | 464446 | 17.190.473a | Q33092835 | 1 | Half of a Prayer Bead with Jesus Carrying the Cross / — / 1500–1525 (early 16th century) | Prayer Bead with Jesus Carrying the Cross and the Crucifixion / — / 1550 | The Met object is half of a prayer bead (17.190.473a); the item is the whole bead (P217 17.190.473). |
| 70 | 3_onlyA | 464440 | 17.190.457a, b | Q33093075 | 1 | Half of a Prayer Bead with the Prayer of the Rosary / — / 1500–1525 (early 16th century) | Prayer Bead with the Prayer of the Rosary and the Lamentation / — / 1550 | The CSV title says 'Half of a Prayer Bead' (17.190.457a, b); the item is the whole bead (P217 17.190.457). |
| 78 | 4_outside | 459207 | 1975.1.2490 | Q1671114 | 10 | The Right Hand of God Protecting the Faithful against the Demons / Jean Fouquet / 1449–1463 (ca. 1452–60) | Hours of Étienne Chevalier / Jean Fouquet / 1450 | Item is the whole Hours of Étienne Chevalier (leaves in 7 collections); the Met object is one leaf. The CSV URL agrees with this QID. |
| 80 | 4_outside | 345010 | 18.58.2 | Q7401917 | 4 | Apocalypsis cu Figuris / Albrecht Dürer/Hieronymus Hölzel / 1511–1511 (1511) | Saint Michael Fighting the Dragon / Q5580 (no English label returned) / 1496, 1498 | The CSV Object Name is 'Book' (the 1511 Apocalypsis cum figuris); the item is one woodcut, Saint Michael Fighting the Dragon, with 5 Met object IDs. The CSV URL agrees with this QID. |
| 105 | 5_special | 437056 | 14.40.626–27 | Q22443796 | 6 | Tommaso di Folco Portinari (1428–1501); Maria Portinari (Maria Maddalena Baroncelli, born 1456) / Hans Memling / 1465–1475 (ca. 1470) | Portrait of Tommaso di Folco Portinari / Hans Memling / 1470 | Same as group 3: the item is the Tommaso panel only. |
| 106 | 5_special | 437056 | 14.40.626–27 | Q3937623 | 11 | Tommaso di Folco Portinari (1428–1501); Maria Portinari (Maria Maddalena Baroncelli, born 1456) / Hans Memling / 1465–1475 (ca. 1470) | Portrait of Maria Portinari / Hans Memling / 1470, 1470 | Same as group 3: the item is the Maria panel only. |
| 109 | 5_special | 441672 | 2011.485a, b | Q78632682 | 1 | The Dormition of the Virgin; (reverse) Christ Carrying the Cross / Hans Schäufelein/Master of Engerda / 1505–1515 (ca. 1510) | Christ Carrying the Cross (reverse) / Hans Leonhard Schäufelein / 1510 | The item is the reverse side only ('Christ Carrying the Cross (reverse)'). The CSV URL points to Q19911435, which covers both sides. |

### Notes on CORRECT pairs worth knowing

- #0 324291 / Q5901143 (1_both): The titles differ ('Achaemenid Persian Lion Rhyton'), but both IDs and the CSV URL match.
- #59 463409 / Q131557542 (2_onlyB): Same artwork, but a duplicate item: the CSV URL points to Q116276381 (also P217 10.18.1, P3634 463409).
- #73 231788 / Q56599585 (3_onlyA): 'La Capresse des Colonies' is the French title of the same sculpture.
- #74 195055 / Q132551643 (3_onlyA): A cast of the same medal: the item lists 3 Met object IDs (196766, 461258, 195055) and P217 31.33.127.
- #82 485518 / Q29049154 (4_outside): Same artwork: 'Antigrazioso' is the Italian title. The CSV URL points to the other item Q29385542 'Antigraceful' (P3634 485518). Q29049154 is also in collection Q1492387.
- #95 436522 / Q19912002 (2b_resolved): The creators differ: the CSV has Hugo van der Goes; Wikidata P170 has Rogier van der Weyden and Jan van Eyck. Title, date, both IDs and the CSV URL match.
- #77, #80, #83, #89, #90, #94, #97, #104 (Dürer): the CSV `Artist Wikidata URL` is Q5580, the same as the item's P170, but `wbgetentities` returned no English label for Q5580.

## 3. Pairs to open by hand (3 per group)

| Group | Verdict | Object ID | QID | Title (CSV) | Met | Wikidata |
|---|---|---|---|---|---|---|
| 1_both | CORRECT | 324291 | Q5901143 | Vessel terminating in the forepart of a fantastic leonine creature | https://www.metmuseum.org/art/collection/search/324291 | https://www.wikidata.org/wiki/Q5901143 |
| 1_both | CORRECT | 436545 | Q3035829 | Manuel Osorio Manrique de Zuñiga (1784–1792) | https://www.metmuseum.org/art/collection/search/436545 | https://www.wikidata.org/wiki/Q3035829 |
| 1_both | CORRECT | 78748 | Q60571061 | The Colors of Spring (Haru no iro) 春の色 | https://www.metmuseum.org/art/collection/search/78748 | https://www.wikidata.org/wiki/Q60571061 |
| 2_onlyB | CORRECT | 56131 | Q18173411 | The Waterwheel at Onden (Onden no suisha), from the series Thirty-six  | https://www.metmuseum.org/art/collection/search/56131 | https://www.wikidata.org/wiki/Q18173411 |
| 2_onlyB | WRONG | 544531 | Q3349925 | Facsimile Painting of Geese, Tomb of Nefermaat and Itet | https://www.metmuseum.org/art/collection/search/544531 | https://www.wikidata.org/wiki/Q3349925 |
| 2_onlyB | SUSPICIOUS | 37846 | Q115863983 | (empty title) | https://www.metmuseum.org/art/collection/search/37846 | https://www.wikidata.org/wiki/Q115863983 |
| 3_onlyA | WRONG | 314034 | Q55625155 | Lupona (royal seat) | https://www.metmuseum.org/art/collection/search/314034 | https://www.wikidata.org/wiki/Q55625155 |
| 3_onlyA | SUSPICIOUS | 544442 | Q5839573 | Sphinx of Hatshepsut | https://www.metmuseum.org/art/collection/search/544442 | https://www.wikidata.org/wiki/Q5839573 |
| 3_onlyA | CORRECT | 195055 | Q132551643 | Federigo da Montefeltro, Duke of Urbino | https://www.metmuseum.org/art/collection/search/195055 | https://www.wikidata.org/wiki/Q132551643 |
| 4_outside | SUSPICIOUS | 459207 | Q1671114 | The Right Hand of God Protecting the Faithful against the Demons | https://www.metmuseum.org/art/collection/search/459207 | https://www.wikidata.org/wiki/Q1671114 |
| 4_outside | SUSPICIOUS | 345010 | Q7401917 | Apocalypsis cu Figuris | https://www.metmuseum.org/art/collection/search/345010 | https://www.wikidata.org/wiki/Q7401917 |
| 4_outside | CORRECT | 485518 | Q29049154 | Antigraceful | https://www.metmuseum.org/art/collection/search/485518 | https://www.wikidata.org/wiki/Q29049154 |
| 5_special | SUSPICIOUS | 437056 | Q3937623 | Tommaso di Folco Portinari (1428–1501); Maria Portinari (Maria Maddale | https://www.metmuseum.org/art/collection/search/437056 | https://www.wikidata.org/wiki/Q3937623 |
| 5_special | SUSPICIOUS | 441672 | Q78632682 | The Dormition of the Virgin; (reverse) Christ Carrying the Cross | https://www.metmuseum.org/art/collection/search/441672 | https://www.wikidata.org/wiki/Q78632682 |
| 5_special | WRONG | 512837 | Q87664688 | Five Men | https://www.metmuseum.org/art/collection/search/512837 | https://www.wikidata.org/wiki/Q87664688 |

## 4. Extra counts (whole data, no sampling)

### Method B: shared Object Numbers with no `Object Wikidata URL` match (skipped)

These are counted over all public-domain rows, with sharing counted across all CSV rows as above.

| | Count |
|---|---|
| Object Numbers in the qual results that are shared by several Object IDs and are skipped | **22** (44 Object IDs, 29 of them public domain) |
| …of which no sharing row has a matching `Object Wikidata URL` | **20** |
| …of which the only match is on a non-public-domain row (49.92.1 → 488563; 49.70.56 → 488501, both Modern and Contemporary Art) | 2 |
| Skipped numbers with sitelinks ≥3 | **0** (the maximum is 2: 19.74.1, 49.92.1, 91.1.80) |

There is no ≥3 list, because none qualifies.

- In 13 of the 22, a public-domain Medieval Art or European Sculpture object shares its number with a non-public-domain Drawings and Prints row. Examples: 46.85.1, 41.100.188, 23.21.2.
- Several of these public-domain rows have a CSV URL pointing to a different Met-created item (Q116xxxxxx). For example, 467760 points to Q116236438, while the qual result has Q131557660 for the same number 41.100.188.

### Union of A and B (public domain)

Objects are counted once, at the maximum sitelinks over their QIDs.

| | Objects | Sitelinks ≥3 |
|---|---|---|
| 9 section departments | 1,905 | **360** |
| Other departments | 1,176 | **166** |
| **Total** | **3,081** | **526** |

For reference, method A alone has 2,677 public-domain objects, and method B over all public-domain rows has 3,029.

## 5. Seed and sample file

- Seed: **20261207**
- Sample: `~/museumly-scratch/match_sample.csv` (111 rows)
- The scripts are in the session scratchpad, not in the repo. The raw Wikidata responses were not kept outside it.
