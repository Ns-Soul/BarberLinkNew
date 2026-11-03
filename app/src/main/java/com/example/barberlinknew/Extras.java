package com.example.barberlinknew;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** The add-on menu: grooming rituals and lounge drinks. */
public final class Extras {

    private Extras() {}

    public static class AddOn {
        public final String id;
        public final String name;
        public final int priceKsh;
        public final int minutes;
        public final boolean isDrink;
        public final String detail;

        AddOn(String id, String name, int priceKsh, int minutes, boolean isDrink, String detail) {
            this.id = id;
            this.name = name;
            this.priceKsh = priceKsh;
            this.minutes = minutes;
            this.isDrink = isDrink;
            this.detail = detail;
        }
    }

    // ---- Edit prices, times and descriptions here ----
    private static final List<AddOn> SERVICES = Arrays.asList(
            new AddOn("head_wash", "Hot towel head wash", 500, 15, false, "15 minutes"),
            new AddOn("scalp_massage", "Scalp & shoulder massage", 800, 20, false, "20 minutes"),
            new AddOn("beard_towel", "Beard sculpt & hot towel", 700, 20, false, "20 minutes"),
            new AddOn("manicure", "Manicure, cut & polish", 800, 30, false, "30 minutes"),
            new AddOn("pedicure", "Foot soak & pedicure", 1000, 30, false, "30 minutes")
    );

    private static final List<AddOn> DRINKS = Arrays.asList(
            new AddOn("whisky", "Whisky", 600, 0, true, "Neat or on the rocks"),
            new AddOn("cognac", "Cognac", 800, 0, true, "Served in a snifter"),
            new AddOn("champagne", "Champagne", 900, 0, true, "A glass of brut"),
            new AddOn("gin_tonic", "Gin & tonic", 600, 0, true, "With a twist of lime"),
            new AddOn("red_wine", "Red wine", 500, 0, true, "A glass of house red"),
            new AddOn("white_wine", "White wine", 500, 0, true, "A chilled house white")
    );

    public static List<AddOn> services() { return SERVICES; }
    public static List<AddOn> drinks() { return DRINKS; }

    public static AddOn find(String id) {
        for (AddOn a : SERVICES) if (a.id.equals(id)) return a;
        for (AddOn a : DRINKS) if (a.id.equals(id)) return a;
        return null;
    }

    public static String ksh(int amount) {
        return String.format(Locale.US, "KSh %,d", amount);
    }

    public static String duration(int minutes) {
        int h = minutes / 60, m = minutes % 60;
        if (h == 0) return m + " min";
        if (m == 0) return h + " hr";
        return h + " hr " + m + " min";
    }
}