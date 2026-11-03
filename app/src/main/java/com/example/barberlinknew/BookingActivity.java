package com.example.barberlinknew;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public class BookingActivity extends AppCompatActivity {

    public static final String EXTRA_SERVICE_IDS = "service_ids";
    public static final String EXTRA_DRINK_ID = "drink_id";

    private static final String SLOT_TAKEN = "SLOT_TAKEN";

    // Opening hours: first appointment starts at 8 AM, the shop closes at 6 PM
    private static final int OPEN_HOUR = 8;
    private static final int CLOSE_HOUR = 18;
    private static final int DAYS_AHEAD = 14;

    private FirebaseFirestore db;
    private FirebaseUser user;
    private String customerName = "";
    private String customerPhone = null;

    private HaircutStyle style;
    private String[] serviceIds;
    private String drinkId;

    private int totalKsh;
    private int slotsNeeded;

    private final Calendar[] days = new Calendar[DAYS_AHEAD];
    private final View[] dateViews = new View[DAYS_AHEAD];
    private final Set<Integer> booked = new HashSet<>();
    private int selectedDay = 0;
    private int selectedHour = -1;

    private GridLayout glTimes;
    private TextView tvLoading, tvWhen, tvTotal, tvDeposit, tvBalance;
    private MaterialButton btnPay;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        user = FirebaseAuth.getInstance().getCurrentUser();
        String styleId = getIntent().getStringExtra(EnhanceActivity.EXTRA_STYLE_ID);
        for (HaircutStyle s : HaircutStyle.catalog()) {
            if (s.id.equals(styleId)) style = s;
        }
        if (style == null || user == null) {
            finish();
            return;
        }
        db = FirebaseFirestore.getInstance();

        serviceIds = getIntent().getStringArrayExtra(EXTRA_SERVICE_IDS);
        if (serviceIds == null) serviceIds = new String[0];
        drinkId = getIntent().getStringExtra(EXTRA_DRINK_ID);

        // Work out the total price and how many hour slots the visit needs
        int minutes = 60;
        totalKsh = style.priceKsh;
        for (String id : serviceIds) {
            Extras.AddOn a = Extras.find(id);
            if (a != null) {
                minutes += a.minutes;
                totalKsh += a.priceKsh;
            }
        }
        if (drinkId != null) {
            Extras.AddOn d = Extras.find(drinkId);
            if (d != null) totalKsh += d.priceKsh;
        }
        slotsNeeded = (minutes + 59) / 60;

        setContentView(R.layout.activity_booking);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        ((ImageView) findViewById(R.id.ivStyle)).setImageResource(style.imageRes);
        ((TextView) findViewById(R.id.tvStyleName)).setText(style.name);
        ((TextView) findViewById(R.id.tvExtras)).setText(extrasLine());

        TextView tvTimeHint = findViewById(R.id.tvTimeHint);
        tvTimeHint.setText(slotsNeeded == 1
                ? "Your visit needs 1 hour."
                : "Your visit needs " + slotsNeeded + " consecutive hours.");

        glTimes = findViewById(R.id.glTimes);
        tvLoading = findViewById(R.id.tvLoading);
        tvWhen = findViewById(R.id.tvWhen);
        tvTotal = findViewById(R.id.tvTotal);
        tvDeposit = findViewById(R.id.tvDeposit);
        tvBalance = findViewById(R.id.tvBalance);
        btnPay = findViewById(R.id.btnPay);

        btnPay.setOnClickListener(v -> onPay());

        // Load the customer's name and M-Pesa number for the payment prompt
        db.collection("users").document(user.getUid()).get()
                .addOnSuccessListener(doc -> {
                    String n = doc.getString("name");
                    if (n != null) customerName = n;
                    customerPhone = doc.getString("phone");
                });

        buildDates();
        selectDate(0);
    }

    // ---------- Summary text ----------

    private String extrasLine() {
        List<String> parts = new ArrayList<>();
        for (String id : serviceIds) {
            Extras.AddOn a = Extras.find(id);
            if (a != null) parts.add(a.name.substring(0, 1).toLowerCase(Locale.ROOT) + a.name.substring(1));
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
        if (drinkId != null) {
            Extras.AddOn d = Extras.find(drinkId);
            if (d != null) sb.append("  ·  ").append(d.name);
        }
        return sb.toString();
    }

    private String ritualsText() {
        StringBuilder sb = new StringBuilder();
        for (String id : serviceIds) {
            Extras.AddOn a = Extras.find(id);
            if (a == null) continue;
            if (sb.length() > 0) sb.append(" · ");
            sb.append(a.name);
        }
        return sb.toString();
    }

    private String loungeText() {
        if (drinkId == null) return "";
        Extras.AddOn d = Extras.find(drinkId);
        return d == null ? "" : d.name;
    }

    // ---------- Dates ----------

    private void buildDates() {
        LinearLayout llDates = findViewById(R.id.llDates);
        SimpleDateFormat dow = new SimpleDateFormat("EEE", Locale.ENGLISH);
        SimpleDateFormat day = new SimpleDateFormat("d", Locale.ENGLISH);
        SimpleDateFormat mon = new SimpleDateFormat("MMM", Locale.ENGLISH);

        for (int i = 0; i < DAYS_AHEAD; i++) {
            Calendar c = Calendar.getInstance();
            c.add(Calendar.DAY_OF_YEAR, i);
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
        for (int i = 0; i < DAYS_AHEAD; i++) {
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
        selectedHour = -1;
        booked.clear();
        styleDates();
        glTimes.removeAllViews();
        tvLoading.setText("Checking availability...");
        tvLoading.setVisibility(View.VISIBLE);
        updateBottom();

        final int requested = index;
        db.collection("availability").document(dayKey(index)).get()
                .addOnSuccessListener(doc -> {
                    if (requested != selectedDay) return; // a newer date was tapped meanwhile
                    Object hours = doc.get("hours");
                    if (hours instanceof List) {
                        for (Object o : (List<?>) hours) {
                            if (o instanceof Number) booked.add(((Number) o).intValue());
                        }
                    }
                    renderTimes();
                })
                .addOnFailureListener(e -> {
                    if (requested != selectedDay) return;
                    Toast.makeText(this,
                            "Couldn't check availability. Check your connection.",
                            Toast.LENGTH_SHORT).show();
                    renderTimes();
                });
    }

    // ---------- Times ----------

    private void renderTimes() {
        glTimes.removeAllViews();
        int nowHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        boolean isToday = selectedDay == 0;
        int availableCount = 0;

        // Only show start times that still leave room to finish before closing
        for (int h = OPEN_HOUR; h + slotsNeeded <= CLOSE_HOUR; h++) {
            boolean free = true;
            for (int k = 0; k < slotsNeeded; k++) {
                if (booked.contains(h + k)) free = false;
            }
            if (isToday && h <= nowHour) free = false; // already past
            if (free) availableCount++;
            glTimes.addView(timeChip(h, free));
        }

        if (availableCount == 0) {
            tvLoading.setText("No appointments remain on this day. Please choose another date.");
            tvLoading.setVisibility(View.VISIBLE);
        } else {
            tvLoading.setVisibility(View.GONE);
        }
    }

    private TextView timeChip(int hour, boolean free) {
        TextView t = new TextView(this);
        t.setText(timeLabel(hour));
        t.setGravity(Gravity.CENTER);
        t.setTextSize(13);

        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED),
                GridLayout.spec(GridLayout.UNDEFINED, 1f));
        lp.width = 0;
        lp.height = dp(46);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        t.setLayoutParams(lp);

        if (!free) {
            t.setBackgroundResource(R.drawable.bg_chip_disabled);
            t.setTextColor(Color.parseColor("#6E6B64"));
            t.setPaintFlags(t.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        } else if (hour == selectedHour) {
            t.setBackgroundResource(R.drawable.bg_chip_selected);
            t.setTextColor(ContextCompat.getColor(this, R.color.bl_black));
            t.setTypeface(Typeface.DEFAULT_BOLD);
        } else {
            t.setBackgroundResource(R.drawable.bg_chip_default);
            t.setTextColor(ContextCompat.getColor(this, R.color.bl_text));
            t.setOnClickListener(v -> {
                selectedHour = hour;
                renderTimes();
                updateBottom();
            });
        }
        return t;
    }

    private String timeLabel(int hour24) {
        int h = hour24 % 12 == 0 ? 12 : hour24 % 12;
        return h + ":00 " + (hour24 < 12 ? "AM" : "PM");
    }

    // ---------- Bottom bar ----------

    private void updateBottom() {
        int deposit = totalKsh / 2;
        tvTotal.setText(Extras.ksh(totalKsh));
        tvDeposit.setText(Extras.ksh(deposit));

        if (selectedHour < 0) {
            tvWhen.setText("Select a date and time");
            btnPay.setEnabled(false);
            btnPay.setText("SELECT A TIME");
            tvBalance.setText("");
        } else {
            String date = new SimpleDateFormat("EEE d MMM", Locale.ENGLISH)
                    .format(days[selectedDay].getTime());
            tvWhen.setText(date + "  ·  " + timeLabel(selectedHour)
                    + " – " + timeLabel(selectedHour + slotsNeeded));
            btnPay.setEnabled(true);
            btnPay.setText(("PAY " + Extras.ksh(deposit) + " WITH M-PESA").toUpperCase(Locale.ROOT));
            tvBalance.setText("The balance of " + Extras.ksh(totalKsh - deposit)
                    + " is settled at the lounge.");
        }
    }

    // ---------- M-Pesa prompt ----------

    private void onPay() {
        if (selectedHour < 0) return;
        final int deposit = totalKsh / 2;
        final String when = new SimpleDateFormat("EEE d MMM", Locale.ENGLISH)
                .format(days[selectedDay].getTime()) + ", " + timeLabel(selectedHour);

        final Dialog dialog = new Dialog(this);
        final View v = getLayoutInflater().inflate(R.layout.dialog_mpesa, null);
        dialog.setContentView(v);
        dialog.setCancelable(false);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.9f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }

        final EditText etPin = v.findViewById(R.id.etPin);
        final TextView tvError = v.findViewById(R.id.tvError);
        final View llButtons = v.findViewById(R.id.llButtons);
        final View llProcessing = v.findViewById(R.id.llProcessing);

        ((TextView) v.findViewById(R.id.tvMessage)).setText(
                "Pay " + Extras.ksh(deposit) + ".00 to BarberLink as the booking deposit for "
                        + when + ".\n\nFrom " + maskedPhone());

        v.findViewById(R.id.btnCancel).setOnClickListener(x -> dialog.dismiss());

        v.findViewById(R.id.btnSend).setOnClickListener(x -> {
            String pin = etPin.getText() == null ? "" : etPin.getText().toString();
            if (pin.length() != 4) { // any 4-digit PIN is accepted for now
                tvError.setVisibility(View.VISIBLE);
                return;
            }
            tvError.setVisibility(View.GONE);
            llButtons.setVisibility(View.GONE);
            llProcessing.setVisibility(View.VISIBLE);
            etPin.setEnabled(false);

            // A short pause for the payment, then save the booking
            new Handler(Looper.getMainLooper()).postDelayed(
                    () -> saveBooking(dialog, v, deposit), 2200);
        });

        dialog.show();
    }

    private String maskedPhone() {
        if (customerPhone != null && customerPhone.length() == 12) {
            String local = "0" + customerPhone.substring(3);
            return local.substring(0, 4) + " *** " + local.substring(7);
        }
        return "your M-Pesa number";
    }

    // A 10-character reference in the style of real M-Pesa codes, e.g. SKT4L9QXP2
    private String paymentRef() {
        String letters = "ABCDEFGHJKLMNPQRSTUVWXYZ";
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        Random r = new Random();
        StringBuilder sb = new StringBuilder();
        sb.append(letters.charAt(r.nextInt(letters.length())));
        for (int i = 0; i < 9; i++) sb.append(chars.charAt(r.nextInt(chars.length())));
        return sb.toString();
    }

    // ---------- Saving the booking ----------

    private void saveBooking(final Dialog dialog, final View dialogView, final int deposit) {
        final int start = selectedHour;
        final String dateKey = dayKey(selectedDay);
        final String ref = paymentRef();

        final List<Integer> hours = new ArrayList<>();
        for (int k = 0; k < slotsNeeded; k++) hours.add(start + k);

        final DocumentReference availRef = db.collection("availability").document(dateKey);
        final DocumentReference bookingRef = db.collection("bookings").document();

        final Map<String, Object> booking = new HashMap<>();
        booking.put("userId", user.getUid());
        booking.put("customerName", customerName);
        booking.put("phone", customerPhone);
        booking.put("styleId", style.id);
        booking.put("styleName", style.name);
        booking.put("serviceIds", Arrays.asList(serviceIds));
        booking.put("drinkId", drinkId);
        booking.put("date", dateKey);
        booking.put("startHour", start);
        booking.put("endHour", start + slotsNeeded);
        booking.put("hours", hours);
        booking.put("totalKsh", totalKsh);
        booking.put("depositKsh", deposit);
        booking.put("balanceKsh", totalKsh - deposit);
        booking.put("depositStatus", "paid");
        booking.put("status", "confirmed");
        booking.put("mpesaRef", ref);
        booking.put("createdAt", FieldValue.serverTimestamp());

        // One transaction: check the hours are still free, then reserve them and save the booking
        db.runTransaction(tx -> {
            DocumentSnapshot snap = tx.get(availRef);
            List<Long> existing = new ArrayList<>();
            Object h = snap.get("hours");
            if (h instanceof List) {
                for (Object o : (List<?>) h) {
                    if (o instanceof Number) existing.add(((Number) o).longValue());
                }
            }
            for (int hr : hours) {
                if (existing.contains((long) hr)) throw new IllegalStateException(SLOT_TAKEN);
            }
            List<Long> merged = new ArrayList<>(existing);
            for (int hr : hours) merged.add((long) hr);

            Map<String, Object> avail = new HashMap<>();
            avail.put("hours", merged);
            tx.set(availRef, avail);
            tx.set(bookingRef, booking);
            return null;
        }).addOnSuccessListener(x -> {
            dialog.dismiss();
            openConfirmation(deposit, ref);
        }).addOnFailureListener(e -> {
            if (isSlotTaken(e)) {
                dialog.dismiss();
                Toast.makeText(this,
                        "That time was just taken. Please choose another.",
                        Toast.LENGTH_LONG).show();
                selectDate(selectedDay); // refresh the times
            } else {
                dialogView.findViewById(R.id.llProcessing).setVisibility(View.GONE);
                dialogView.findViewById(R.id.llButtons).setVisibility(View.VISIBLE);
                dialogView.findViewById(R.id.etPin).setEnabled(true);
                Toast.makeText(this,
                        "We couldn't save your booking. Please try again.",
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private boolean isSlotTaken(Throwable t) {
        while (t != null) {
            if (t.getMessage() != null && t.getMessage().contains(SLOT_TAKEN)) return true;
            t = t.getCause();
        }
        return false;
    }

    private void openConfirmation(int deposit, String ref) {
        Intent i = new Intent(this, ConfirmationActivity.class);
        i.putExtra(ConfirmationActivity.EXTRA_DATE,
                new SimpleDateFormat("EEEE, d MMMM", Locale.ENGLISH)
                        .format(days[selectedDay].getTime()));
        i.putExtra(ConfirmationActivity.EXTRA_TIME,
                timeLabel(selectedHour) + " – " + timeLabel(selectedHour + slotsNeeded));
        i.putExtra(ConfirmationActivity.EXTRA_STYLE, style.name);
        i.putExtra(ConfirmationActivity.EXTRA_RITUALS, ritualsText());
        i.putExtra(ConfirmationActivity.EXTRA_LOUNGE, loungeText());
        i.putExtra(ConfirmationActivity.EXTRA_DEPOSIT, deposit);
        i.putExtra(ConfirmationActivity.EXTRA_BALANCE, totalKsh - deposit);
        i.putExtra(ConfirmationActivity.EXTRA_REF, ref);
        startActivity(i);
        finish();
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}