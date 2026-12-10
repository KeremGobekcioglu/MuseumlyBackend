# Department match report (production, read-only)

Query run read-only on the server (`default_transaction_read_only = on`). No data, code, config or containers were changed.

## a. psql output (verbatim)

```
SET
Null display is "(null)".
  source   |                department                 | total_rows | accepted_rows 
-----------+-------------------------------------------+------------+---------------
 cleveland | African Art                               |        384 |           384
 cleveland | American Painting and Sculpture           |          3 |             3
 cleveland | Art of the Americas                       |        949 |           949
 cleveland | Chinese Art                               |       2514 |          2514
 cleveland | Decorative Art and Design                 |          5 |             5
 cleveland | Drawings                                  |          1 |             1
 cleveland | Egyptian and Ancient Near Eastern Art     |       1066 |          1066
 cleveland | European Painting and Sculpture           |        725 |           725
 cleveland | Greek and Roman Art                       |        672 |           672
 cleveland | Indian and Southeast Asian Art            |       3383 |          3383
 cleveland | Islamic Art                               |        294 |           294
 cleveland | Japanese Art                              |       3241 |          3241
 cleveland | Korean Art                                |        444 |           444
 cleveland | Medieval Art                              |       4810 |          4810
 cleveland | Modern European Painting and Sculpture    |        487 |           487
 cleveland | Oceania                                   |         97 |            97
 cleveland | Prints                                    |         30 |            30
 met       | Ancient West Asian Art                    |       6211 |          6211
 met       | Arms and Armor                            |          5 |             5
 met       | Arts of Africa, Oceania, and the Americas |       6229 |          6229
 met       | Asian Art                                 |      31653 |         31645
 met       | Drawings and Prints                       |         86 |            86
 met       | Egyptian Art                              |      13727 |         13718
 met       | European Paintings                        |       2365 |          2365
 met       | European Sculpture and Decorative Arts    |      38703 |         38697
 met       | Greek and Roman Art                       |      30183 |         30176
 met       | Islamic Art                               |      13492 |         13492
 met       | Medieval Art                              |       6910 |          6910
 met       | Modern and Contemporary Art               |          2 |             2
 met       | Musical Instruments                       |          1 |             1
 met       | Photographs                               |          2 |             2
 met       | Robert Lehman Collection                  |         15 |            15
 met       | The American Wing                         |         42 |            42
 met       | The Cloisters                             |         11 |            11
(34 rows)
```

## b. Source files (verbatim)

`src/main/java/com/kg/museumly/backend/section/Section.java`

```java
package com.kg.museumly.backend.section;

import com.kg.museumly.backend.met.MetDepartment;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Copy of the app's sections, with the departments each museum contributes and the era range
// (the app's Era.erasFor). Department list order is the turn order inside a museum.
public enum Section {
    EGYPT_NEAR_EAST("egypt_near_east", Era.PREHISTORIC, Era.AD_500,
            List.of(MetDepartment.EGYPTIAN_ART, MetDepartment.ANCIENT_WEST_ASIAN_ART),
            List.of("Egyptian and Ancient Near Eastern Art")),
    GREEK_ROMAN("greek_roman", Era.PREHISTORIC, Era.AD_0,
            List.of(MetDepartment.GREEK_AND_ROMAN_ART),
            List.of("Greek and Roman Art")),
    ISLAMIC("islamic", Era.AD_500, Era.Y1900,
            List.of(MetDepartment.ISLAMIC_ART),
            List.of("Islamic Art")),
    MEDIEVAL("medieval", Era.AD_0, Era.Y1500,
            List.of(MetDepartment.MEDIEVAL_ART),
            List.of("Medieval Art")),
    EUROPEAN("european", Era.AD_1200, Era.Y1900,
            List.of(MetDepartment.EUROPEAN_PAINTINGS, MetDepartment.EUROPEAN_SCULPTURE_AND_DECORATIVE_ARTS),
            List.of("European Painting and Sculpture", "Modern European Painting and Sculpture")),
    ASIA("asia", Era.BC_2000, Era.Y2000,
            List.of(MetDepartment.ASIAN_ART),
            List.of("Chinese Art", "Japanese Art", "Korean Art", "Indian and Southeast Asian Art")),
    AFRICA_OCEANIA_AMERICAS("africa_oceania_americas", Era.BC_500, Era.Y1900,
            List.of(MetDepartment.ARTS_OF_AFRICA_OCEANIA_AMERICAS),
            List.of("African Art", "Oceania", "Art of the Americas"));

    private final String id;
    private final Era firstEra;
    private final Era lastEra;
    private final List<MetDepartment> metDepartments;
    private final List<String> clevelandDepartments;

    Section(String id, Era firstEra, Era lastEra,
            List<MetDepartment> metDepartments, List<String> clevelandDepartments) {
        this.id = id;
        this.firstEra = firstEra;
        this.lastEra = lastEra;
        this.metDepartments = metDepartments;
        this.clevelandDepartments = clevelandDepartments;
    }

    public String getId() {
        return id;
    }

    public List<MetDepartment> getMetDepartments() {
        return metDepartments;
    }

    public List<String> getClevelandDepartments() {
        return clevelandDepartments;
    }

    // Every era from firstEra to lastEra, in timeline order.
    public List<Era> eras() {
        List<Era> result = new ArrayList<>();
        for (Era era : Era.values()) {
            if (era.compareTo(firstEra) >= 0 && era.compareTo(lastEra) <= 0) {
                result.add(era);
            }
        }
        return result;
    }

    public static Set<String> clevelandDepartmentNames() {
        Set<String> result = new HashSet<>();
        for (Section section : values()) {
            result.addAll(section.clevelandDepartments);
        }
        return Set.copyOf(result);
    }
}
```

