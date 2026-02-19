package com.dipappdevlopment.myaccount.fragment;

import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.dipappdevlopment.myaccount.R;
import com.dipappdevlopment.myaccount.activity.LogIn;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import de.hdodenhof.circleimageview.CircleImageView;

public class Profile extends Fragment {

    // UI Components
    private CircleImageView profileImage;
    private TextView userName, userEmail;
    private AppCompatButton btnEditProfile, logoutButton;

    // Quick Info Views
    private TextView tvTotalTrans, tvTotalIncome, tvTotalExpense;

    // Settings Buttons (LinearLayouts)
    private LinearLayout btnAppLock, btnForgotPin, btnCurrency, btnNotification, btnShare, btnPrivacy, btnRateUs, btnDeleteAccount;
    private SwitchCompat switchBiometric, switchDarkMode;

    // Firebase & Storage
    private FirebaseAuth firebaseAuth;
    private FirebaseFirestore firestore;
    private FirebaseUser currentUser;
    private SharedPreferences sharedPreferences;

    // Constants
    private static final String PREF_NAME = "UserPrefs";
    private static final String KEY_PIN = "APP_PIN";
    private static final String KEY_BIOMETRIC = "BIOMETRIC_ENABLED";
    private static final String KEY_DARK_MODE = "DARK_MODE";
    private static final String KEY_CURRENCY = "CURRENCY_SYMBOL";

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View sView = inflater.inflate(R.layout.fragment_profile, container, false);

        // --- 1. Init Firebase ---
        firebaseAuth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        currentUser = firebaseAuth.getCurrentUser();
        if (getActivity() != null) {
            sharedPreferences = getActivity().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        }

        // --- 2. Init Views ---
        initViews(sView);

        // --- 3. Load Data ---
        if (currentUser != null) {
            loadUserProfile();
            calculateQuickInfo(); // লাইভ ক্যালকুলেশন
        }

        // --- 4. Load Switch States ---
        if (sharedPreferences != null) {
            switchBiometric.setChecked(sharedPreferences.getBoolean(KEY_BIOMETRIC, false));
            switchDarkMode.setChecked(sharedPreferences.getBoolean(KEY_DARK_MODE, false));
        }

        // --- 5. Click Listeners ---
        setupClickListeners();

