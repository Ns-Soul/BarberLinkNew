package com.example.barberlinknew;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class MyBookingsActivity extends AppCompatActivity {

    private static final String NOT_ACTIVE = "NOT_ACTIVE";

    private static class Item {
        DocumentSnapshot doc;
        long startMillis;
        long endMillis;
        boolean upcoming;
    }

    private FirebaseFirestore db;
    private FirebaseUser user;

    private LinearLayout llUpcoming, llPast;
    private TextView tvLoading, tvEmpty, tvUpcomingHeader, tvPastHeader;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        db = FirebaseFirestore.getInstance();

        setContentView(R.layout.activity_my_bookings);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        llUpcoming = findViewById(R.id.llUpcoming);
        llPast = findViewById(R.id.llPast);
        tvLoading = findViewById(R.id.tvLoading);
        tvEmpty = findViewById(R.id.tvEmpty);
        tvUpcomingHeader = findViewById(R.id.tvUpcomingHeader);
        tvPastHeader = findViewById(R.id.tvPastHeader);

        loadBookings();
    }

    // ---------- Loading ----------

    private void loadBookings() {
        tvLoading.setText("Fetching your bookings...");
        tvLoading.setVisibility(View.VISIBLE);

        db.collection("bookings").whereEqualTo("userId", user.getUid()).get()
                .addOnSuccessListener(snap -> render(snap.getDocuments()))
                .addOnFailureListener(e -> {
                    tvLoading.setText("We couldn't load your bookings. Check your connection.");
                    tvLoading.setVisibility(View.VISIBLE);
                });
    }

    private void render(List<DocumentSnapshot> docs) {
        llUpcoming.removeAllViews();
        llPast.removeAllViews();
        tvLoading.setVisibility(View.GONE);

        long now = System.currentTimeMillis();
        List<Item> upcoming = new ArrayList<>();
        List<Item> past = new ArrayList<>();

        for (DocumentSnapshot d : docs) {
            Item it = new Item();
            it.doc = d;
            it.startMillis = millisFor(d.getString("date"), num(d, "startHour"));
            it.endMillis = millisFor(d.getString("date"), num(d, "endHour"));
            it.upcoming = "confirmed".equals(d.getString("status")) && it.endMillis > now;
            if (it.upcoming) upcoming.add(it);
            else past.add(it);
        }

        // Soonest first for upcoming, most recent first for past
        Collections.sort(upcoming, (a, b) -> Long.compare(a.startMillis, b.startMillis));
        Collections.sort(past, (a, b) -> Long.compare(b.startMillis, a.startMillis));

        for (Item it : upcoming) llUpcoming.addView(card(it, now));
        for (Item it : past) llPast.addView(card(it, now));

        tvUpcomingHeader.setVisibility(upcoming.isEmpty() ? View.GONE : View.VISIBLE);
        tvPastHeader.setVisibility(past.isEmpty() ? View.GONE : View.VISIBLE);
        tvEmpty.setVisibility(docs.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private int num(DocumentSnapshot d, String field) {
        Long v = d.getLong(field);
        return v == null ? 0 : v.intValue();
    }

    private long millisFor(String date, int hour) {
        try {
            Date day = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date);
            Calendar c = Calendar.getInstance();
            c.setTime(day);
            c.set(Calendar.HOUR_OF_DAY, hour);
            c.set(Calendar.MINUTE, 0);
            c.set(Calendar.SECOND, 0);
            return c.getTimeInMillis();
        } catch (ParseException | NullPointerException e) {
            return 0;
        }
    }

    // ---------- One booking card ----------

    private View card(Item it, long now) {
        DocumentSnapshot d = it.doc;
        View v = getLayoutInflater().inflate(R.layout.item_booking, null, false);

        String styleId = d.getString("styleId");
        String styleName = d.getString("styleName");
        for (HaircutStyle s : HaircutStyle.catalog()) {
            if (s.id.equals(styleId)) {
                ((ImageView) v.findViewById(R.id.ivStyle)).setImageResource(s.imageRes);
                if (styleName == null) styleName = s.name;
            }
        }
        ((TextView) v.findViewById(R.id.tvStyleName)).setText(styleName == null ? "Booking" : styleName);
        ((TextView) v.findViewById(R.id.tvExtras)).setText(extrasLine(d));

        String status = d.getString("status");
        TextView tvStatus = v.findViewById(R.id.tvStatus);
        boolean cancelled = "cancelled".equals(status);
        if (cancelled) {
            tvStatus.setText("Cancelled");
            tvStatus.setTextColor(ContextCompat.getColor(this, R.color.bl_error));
        } else if (it.upcoming) {
            tvStatus.setText("Confirmed");
            tvStatus.setTextColor(ContextCompat.getColor(this, R.color.bl_gold));
        } else {
            tvStatus.setText("Completed");
            tvStatus.setTextColor(ContextCompat.getColor(this, R.color.bl_text_muted));
        }

        ((TextView) v.findViewById(R.id.tvWhen)).setText(whenText(it));
        ((TextView) v.findViewById(R.id.tvDeposit)).setText(Extras.ksh(num(d, "depositKsh")));
        ((TextView) v.findViewById(R.id.tvBalance)).setText(
                cancelled ? "None due" : Extras.ksh(num(d, "balanceKsh")));

        String ref = d.getString("mpesaRef");
        String refText = ref == null ? "" : "M-Pesa ref. " + ref;
        if (cancelled) refText += (refText.isEmpty() ? "" : "  ·  ") + "Deposit non-refundable";
        TextView tvRef = v.findViewById(R.id.tvRef);
        tvRef.setText(refText);
        tvRef.setVisibility(refText.isEmpty() ? View.GONE : View.VISIBLE);

        View btnCancel = v.findViewById(R.id.btnCancel);
        if (it.upcoming) {
            btnCancel.setOnClickListener(x -> confirmCancel(it));
        } else {
            btnCancel.setVisibility(View.GONE);
        }

        if (!it.upcoming) v.setAlpha(0.75f);

        // Give the card proper margins when added to the list
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        v.setLayoutParams(lp);
        return v;
    }

    private String extrasLine(DocumentSnapshot d) {
        List<String> parts = new ArrayList<>();
        Object ids = d.get("serviceIds");
        if (ids instanceof List) {
            for (Object o : (List<?>) ids) {
                Extras.AddOn a = Extras.find(String.valueOf(o));
                if (a != null) {
                    parts.add(a.name.substring(0, 1).toLowerCase(Locale.ROOT) + a.name.substring(1));
                }
            }
        }
        StringBuilder sb = new StringBuilder();
        if (parts.isEmpty()) {
            sb.append("Just the cut");
        } else {
            sb.append("With ");
            for (int i = 0; i < parts.size(); i++) {
                if (i > 0) sb.append(i == parts.size() - 1 ? " and " : ", ");
                sb.append(parts.get(i));
            }
        }
        String drinkId = d.getString("drinkId");
        if (drinkId != null) {
            Extras.AddOn drink = Extras.find(drinkId);
            if (drink != null) sb.append("  ·  ").append(drink.name);
        }
        return sb.toString();
    }

    private String whenText(Item it) {
        String date = new SimpleDateFormat("EEE d MMM", Locale.ENGLISH).format(new Date(it.startMillis));
        return date + "  ·  " + timeLabel(num(it.doc, "startHour"))
                + " – " + timeLabel(num(it.doc, "endHour"));
    }

    private String timeLabel(int hour24) {
        int h = hour24 % 12 == 0 ? 12 : hour24 % 12;
        return h + ":00 " + (hour24 < 12 ? "AM" : "PM");
    }

    // ---------- Cancelling ----------

    private void confirmCancel(Item it) {
        final DocumentSnapshot d = it.doc;

        final Dialog dialog = new Dialog(this);
        final View v = getLayoutInflater().inflate(R.layout.dialog_cancel, null);
        dialog.setContentView(v);
        dialog.setCancelable(true);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.9f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        String name = d.getString("styleName");
        ((TextView) v.findViewById(R.id.tvDetails)).setText(
                whenText(it) + (name == null ? "" : "  ·  " + name));
        ((TextView) v.findViewById(R.id.tvMessage)).setText(
                "Your deposit of " + Extras.ksh(num(d, "depositKsh"))
                        + " is non-refundable. This time will be released for other guests.");

        final View btnKeep = v.findViewById(R.id.btnKeep);
        final View btnConfirm = v.findViewById(R.id.btnConfirmCancel);

        btnKeep.setOnClickListener(x -> dialog.dismiss());
        btnConfirm.setOnClickListener(x -> {
            btnKeep.setEnabled(false);
            btnConfirm.setEnabled(false);
            cancelBooking(d, dialog, btnKeep, btnConfirm);
        });

        dialog.show();
    }

    private void cancelBooking(DocumentSnapshot d, final Dialog dialog,
                               final View btnKeep, final View btnConfirm) {
        final DocumentReference bookingRef = d.getReference();
        final DocumentReference availRef =
                db.collection("availability").document(String.valueOf(d.getString("date")));

        // The hours this booking was holding
        final Set<Long> release = new HashSet<>();
        Object hrs = d.get("hours");
        if (hrs instanceof List) {
            for (Object o : (List<?>) hrs) {
                if (o instanceof Number) release.add(((Number) o).longValue());
            }
        }

        // One transaction: mark the booking cancelled and give its hours back
        db.runTransaction(tx -> {
            DocumentSnapshot b = tx.get(bookingRef);
            if (!"confirmed".equals(b.getString("status"))) {
                throw new IllegalStateException(NOT_ACTIVE);
            }
            DocumentSnapshot a = tx.get(availRef);

            List<Long> remaining = new ArrayList<>();
            Object h = a.get("hours");
            if (h instanceof List) {
                for (Object o : (List<?>) h) {
                    if (o instanceof Number) {
                        long hr = ((Number) o).longValue();
                        if (!release.contains(hr)) remaining.add(hr);
                    }
                }
            }

            Map<String, Object> avail = new HashMap<>();
            avail.put("hours", remaining);
            tx.set(availRef, avail);
            tx.update(bookingRef,
                    "status", "cancelled",
                    "cancelledAt", FieldValue.serverTimestamp());
            return null;
        }).addOnSuccessListener(x -> {
            dialog.dismiss();
            Toast.makeText(this, "Your booking has been cancelled.", Toast.LENGTH_SHORT).show();
            loadBookings();
        }).addOnFailureListener(e -> {
            btnKeep.setEnabled(true);
            btnConfirm.setEnabled(true);
            dialog.dismiss();
            Toast.makeText(this,
                    "We couldn't cancel that booking. Please try again.",
                    Toast.LENGTH_LONG).show();
            loadBookings();
        });
    }
}