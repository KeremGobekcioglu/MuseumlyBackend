package com.kg.museumly.backend.placement;
import java.security.Key;
import java.util.Locale;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
public class Ranking {

    private Ranking()
    {

    }
    // Every Met and Cleveland coin spelling contains "coin" (checked on the server 2026-12-10).
    public static boolean isBoring(String classification) {
        if (classification == null) {
            return false;
        }
        String lower = classification.toLowerCase(Locale.ROOT);
        return lower.contains("coin") || lower.equals("bound volume");
    }
    /**
     * The first real name in a Met "a|b|c" value, or null when there is none.
     * Placeholders are skipped, so "Unidentified artist|Li Gonglin" gives "Li Gonglin".
     */
    public static String artistKey(String artistDisplayName) {
        if (artistDisplayName == null) {
            return null;
        }
        for (String part : artistDisplayName.split("\\|")) {
            String name = part.trim();
            if (!name.isEmpty() && !isPlaceholder(name)) {
                return name;
            }
        }
        return null;
    }

    private static boolean isPlaceholder(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.startsWith("unidentified")
                || lower.startsWith("unknown")
                || lower.startsWith("anonymous");
    }

    /**
     * gallery neyi tutuyor: V9'da eklenen kolon. Met'te Gallery Number, Cleveland'da current_location. Boşsa eser depoda demek.
     * != null: Cleveland importer'ı boş değeri null yapıyor. Met'te de boş değerler null geliyor.
     * !isBlank(): Sadece boşluktan oluşan bir değer varsa onu da boş say diye bir emniyet. isBlank, " " için de true döner.
     * Watson Library: Met'te 28 eserin gallery'si bu. Ama bu Met'in kütüphanesi, galeri değil, o yüzden puan almıyor.
     * equalsIgnoreCase büyük/küçük harf farkına bakmadan karşılaştırıyor.
     * Bunun için Locale gerekmiyor, çünkü karakterleri tek tek karşılaştırıyor, Türkçe kuralı uygulamıyor.
     * @param gallery
     * @return
     */
    // Watson Library is the Met's library, not a gallery (fame decisions §9).
    static boolean onDisplay(String gallery) {
        return gallery != null
                && !gallery.isBlank()
                && !gallery.trim().equalsIgnoreCase("Watson Library");
    }

    // No museum check needed: a signal a museum lacks is false / 0 on its rows.
    public static int points(RankedWork work) {
        int points = 0;
        if (work.highlight()) points += 3;
        if (work.timelineWork()) points += 2;
        if (onDisplay(work.gallery())) points += 1;
        if (work.hasDidYouKnow()) points += 2;
        if (work.exhibitionCount() >= 3) points += 1;
        if (artistKey(work.artistDisplayName()) != null) points += 1;
        return points;
    }

    // Sort keys worked out once per work, not on every comparison.
    private record Keyed(RankedWork work, boolean boring, int sitelinks, int points) {
    }
    /**
     * One department pile in deal order: boring last, famous by sitelinks, then points.
     * Ties keep a seeded shuffle order. famous = ids of winner rows (sitelinks >= 3).
     */
    public static List<RankedWork> sortPile(List<RankedWork> pile, Set<Long> famous, long seed)
    {
        // Database row order isn't guaranteed; start the shuffle from the same order every build.
        List<RankedWork> start = new ArrayList<>(pile);
        // sort by id so every time we get same build
        start.sort(Comparator.comparingLong(RankedWork::id));
        // same seed generates same random order every time.
        Collections.shuffle(start, new Random(seed));

        List<Keyed> keyed = new ArrayList<>();
        for (RankedWork work : start) {
            boolean isFamous = famous.contains(work.id());
            keyed.add(new Keyed(
                    work,
                    isBoring(work.classification()),
                    isFamous ? work.sitelinks() : 0,
                    isFamous ? 0 : points(work)));   // famous ties stay shuffled, not by points
        }
        // List.sort is stable, so equal keys keep the shuffled order.
        keyed.sort(Comparator
                .comparing(Keyed::boring)
                .thenComparing(Comparator.comparingInt(Keyed::sitelinks).reversed())
                .thenComparing(Comparator.comparingInt(Keyed::points).reversed()));
        List<RankedWork> sorted = new ArrayList<>();
        for (Keyed k : keyed) {
            sorted.add(k.work());
        }
        return sorted;
    }
}