        return sView;
    }

    private void initViews(View view) {
        // Header
        profileImage = view.findViewById(R.id.profileImage);
        userName = view.findViewById(R.id.userName);
        userEmail = view.findViewById(R.id.userEmail);
        btnEditProfile = view.findViewById(R.id.btnEditProfile);

        // Quick Info IDs (XML এ এই ID গুলো থাকতে হবে)
        tvTotalTrans = view.findViewById(R.id.tvTotalTrans);
        tvTotalIncome = view.findViewById(R.id.tvIncomeVal);
        tvTotalExpense = view.findViewById(R.id.tvExpenseVal);

        // Security Section
        btnAppLock = view.findViewById(R.id.btnAppLock);
        switchBiometric = view.findViewById(R.id.switchBiometric);
        btnForgotPin = view.findViewById(R.id.btnForgotPin);

        // Preferences Section
        switchDarkMode = view.findViewById(R.id.switchDarkMode);
        btnCurrency = view.findViewById(R.id.btnCurrency);
        btnNotification = view.findViewById(R.id.btnNotification);

        // Support Section
        btnPrivacy = view.findViewById(R.id.btnPrivacy);
        btnRateUs = view.findViewById(R.id.btnRateUs);

        // Danger & Logout
        btnDeleteAccount = view.findViewById(R.id.btnDeleteAccount);
        logoutButton = view.findViewById(R.id.logoutButton);
    }

    private void setupClickListeners() {
        // Edit Profile Placeholder
        btnEditProfile.setOnClickListener(v -> Toast.makeText(getContext(), "Edit Profile Coming Soon!", Toast.LENGTH_SHORT).show());

        // 1. Security PIN
        btnAppLock.setOnClickListener(v -> showSetPinDialog());

        // 2. Biometric Switch
        switchBiometric.setOnCheckedChangeListener((buttonView, isChecked) -> {
            sharedPreferences.edit().putBoolean(KEY_BIOMETRIC, isChecked).apply();
            String status = isChecked ? "Enabled" : "Disabled";
            Toast.makeText(getContext(), "Biometric Lock " + status, Toast.LENGTH_SHORT).show();
        });

        // 3. Forgot PIN
        btnForgotPin.setOnClickListener(v -> showForgotPinDialog());

        // 4. Dark Mode
        switchDarkMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            sharedPreferences.edit().putBoolean(KEY_DARK_MODE, isChecked).apply();
            if (isChecked) AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
            else AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        });

        // 5. Currency Change
        btnCurrency.setOnClickListener(v -> showCurrencyDialog());

        // 6. Notification Settings
        btnNotification.setOnClickListener(v -> {
            Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().getPackageName());
            startActivity(intent);
        });

        // 7. Privacy Policy
        btnPrivacy.setOnClickListener(v -> openPrivacyPolicy());

        // 8. Rate Us
        btnRateUs.setOnClickListener(v -> rateApp());

        // 9. Delete Account
        btnDeleteAccount.setOnClickListener(v -> showDeleteConfirmationDialog());

        // 10. Logout
        logoutButton.setOnClickListener(view -> performLogout());
    }

    // ================== DATA LOADING ==================

    private void loadUserProfile() {
        firestore.collection("Users").document(currentUser.getUid()).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        String name = documentSnapshot.getString("name");
                        String email = documentSnapshot.getString("email");
                        String photoUrl = documentSnapshot.getString("profilePic");

                        if (name != null) userName.setText(name);
                        if (email != null) userEmail.setText(email);

                        if (photoUrl != null && !photoUrl.isEmpty() && getContext() != null) {
                            Glide.with(getContext()).load(photoUrl).placeholder(R.drawable.ic_launcher_background).into(profileImage);
                        }
                    }
                });
    }

    private void calculateQuickInfo() {
        // সব বইয়ের টোটাল হিসাব করে Quick Info তে দেখানো
        firestore.collection("Users").document(currentUser.getUid()).collection("Books")
                .get().addOnSuccessListener(queryDocumentSnapshots -> {
                    double totalIn = 0;
                    double totalOut = 0;
                    int transCount = queryDocumentSnapshots.size(); // বইয়ের সংখ্যা দেখাচ্ছি (Transaction গুনতে হলে আরও ডিপ ক্যোয়ারি লাগবে)

                    for (DocumentSnapshot doc : queryDocumentSnapshots) {
                        Double in = doc.getDouble("totalIn");
                        Double out = doc.getDouble("totalOut");
                        if(in != null) totalIn += in;
                        if(out != null) totalOut += out;
                    }

                    String currency = sharedPreferences.getString(KEY_CURRENCY, "৳");

                    if(tvTotalIncome != null) tvTotalIncome.setText(currency + " " + String.format("%.0f", totalIn));
                    if(tvTotalExpense != null) tvTotalExpense.setText(currency + " " + String.format("%.0f", totalOut));
                    if(tvTotalTrans != null) tvTotalTrans.setText(String.valueOf(transCount));
                });
    }

    // ================== DIALOGS ==================

    private void showSetPinDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle("Set PIN");
        final EditText input = new EditText(getContext());
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setGravity(Gravity.CENTER);
        input.setMaxEms(4);
        builder.setView(input);

        builder.setPositiveButton("Save", (dialog, which) -> {
            String pin = input.getText().toString().trim();
            if (pin.length() == 4) {
                sharedPreferences.edit().putString(KEY_PIN, pin).apply();
                Toast.makeText(getContext(), "PIN Saved!", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(getContext(), "Must be 4 digits", Toast.LENGTH_SHORT).show();
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showForgotPinDialog() {
        new AlertDialog.Builder(getContext())
                .setTitle("Reset PIN")
                .setMessage("To reset PIN, you must Logout. Proceed?")
                .setPositiveButton("Yes, Logout", (dialog, which) -> {
                    sharedPreferences.edit().remove(KEY_PIN).apply();
                    performLogout();
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void showCurrencyDialog() {
        String[] currencies = {"Taka (৳)", "Dollar ($)", "Rupee (₹)", "Euro (€)"};
        new AlertDialog.Builder(getContext())
                .setTitle("Select Currency")
                .setItems(currencies, (dialog, which) -> {
                    String symbol = "৳";
                    switch (which) {
                        case 1: symbol = "$"; break;
                        case 2: symbol = "₹"; break;
                        case 3: symbol = "€"; break;
                    }
                    sharedPreferences.edit().putString(KEY_CURRENCY, symbol).apply();
                    Toast.makeText(getContext(), "Currency set to " + symbol, Toast.LENGTH_SHORT).show();
                    calculateQuickInfo(); // রিফ্রেশ UI
                }).show();
    }

    private void showDeleteConfirmationDialog() {
        new AlertDialog.Builder(getContext())
                .setTitle("Delete Account?")
                .setMessage("Are you sure? This will permanently delete ALL data.\n\nThis action cannot be undone.")
                .setPositiveButton("Delete", (dialog, which) -> deleteUserAccount())
                .setNegativeButton("Cancel", null)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .show();
    }

    private void deleteUserAccount() {
        if (currentUser == null) return;
        ProgressDialog pd = new ProgressDialog(getContext());
        pd.setMessage("Deleting Account...");
        pd.show();

        firestore.collection("Users").document(currentUser.getUid()).delete()
                .addOnSuccessListener(aVoid -> currentUser.delete().addOnSuccessListener(aVoid1 -> {
                    pd.dismiss();
                    sharedPreferences.edit().clear().apply();
                    performLogout();
                    Toast.makeText(getContext(), "Account Deleted", Toast.LENGTH_SHORT).show();
                }).addOnFailureListener(e -> {
                    pd.dismiss();
                    Toast.makeText(getContext(), "Please re-login to delete account.", Toast.LENGTH_LONG).show();
                })).addOnFailureListener(e -> pd.dismiss());
    }

    // ================== HELPER METHODS ==================

    private void performLogout() {
        firebaseAuth.signOut();
        Intent intent = new Intent(getContext(), LogIn.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        if(getActivity() != null) getActivity().finish();
    }

    private void rateApp() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + requireContext().getPackageName())));
        } catch (Exception e) {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=" + requireContext().getPackageName())));
        }
    }

    private void openPrivacyPolicy() {
        // এখানে আপনার পলিসি লিংক দিবেন
        String url = "https://www.google.com";
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setData(Uri.parse(url));
        startActivity(i);
    }



}