`src/main/java/com/kg/museumly/backend/met/MetDepartment.java`

```java
package com.kg.museumly.backend.met;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

public enum MetDepartment {
    ANCIENT_WEST_ASIAN_ART(3, "Ancient West Asian Art"),
    ARTS_OF_AFRICA_OCEANIA_AMERICAS(5, "Arts of Africa, Oceania, and the Americas"),
    ASIAN_ART(6, "Asian Art"),
    EGYPTIAN_ART(10, "Egyptian Art"),
    EUROPEAN_PAINTINGS(11, "European Paintings"),
    EUROPEAN_SCULPTURE_AND_DECORATIVE_ARTS(12, "European Sculpture and Decorative Arts"),
    GREEK_AND_ROMAN_ART(13, "Greek and Roman Art"),
    ISLAMIC_ART(14, "Islamic Art"),
    MEDIEVAL_ART(17, "Medieval Art");

    private final int metId;
    private final String csvName;

    MetDepartment(int metId, String csvName) {
        this.metId = metId;
        this.csvName = csvName;
    }
    public String getCsvName()
    {
        return csvName;
    }

    public static Optional<MetDepartment> fromMetId(int metId)
    {
        for(MetDepartment metDepartment : values())
        {
            if(metDepartment.metId == metId)
                return Optional.of(metDepartment);
        }
        return Optional.empty();
    }

    public static Set<String> csvNames()
    {
        Set<String> result = new HashSet<>();
        for(MetDepartment metDepartment : values())
        {
            result.add(metDepartment.csvName);
        }
        return Set.copyOf(result);
    }
}
```

## c. Comparison

All 22 section/museum/name entries match a row exactly (case and spaces). There are no "NO MATCH" entries.

| Section | Museum | Name used by Section | Matching row | accepted_rows |
|---|---|---|---|---|
| EGYPT_NEAR_EAST | Met | Egyptian Art | met / Egyptian Art | 13718 |
| EGYPT_NEAR_EAST | Met | Ancient West Asian Art | met / Ancient West Asian Art | 6211 |
| EGYPT_NEAR_EAST | Cleveland | Egyptian and Ancient Near Eastern Art | cleveland / same | 1066 |
| GREEK_ROMAN | Met | Greek and Roman Art | met / Greek and Roman Art | 30176 |
| GREEK_ROMAN | Cleveland | Greek and Roman Art | cleveland / same | 672 |
| ISLAMIC | Met | Islamic Art | met / Islamic Art | 13492 |
| ISLAMIC | Cleveland | Islamic Art | cleveland / same | 294 |
| MEDIEVAL | Met | Medieval Art | met / Medieval Art | 6910 |
| MEDIEVAL | Cleveland | Medieval Art | cleveland / same | 4810 |
| EUROPEAN | Met | European Paintings | met / European Paintings | 2365 |
| EUROPEAN | Met | European Sculpture and Decorative Arts | met / same | 38697 |
| EUROPEAN | Cleveland | European Painting and Sculpture | cleveland / same | 725 |
| EUROPEAN | Cleveland | Modern European Painting and Sculpture | cleveland / same | 487 |
| ASIA | Met | Asian Art | met / Asian Art | 31645 |
| ASIA | Cleveland | Chinese Art | cleveland / same | 2514 |
| ASIA | Cleveland | Japanese Art | cleveland / same | 3241 |
| ASIA | Cleveland | Korean Art | cleveland / same | 444 |
| ASIA | Cleveland | Indian and Southeast Asian Art | cleveland / same | 3383 |
| AFRICA_OCEANIA_AMERICAS | Met | Arts of Africa, Oceania, and the Americas | met / same | 6229 |
| AFRICA_OCEANIA_AMERICAS | Cleveland | African Art | cleveland / same | 384 |
| AFRICA_OCEANIA_AMERICAS | Cleveland | Oceania | cleveland / same | 97 |
| AFRICA_OCEANIA_AMERICAS | Cleveland | Art of the Americas | cleveland / same | 949 |

Department rows in the database that no Section uses:

- Cleveland: American Painting and Sculpture (3), Decorative Art and Design (5), Drawings (1), Prints (30).
- Met: Arms and Armor (5), Drawings and Prints (86), Modern and Contemporary Art (2), Musical Instruments (1), Photographs (2), Robert Lehman Collection (15), The American Wing (42), The Cloisters (11).

Met departments used by Section that have non-ACCEPTED rows:

- Asian Art: 8
- Egyptian Art: 9
- European Sculpture and Decorative Arts: 6
- Greek and Roman Art: 7

## d. Met department column: names or numbers

Names (for example "Asian Art", "Egyptian Art"). The numeric Met IDs (3, 5, 6, ...) exist only in `MetDepartment` as `metId`; none appear in the `department` column.

## e. (null) department rows

None. No row in the output shows `(null)`, for either source.
