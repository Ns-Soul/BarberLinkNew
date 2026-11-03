package com.example.barberlinknew;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

public class ConfirmationActivity extends AppCompatActivity {

    public static final String EXTRA_DATE = "date";
    public static final String EXTRA_TIME = "time";
    public static final String EXTRA_STYLE = "style";
    public static final String EXTRA_RITUALS = "rituals";
    public static final String EXTRA_LOUNGE = "lounge";
    public static final String EXTRA_DEPOSIT = "deposit";
    public static final String EXTRA_BALANCE = "balance";
    public static final String EXTRA_REF = "ref";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_confirmation);

        Intent in = getIntent();

        ((TextView) findViewById(R.id.tvDate)).setText(in.getStringExtra(EXTRA_DATE));
        ((TextView) findViewById(R.id.tvTime)).setText(in.getStringExtra(EXTRA_TIME));
        ((TextView) findViewById(R.id.tvStyle)).setText(in.getStringExtra(EXTRA_STYLE));
        ((TextView) findViewById(R.id.tvDepositPaid))
                .setText(Extras.ksh(in.getIntExtra(EXTRA_DEPOSIT, 0)));
        ((TextView) findViewById(R.id.tvBalance))
                .setText(Extras.ksh(in.getIntExtra(EXTRA_BALANCE, 0)));
        ((TextView) findViewById(R.id.tvRef))
                .setText("M-Pesa ref. " + in.getStringExtra(EXTRA_REF));

        // Only show the rows for things the customer actually chose
        String rituals = in.getStringExtra(EXTRA_RITUALS);
        if (rituals == null || rituals.isEmpty()) {
            findViewById(R.id.dividerRituals).setVisibility(View.GONE);
            findViewById(R.id.rowRituals).setVisibility(View.GONE);
        } else {
            ((TextView) findViewById(R.id.tvRituals)).setText(rituals);
        }

        String lounge = in.getStringExtra(EXTRA_LOUNGE);
        if (lounge == null || lounge.isEmpty()) {
            findViewById(R.id.dividerLounge).setVisibility(View.GONE);
            findViewById(R.id.rowLounge).setVisibility(View.GONE);
        } else {
            ((TextView) findViewById(R.id.tvLounge)).setText(lounge);
        }

        MaterialButton btnDone = findViewById(R.id.btnDone);
        btnDone.setText("VIEW MY BOOKINGS");
        btnDone.setOnClickListener(v -> openMyBookings());

        // The back button returns to the collection, not the payment screen
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                goHome();
            }
        });
    }

    private Intent homeIntent() {
        Intent i = new Intent(this, CustomerHomeActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return i;
    }

    private void goHome() {
        startActivity(homeIntent());
        finish();
    }

    // Opens My bookings with the collection underneath it
    private void openMyBookings() {
        Intent bookings = new Intent(this, MyBookingsActivity.class);
        startActivities(new Intent[]{homeIntent(), bookings});
        finish();
    }
}