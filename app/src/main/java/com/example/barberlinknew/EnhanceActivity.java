package com.example.barberlinknew;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.checkbox.MaterialCheckBox;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public class EnhanceActivity extends AppCompatActivity {

    public static final String EXTRA_STYLE_ID = "style_id";

    private HaircutStyle style;
    private final Set<String> services = new LinkedHashSet<>();
    private String drinkId = null;

    private final Map<String, MaterialCardView> serviceViews = new HashMap<>();
    private final Map<String, MaterialCardView> drinkViews = new HashMap<>();

    private MaterialCheckBox cbAge;
    private TextView tvRitualCount, tvBreakdown, tvTotal, tvDuration;
    private int gold, goldDark, outline, surface;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String styleId = getIntent().getStringExtra(EXTRA_STYLE_ID);
        for (HaircutStyle s : HaircutStyle.catalog()) {
            if (s.id.equals(styleId)) style = s;
        }
        if (style == null) { // no cut chosen, go back to the gallery
            finish();
            return;
        }

        setContentView(R.layout.activity_enhance);
        gold = ContextCompat.getColor(this, R.color.bl_gold);
        goldDark = ContextCompat.getColor(this, R.color.bl_gold_dark);
        outline = ContextCompat.getColor(this, R.color.bl_outline);
        surface = ContextCompat.getColor(this, R.color.bl_surface);

        TextView tvCut = findViewById(R.id.tvCut);
        tvCut.setText("Your cut  ·  " + style.name + "  ·  " + style.priceLabel());

        tvRitualCount = findViewById(R.id.tvRitualCount);
        tvBreakdown = findViewById(R.id.tvBreakdown);
        tvTotal = findViewById(R.id.tvTotal);
        tvDuration = findViewById(R.id.tvDuration);
        cbAge = findViewById(R.id.cbAge);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        // Grooming rituals: a list you tick
        LinearLayout llServices = findViewById(R.id.llServices);
        for (Extras.AddOn a : Extras.services()) {
            MaterialCardView card = (MaterialCardView) getLayoutInflater()
                    .inflate(R.layout.item_addon, llServices, false);
            ((TextView) card.findViewById(R.id.tvName)).setText(a.name);
            ((TextView) card.findViewById(R.id.tvMeta)).setText(a.detail);
            ((TextView) card.findViewById(R.id.tvPrice)).setText(Extras.ksh(a.priceKsh));
            card.setOnClickListener(v -> toggleService(a));
            llServices.addView(card);
            serviceViews.put(a.id, card);
        }

        // The Lounge: a two-column grid of drink cards
        GridLayout glDrinks = findViewById(R.id.glDrinks);
        int m = dp(5);
        for (Extras.AddOn a : Extras.drinks()) {
            MaterialCardView card = (MaterialCardView) getLayoutInflater()
                    .inflate(R.layout.item_drink, glDrinks, false);
            ((TextView) card.findViewById(R.id.tvName)).setText(a.name);
            ((TextView) card.findViewById(R.id.tvMeta)).setText(a.detail);
            ((TextView) card.findViewById(R.id.tvPrice)).setText(Extras.ksh(a.priceKsh));

            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED),
                    GridLayout.spec(GridLayout.UNDEFINED, 1f));
            lp.width = 0;
            lp.setMargins(m, m, m, m);
            card.setLayoutParams(lp);

            card.setOnClickListener(v -> toggleDrink(a));
            glDrinks.addView(card);
            drinkViews.put(a.id, card);
        }

        cbAge.setOnCheckedChangeListener((button, checked) -> {
            if (!checked) drinkId = null;
            refresh();
        });

        findViewById(R.id.btnContinue).setOnClickListener(v -> goNext());
        findViewById(R.id.tvSkip).setOnClickListener(v -> {
            services.clear();
            drinkId = null;
            refresh();
            goNext();
        });

        refresh();
    }

    private void toggleService(Extras.AddOn a) {
        if (!services.remove(a.id)) services.add(a.id);
        refresh();
    }

    private void toggleDrink(Extras.AddOn a) {
        if (!cbAge.isChecked()) {
            Toast.makeText(this, "Please confirm you are 18 or older to add a drink.",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        drinkId = a.id.equals(drinkId) ? null : a.id;
        refresh();
    }

    private int ritualsKsh() {
        int total = 0;
        for (String id : services) total += Extras.find(id).priceKsh;
        return total;
    }

    private int loungeKsh() {
        return drinkId == null ? 0 : Extras.find(drinkId).priceKsh;
    }

    private int totalKsh() {
        return style.priceKsh + ritualsKsh() + loungeKsh();
    }

    private int totalMinutes() {
        int minutes = 60; // the cut itself
        for (String id : services) minutes += Extras.find(id).minutes;
        return minutes;
    }

    private void refresh() {
        for (Map.Entry<String, MaterialCardView> e : serviceViews.entrySet()) {
            boolean on = services.contains(e.getKey());
            MaterialCardView card = e.getValue();
            card.setStrokeColor(on ? gold : outline);
            card.setStrokeWidth(dp(on ? 1.5f : 1f));
            MaterialCheckBox cb = card.findViewById(R.id.cbPick);
            cb.setChecked(on);
        }

        boolean adult = cbAge.isChecked();
        for (Map.Entry<String, MaterialCardView> e : drinkViews.entrySet()) {
            boolean on = e.getKey().equals(drinkId);
            MaterialCardView card = e.getValue();
            card.setStrokeColor(on ? gold : outline);
            card.setStrokeWidth(dp(on ? 1.5f : 1f));
            card.setCardBackgroundColor(on ? goldDark : surface);
            card.setAlpha(adult ? 1f : 0.45f);
        }

        int count = services.size();
        tvRitualCount.setText(count == 0 ? "None added" : count + " added");

        StringBuilder breakdown = new StringBuilder("Cut " + Extras.ksh(style.priceKsh));
        if (ritualsKsh() > 0) breakdown.append("  ·  Rituals ").append(Extras.ksh(ritualsKsh()));
        if (loungeKsh() > 0) breakdown.append("  ·  Lounge ").append(Extras.ksh(loungeKsh()));
        tvBreakdown.setText(breakdown.toString());

        int total = totalKsh();
        int minutes = totalMinutes();
        int slots = (minutes + 59) / 60;
        tvTotal.setText(Extras.ksh(total));
        tvDuration.setText("About " + Extras.duration(minutes)
                + "  ·  " + slots + (slots == 1 ? " hour slot" : " hour slots")
                + "  ·  Deposit " + Extras.ksh(total / 2));
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    // Opens the booking page with everything chosen so far
    private void goNext() {
        Intent i = new Intent(this, BookingActivity.class);
        i.putExtra(EXTRA_STYLE_ID, style.id);
        i.putExtra(BookingActivity.EXTRA_SERVICE_IDS, services.toArray(new String[0]));
        i.putExtra(BookingActivity.EXTRA_DRINK_ID, drinkId);
        startActivity(i);
    }
}