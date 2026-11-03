package com.example.barberlinknew;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HaircutStyle {

    public static final int MIN_PRICE_KSH = 1000;

    public final String id;
    public final String name;
    public final int priceKsh;
    public final int imageRes;

    public HaircutStyle(String id, String name, int priceKsh, int imageRes) {
        if (priceKsh < MIN_PRICE_KSH) {
            throw new IllegalArgumentException(name + " must cost at least KSh " + MIN_PRICE_KSH);
        }
        this.id = id;
        this.name = name;
        this.priceKsh = priceKsh;
        this.imageRes = imageRes;
    }

    /** Half the price, paid up front to secure the booking. */
    public int depositKsh() {
        return priceKsh / 2;
    }

    public String priceLabel() {
        return String.format(Locale.US, "KSh %,d", priceKsh);
    }

    /** Sample catalogue for now. Later this moves to Firestore so the admin can edit it. */
    public static List<HaircutStyle> catalog() {
        List<HaircutStyle> list = new ArrayList<>();
        list.add(new HaircutStyle("low_fade", "Low Fade", 1200, R.drawable.style_low_fade));
        list.add(new HaircutStyle("classic_fade", "Classic Fade", 1200, R.drawable.style_classic_fade));
        list.add(new HaircutStyle("skin_fade", "Skin Fade", 1500, R.drawable.style_skin_fade));
        list.add(new HaircutStyle("drop_fade", "Drop Fade", 1500, R.drawable.style_drop_fade));
        list.add(new HaircutStyle("high_fade", "High Fade", 1300, R.drawable.style_high_fade));
        list.add(new HaircutStyle("temple_fade", "Temple Fade", 1300, R.drawable.style_temple_fade));
        list.add(new HaircutStyle("southside_fade", "Southside Fade", 1300, R.drawable.style_southside_fade));
        list.add(new HaircutStyle("afro_fade", "Afro Fade", 1500, R.drawable.style_afro_fade));
        list.add(new HaircutStyle("buzz_cut", "Buzz Cut", 1000, R.drawable.style_buzz_cut));
        list.add(new HaircutStyle("waves_360", "360 Waves", 1800, R.drawable.style_waves_360));
        return list;
    }
}