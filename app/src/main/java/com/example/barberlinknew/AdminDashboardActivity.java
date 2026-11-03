package com.example.barberlinknew;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class AdminDashboardActivity extends AppCompatActivity {

    private static final int DAYS_WINDOW = 14; // 7 days back, today, 6 days ahead
    private static final int TODAY_INDEX = 7;

    private FirebaseFirestore db;

    private final Calendar[] days = new Calendar[DAYS_WINDOW];
    private final View[] dateViews = new View[DAYS_WINDOW];
    private int selectedDay = TODAY_INDEX;

    private LinearLayout llBookings;
    private TextView tvTitle, tvCount, tvDeposits, tvStatusLine, tvFootnote;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dashboard);

        db = FirebaseFirestore.getInstance();

        tvTitle = findViewById(R.id.tvTitle);
        tvCount = findViewById(R.id.tvCount);
        tvDeposits = findViewById(R.id.tvDeposits);
        tvStatusLine = findViewById(R.id.tvStatusLine);
        tvFootnote = findViewById(R.id.tvFootnote);
        llBookings = findViewById(R.id.llBookings);

        findViewById(R.id.tvSignOut).setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Intent i = new Intent(this, AuthActivity.class);
            i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            finish();
        });

        buildDates();
        selectDate(TODAY_INDEX);
    }

    // ---------- Dates ----------

    private void buildDates() {
        LinearLayout llDates = findViewById(R.id.llDates);
        SimpleDateFormat dow = new SimpleDateFormat("EEE", Locale.ENGLISH);
        SimpleDateFormat day = new SimpleDateFormat("d", Locale.ENGLISH);
        SimpleDateFormat mon = new SimpleDateFormat("MMM", Locale.ENGLISH);

        for (int i = 0; i < DAYS_WINDOW; i++) {
            Calendar c = Calendar.getInstance();
            c.add(Calendar.DAY_OF_YEAR, i - TODAY_INDEX);
            days[i] = c;

            View v = getLayoutInflater().inflate(R.layout.item_date, llDates, false);
            ((TextView) v.findViewById(R.id.tvDow)).setText(dow.format(c.getTime()));
            ((TextView) v.findViewById(R.id.tvDay)).setText(day.format(c.getTime()));
            ((TextView) v.findViewById(R.id.tvMon)).setText(mon.format(c.getTime()));
            final int index = i;
            v.setOnClickListener(x -> selectDate(index));
            llDates.addView(v);
            dateViews[i] = v;
        }
    }

    private void styleDates() {
        int black = ContextCompat.getColor(this, R.color.bl_black);
        int muted = ContextCompat.getColor(this, R.color.bl_text_muted);
        int text = ContextCompat.getColor(this, R.color.bl_text);
        for (int i = 0; i < DAYS_WINDOW; i++) {
            boolean sel = i == selectedDay;
            View v = dateViews[i];
            v.setBackgroundResource(sel ? R.drawable.bg_chip_selected : R.drawable.bg_chip_default);
            ((TextView) v.findViewById(R.id.tvDow)).setTextColor(sel ? black : muted);
            ((TextView) v.findViewById(R.id.tvDay)).setTextColor(sel ? black : text);
            ((TextView) v.findViewById(R.id.tvMon)).setTextColor(sel ? black : muted);
        }
    }

    private String dayKey(int index) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(days[index].getTime());
    }

    private void selectDate(int index) {
        selectedDay = index;
        styleDates();

        tvTitle.setText(index == TODAY_INDEX ? "Today's appointments"
                : new SimpleDateFormat("EEEE, d MMMM", Locale.ENGLISH).format(days[index].getTime()));

        tvStatusLine.setText("Loading schedule...");
        tvStatusLine.setVisibility(View.VISIBLE);
        llBookings.removeAllViews();
        tvFootnote.setVisibility(View.GONE);

        final int requested = index;
        db.collection("bookings")
                .whereEqualTo("date", dayKey(index))
                .orderBy("startHour")
                .get()
                .addOnSuccessListener(snap -> {
                    if (requested != selectedDay) return; // a newer date was tapped meanwhile
                    render(snap.getDocuments());
                })
                .addOnFailureListener(e -> {
                    if (requested != selectedDay) return;
                    tvStatusLine.setText("Couldn't load the schedule. Check your connection.");
                    tvStatusLine.setVisibility(View.VISIBLE);
                });
    }

    // ---------- Rendering the day ----------

    private void render(List<DocumentSnapshot> docs) {
        llBookings.removeAllViews();

        int activeCount = 0;
        int depositTotal = 0;
        for (DocumentSnapshot d : docs) {
            if (!"cancelled".equals(d.getString("status"))) {
                activeCount++;
                depositTotal += num(d, "depositKsh");
            }
        }
        tvCount.setText(String.valueOf(activeCount));
        tvDeposits.setText(Extras.ksh(depositTotal));

        if (docs.isEmpty()) {
            tvStatusLine.setText("No appointments on this day.");
            tvStatusLine.setVisibility(View.VISIBLE);
            return;
        }
        tvStatusLine.setVisibility(View.GONE);
        tvFootnote.setVisibility(View.VISIBLE);

        for (DocumentSnapshot d : docs) {
            llBookings.addView(bookingRow(d));
        }
    }

    private View bookingRow(DocumentSnapshot d) {
        View v = getLayoutInflater().inflate(R.layout.item_admin_booking, llBookings, false);

        int start = num(d, "startHour");
        int end = num(d, "endHour");
        ((TextView) v.findViewById(R.id.tvStart)).setText(timeLabel(start));
        ((TextView) v.findViewById(R.id.tvEnd)).setText("to " + timeLabel(end));

        String name = d.getString("customerName");
        ((TextView) v.findViewById(R.id.tvName)).setText(name == null || name.isEmpty() ? "Guest" : name);

        String styleName = d.getString("styleName");
        ((TextView) v.findViewById(R.id.tvStyle)).setText(styleName == null ? "" : styleName);
        ((TextView) v.findViewById(R.id.tvExtras)).setText(extrasLine(d));

        int deposit = num(d, "depositKsh");
        int balance = num(d, "balanceKsh");
        ((TextView) v.findViewById(R.id.tvMoney)).setText(
                "Deposit " + Extras.ksh(deposit) + "  ·  Balance " + Extras.ksh(balance));

        String phone = d.getString("phone");
        TextView tvPhone = v.findViewById(R.id.tvPhone);
        if (phone != null && phone.length() == 12) {
            tvPhone.setText("0" + phone.substring(3));
            tvPhone.setVisibility(View.VISIBLE);
        } else {
            tvPhone.setVisibility(View.GONE);
        }

        String status = d.getString("status");
        TextView tvStatus = v.findViewById(R.id.tvStatus);
        boolean cancelled = "cancelled".equals(status);
        boolean completed = "completed".equals(status);
        if (cancelled) {
            tvStatus.setText("Cancelled");
            tvStatus.setTextColor(ContextCompat.getColor(this, R.color.bl_error));
            v.setAlpha(0.55f);
        } else if (completed) {
            tvStatus.setText("Completed");
            tvStatus.setTextColor(ContextCompat.getColor(this, R.color.bl_text_muted));
            v.setAlpha(0.75f);
        } else {
            tvStatus.setText("Confirmed");
            tvStatus.setTextColor(ContextCompat.getColor(this, R.color.bl_gold));
            v.setOnClickListener(x -> showActions(d));
        }

        return v;
    }

    private String extrasLine(DocumentSnapshot d) {
        List<String> parts = new ArrayList<>();
        Object ids = d.get("serviceIds");
        if (ids instanceof List) {
            for (Object o : (List<?>) ids) {
                Extras.AddOn a = Extras.find(String.valueOf(o));
                if (a != null) parts.add(a.name);
            }
        }
        String drinkId = d.getString("drinkId");
        if (drinkId != null) {
            Extras.AddOn drink = Extras.find(drinkId);
            if (drink != null) parts.add(drink.name);
        }
        if (parts.isEmpty()) return "Just the cut, no extras";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append("  ·  ");
            sb.append(parts.get(i));
        }
        return sb.toString();
    }

    private int num(DocumentSnapshot d, String field) {
        Long v = d.getLong(field);
        return v == null ? 0 : v.intValue();
    }

    private String timeLabel(int hour24) {
        int h = hour24 % 12 == 0 ? 12 : hour24 % 12;
        return h + ":00 " + (hour24 < 12 ? "AM" : "PM");
    }

    // ---------- Actions: complete or cancel ----------

    private void showActions(DocumentSnapshot d) {
        final Dialog dialog = new Dialog(this);
        final View v = getLayoutInflater().inflate(R.layout.dialog_admin_actions, null);
        dialog.setContentView(v);
        dialog.setCancelable(true);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.9f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        String name = d.getString("customerName");
        String styleName = d.getString("styleName");
        ((TextView) v.findViewById(R.id.tvTitle)).setText(name == null ? "This booking" : name);
        ((TextView) v.findViewById(R.id.tvDetails)).setText(
                timeLabel(num(d, "startHour")) + " – " + timeLabel(num(d, "endHour"))
                        + (styleName == null ? "" : "  ·  " + styleName));
        ((TextView) v.findViewById(R.id.tvMessage)).setText(
                "Mark this visit as complete once the customer has been served, "
                        + "or cancel the booking and release this time.");

        v.findViewById(R.id.tvClose).setOnClickListener(x -> dialog.dismiss());

        v.findViewById(R.id.btnComplete).setOnClickListener(x -> {
            d.getReference().update("status", "completed",
                            "completedAt", FieldValue.serverTimestamp())
                    .addOnSuccessListener(y -> {
                        dialog.dismiss();
                        Toast.makeText(this, "Marked as complete.", Toast.LENGTH_SHORT).show();
                        selectDate(selectedDay);
                    })
                    .addOnFailureListener(e -> Toast.makeText(this,
                            "Couldn't update this booking. Please try again.",
                            Toast.LENGTH_SHORT).show());
        });

        v.findViewById(R.id.btnCancel).setOnClickListener(x -> {
            v.findViewById(R.id.btnComplete).setEnabled(false);
            v.findViewById(R.id.btnCancel).setEnabled(false);
            cancelBooking(d, dialog);
        });

        dialog.show();
    }

    private void cancelBooking(DocumentSnapshot d, final Dialog dialog) {
        final DocumentReference bookingRef = d.getReference();
        final DocumentReference availRef =
                db.collection("availability").document(String.valueOf(d.getString("date")));

        final Set<Long> release = new HashSet<>();
        Object hrs = d.get("hours");
        if (hrs instanceof List) {
            for (Object o : (List<?>) hrs) {
                if (o instanceof Number) release.add(((Number) o).longValue());
            }
        }

        // One transaction: mark the booking cancelled (refund due, since the shop is cancelling)
        // and give its hours back
        db.runTransaction(tx -> {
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
                    "cancelledAt", FieldValue.serverTimestamp(),
                    "cancelledBy", "admin",
                    "refundDue", true);
            return null;
        }).addOnSuccessListener(x -> {
            dialog.dismiss();
            Toast.makeText(this, "Booking cancelled. Deposit marked as refund due.",
                    Toast.LENGTH_LONG).show();
            selectDate(selectedDay);
        }).addOnFailureListener(e -> {
            dialog.dismiss();
            Toast.makeText(this, "Couldn't cancel this booking. Please try again.",
                    Toast.LENGTH_LONG).show();
        });
    }
}