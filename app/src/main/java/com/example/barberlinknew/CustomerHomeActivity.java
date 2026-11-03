package com.example.barberlinknew;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Calendar;
import java.util.List;

public class CustomerHomeActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) { // not signed in, go back to the sign-in screen
            goToAuth();
            return;
        }

        setContentView(R.layout.activity_customer_home);

        TextView tvGreeting = findViewById(R.id.tvGreeting);
        TextView tvSignOut = findViewById(R.id.tvSignOut);
        TextView tvMyBookings = findViewById(R.id.tvMyBookings);
        RecyclerView rvStyles = findViewById(R.id.rvStyles);

        final String greeting = timeGreeting();
        tvGreeting.setText(greeting);

        // Add the first name once the profile loads
        FirebaseFirestore.getInstance().collection("users").document(user.getUid()).get()
                .addOnSuccessListener(doc -> {
                    String name = doc.getString("name");
                    if (name != null && !name.trim().isEmpty()) {
                        String first = name.trim().split("\\s+")[0];
                        tvGreeting.setText(greeting + ", " + first);
                    }
                });

        tvMyBookings.setOnClickListener(v ->
                startActivity(new Intent(this, MyBookingsActivity.class)));

        tvSignOut.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            goToAuth();
        });

        List<HaircutStyle> styles = HaircutStyle.catalog();
        rvStyles.setLayoutManager(new GridLayoutManager(this, 2));
        rvStyles.setAdapter(new StyleAdapter(styles, this::onStyleChosen));
    }

    private String timeGreeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour < 12) return "Good morning";
        if (hour < 17) return "Good afternoon";
        return "Good evening";
    }

    // Opens the Enhance your visit page for the chosen cut
    private void onStyleChosen(HaircutStyle style) {
        Intent i = new Intent(this, EnhanceActivity.class);
        i.putExtra(EnhanceActivity.EXTRA_STYLE_ID, style.id);
        startActivity(i);
    }

    private void goToAuth() {
        Intent i = new Intent(this, AuthActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }
}