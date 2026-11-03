package com.example.barberlinknew;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AuthActivity extends AppCompatActivity {

    // Accepts 0712345678, 712345678, 254712345678, +254712345678 (also 01xx numbers)
    private static final Pattern KE_PHONE = Pattern.compile("^(?:\\+?254|0)?([17]\\d{8})$");

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private boolean registerMode = false;

    private TextInputLayout tilName, tilPhone, tilEmail, tilPassword;
    private TextInputEditText etName, etPhone, etEmail, etPassword;
    private MaterialButton btnSubmit;
    private TextView tvForgot, tvSubtitle;
    private ProgressBar progress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_auth);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        tilName = findViewById(R.id.tilName);
        tilPhone = findViewById(R.id.tilPhone);
        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        etName = findViewById(R.id.etName);
        etPhone = findViewById(R.id.etPhone);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnSubmit = findViewById(R.id.btnSubmit);
        tvForgot = findViewById(R.id.tvForgot);
        tvSubtitle = findViewById(R.id.tvSubtitle);
        progress = findViewById(R.id.progress);

        MaterialButtonToggleGroup toggle = findViewById(R.id.toggleMode);
        toggle.check(R.id.btnModeSignIn);
        toggle.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) setRegisterMode(checkedId == R.id.btnModeRegister);
        });

        btnSubmit.setOnClickListener(v -> submit());
        tvForgot.setOnClickListener(v -> resetPassword());
        setRegisterMode(false);
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Already signed in? Skip the form and go straight to the right home.
        FirebaseUser user = auth.getCurrentUser();
        if (user != null) {
            setLoading(true);
            routeByRole(user.getUid());
        }
    }

    private void setRegisterMode(boolean on) {
        registerMode = on;
        tilName.setVisibility(on ? View.VISIBLE : View.GONE);
        tilPhone.setVisibility(on ? View.VISIBLE : View.GONE);
        tvForgot.setVisibility(on ? View.GONE : View.VISIBLE);
        btnSubmit.setText(on ? "CREATE ACCOUNT" : "SIGN IN");
        tvSubtitle.setText(on
                ? "Join BarberLink and book your next cut in seconds."
                : "Welcome back. Your chair is waiting.");
        clearErrors();
    }

    private void submit() {
        clearErrors();
        String email = text(etEmail);
        String password = text(etPassword);
        boolean ok = true;

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.setError("Enter a valid email");
            ok = false;
        }
        if (password.length() < 6) {
            tilPassword.setError("At least 6 characters");
            ok = false;
        }

        String name = null, phone = null;
        if (registerMode) {
            name = text(etName);
            if (name.length() < 2) {
                tilName.setError("Enter your name");
                ok = false;
            }
            phone = normalisePhone(text(etPhone));
            if (phone == null) {
                tilPhone.setError("Enter a valid Kenyan number, e.g. 0712 345 678");
                ok = false;
            }
        }
        if (!ok) return;

        setLoading(true);
        if (registerMode) register(name, phone, email, password);
        else signIn(email, password);
    }

    private void register(String name, String phone, String email, String password) {
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    String uid = result.getUser().getUid();
                    Map<String, Object> user = new HashMap<>();
                    user.put("name", name);
                    user.put("phone", phone);      // stored as 2547XXXXXXXX for M-Pesa
                    user.put("email", email);
                    user.put("role", "customer");  // admins are promoted in the console only
                    user.put("createdAt", FieldValue.serverTimestamp());

                    db.collection("users").document(uid).set(user)
                            .addOnSuccessListener(x -> openHome(false))
                            .addOnFailureListener(this::fail);
                })
                .addOnFailureListener(this::fail);
    }

    private void signIn(String email, String password) {
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> routeByRole(result.getUser().getUid()))
                .addOnFailureListener(this::fail);
    }

    private void routeByRole(String uid) {
        db.collection("users").document(uid).get()
                .addOnSuccessListener(doc -> openHome("admin".equals(doc.getString("role"))))
                .addOnFailureListener(this::fail);
    }

    private void openHome(boolean isAdmin) {
        Intent i = new Intent(this, isAdmin ? AdminDashboardActivity.class : CustomerHomeActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }

    private void resetPassword() {
        String email = text(etEmail);
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.setError("Type your email first");
            return;
        }
        auth.sendPasswordResetEmail(email).addOnCompleteListener(t ->
                toast(t.isSuccessful() ? "Reset link sent to " + email : "Couldn't send reset link"));
    }

    private void fail(Exception e) {
        setLoading(false);
        if (e instanceof FirebaseAuthUserCollisionException) {
            tilEmail.setError("An account with this email already exists");
        } else if (e instanceof FirebaseAuthInvalidCredentialsException
                || e instanceof FirebaseAuthInvalidUserException) {
            tilPassword.setError("Incorrect email or password");
        } else {
            toast("Something went wrong. Check your connection and try again.");
        }
    }

    private void setLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnSubmit.setEnabled(!loading);
        btnSubmit.setTextScaleX(loading ? 0f : 1f); // hides label while spinner shows
    }

    private void clearErrors() {
        tilName.setError(null);
        tilPhone.setError(null);
        tilEmail.setError(null);
        tilPassword.setError(null);
    }

    private static String normalisePhone(String raw) {
        String s = raw.replaceAll("[\\s-]", "");
        Matcher m = KE_PHONE.matcher(s);
        return m.matches() ? "254" + m.group(1) : null;
    }

    private static String text(TextInputEditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}