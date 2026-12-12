package com.kg.museumly.backend.section;

import java.util.Optional;

// Copy of the app's Era: same ids, ranges and order. Declaration order is timeline order.
// Ids go into list keys ("asia@1700s"), so treat them as permanent. Both ends are inclusive.
public enum Era {
    PREHISTORIC("prehistoric", -1_000_000, -3001),
    BC_3000("3000bc", -3000, -2001),
    BC_2000("2000bc", -2000, -1001),
    BC_1000("1000bc", -1000, -501),
    BC_500("500bc", -500, -1),
    AD_0("ad0", 0, 499),
    AD_500("ad500", 500, 999),
    AD_1000("ad1000", 1000, 1199),
    AD_1200("ad1200", 1200, 1399),
    Y1400("1400s", 1400, 1499),
    Y1500("1500s", 1500, 1599),
    Y1600("1600s", 1600, 1699),
    Y1700("1700s", 1700, 1799),
    Y1800("1800s", 1800, 1899),
    Y1900("1900s", 1900, 1999),
    Y2000("2000s", 2000, 2099);

    private final String id;
    private final int begin;
    private final int end;

    Era(String id, int begin, int end) {
        this.id = id;
        this.begin = begin;
        this.end = end;
    }

    public String getId() {
        return id;
    }

    public int getBegin() {
        return begin;
    }

    public int getEnd() {
        return end;
    }

    // The era with this id ("1600s"), or empty for an unknown one.
    public static Optional<Era> fromId(String id) {
        for (Era era : values()) {
            if (era.id.equals(id)) {
                return Optional.of(era);
            }
        }
        return Optional.empty();
    }
}
