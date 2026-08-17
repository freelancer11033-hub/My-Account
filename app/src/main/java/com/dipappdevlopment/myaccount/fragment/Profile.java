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
import java.util.List;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;

// Google Billing Imports
import com.android.billingclient.api.AcknowledgePurchaseParams;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.PendingPurchasesParams;
import com.android.billingclient.api.ProductDetails;
import com.android.billingclient.api.ProductDetailsResponseListener;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.PurchasesUpdatedListener;
import com.android.billingclient.api.QueryProductDetailsParams;

import com.bumptech.glide.Glide;
import com.dipappdevlopment.myaccount.R;
import com.dipappdevlopment.myaccount.activity.LogIn;
import com.dipappdevlopment.myaccount.activity.MainActivity;
import com.google.android.material.card.MaterialCardView;
import com.google.common.collect.ImmutableList;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.List; // এই লাইনটি জরুরি

import de.hdodenhof.circleimageview.CircleImageView;

public class Profile extends Fragment {

    // UI Components
    private CircleImageView profileImage;
    private TextView userName, userEmail;
    private AppCompatButton btnEditProfile, logoutButton;
    private MaterialCardView btnGoPremium;

    // Quick Info
    private TextView tvTotalTrans, tvTotalIncome, tvTotalExpense;

    // Settings Buttons
    private LinearLayout btnAppLock, btnForgotPin, btnCurrency, btnNotification, btnShare, btnPrivacy, btnRateUs, btnDeleteAccount;
    private SwitchCompat switchBiometric, switchDarkMode;

    // Firebase
    private FirebaseAuth firebaseAuth;
    private FirebaseFirestore firestore;
    private FirebaseUser currentUser;
    private SharedPreferences sharedPreferences;

    // Billing Variables
    private BillingClient billingClient;
    private ProductDetails productDetails;
    private static final String PRODUCT_ID = "premium_lifetime"; // প্লে কনসোলের প্রোডাক্ট আইডির সাথে মিল থাকতে হবে

    // Constants
    private static final String PREF_NAME = "UserPrefs";
    private static final String KEY_PIN = "APP_PIN";
    private static final String KEY_BIOMETRIC = "BIOMETRIC_ENABLED";
    private static final String KEY_DARK_MODE = "DARK_MODE";
    private static final String KEY_CURRENCY = "CURRENCY_SYMBOL";

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View sView = inflater.inflate(R.layout.fragment_profile, container, false);

        firebaseAuth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        currentUser = firebaseAuth.getCurrentUser();
        if (getActivity() != null) {
            sharedPreferences = getActivity().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        }

        // 1. Google Billing চালু করা
        initBillingClient();

        initViews(sView);

        if (currentUser != null) {
            loadUserProfile();
            calculateQuickInfo();
        }

        if (sharedPreferences != null) {
            switchBiometric.setChecked(sharedPreferences.getBoolean(KEY_BIOMETRIC, false));
            switchDarkMode.setChecked(sharedPreferences.getBoolean(KEY_DARK_MODE, false));
        }

        setupClickListeners();

        return sView;
    }

    // ================== GOOGLE PLAY BILLING LOGIC ==================

    private void initBillingClient() {
        PendingPurchasesParams pendingPurchasesParams = PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build();

        billingClient = BillingClient.newBuilder(requireContext())
                .setListener(purchasesUpdatedListener)
                .enablePendingPurchases(pendingPurchasesParams)
                .build();

        connectGooglePlayBilling();
    }

    private void connectGooglePlayBilling() {
        billingClient.startConnection(new BillingClientStateListener() {
            @Override
            public void onBillingSetupFinished(@NonNull BillingResult billingResult) {
                if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                    queryProductDetails();
                }
            }
            @Override
            public void onBillingServiceDisconnected() {
                // কানেকশন কেটে গেলে আবার চেষ্টা করবে
                connectGooglePlayBilling();
            }
        });
    }

    private void queryProductDetails() {
        QueryProductDetailsParams params = QueryProductDetailsParams.newBuilder()
                .setProductList(ImmutableList.of(
                        QueryProductDetailsParams.Product.newBuilder()
                                .setProductId(PRODUCT_ID)
                                .setProductType(BillingClient.ProductType.INAPP)
                                .build()))
                .build();

        /*
        // এখানে সরাসরি লিসেনার ব্যবহার করা হয়েছে যাতে List এরর না আসে
        billingClient.queryProductDetailsAsync(params, new ProductDetailsResponseListener() {
            @Override
            public void onProductDetailsResponse(@NonNull BillingResult billingResult, @NonNull List<ProductDetails> productDetailsList) {
                if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK
                        && productDetailsList != null
                        && !productDetailsList.isEmpty()) {

                    productDetails = productDetailsList.get(0);
                }
            }
        });

         */




    }




    private final PurchasesUpdatedListener purchasesUpdatedListener = (billingResult, purchases) -> {
        if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK && purchases != null) {
            for (Purchase purchase : purchases) {
                handlePurchase(purchase);
            }
        } else if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.USER_CANCELED) {
            Toast.makeText(getContext(), "Payment Canceled", Toast.LENGTH_SHORT).show();
        }
    };

    private void handlePurchase(Purchase purchase) {
        if (purchase.getPurchaseState() == Purchase.PurchaseState.PURCHASED) {
            if (!purchase.isAcknowledged()) {
                AcknowledgePurchaseParams acknowledgePurchaseParams =
                        AcknowledgePurchaseParams.newBuilder()
                                .setPurchaseToken(purchase.getPurchaseToken())
                                .build();

                billingClient.acknowledgePurchase(acknowledgePurchaseParams, billingResult -> {
                    if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                        updateUserToPremium();
                    }
                });
            }
        }
    }

    private void launchPurchaseFlow() {
        if (productDetails != null) {
            BillingFlowParams flowParams = BillingFlowParams.newBuilder()
                    .setProductDetailsParamsList(ImmutableList.of(
                            BillingFlowParams.ProductDetailsParams.newBuilder()
                                    .setProductDetails(productDetails)
                                    .build()))
                    .build();
            billingClient.launchBillingFlow(requireActivity(), flowParams);
        } else {
            Toast.makeText(getContext(), "Google Billing connecting... Try again in a few seconds.", Toast.LENGTH_SHORT).show();
        }
    }

    private void updateUserToPremium() {
        if (currentUser == null) return;
        firestore.collection("Users").document(currentUser.getUid())
                .update("isPremium", true)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(getContext(), "Premium Activated! Ads Removed 👑", Toast.LENGTH_LONG).show();
                    // অ্যাপ রিস্টার্ট দেওয়া হচ্ছে অ্যাড সরানোর জন্য
                    startActivity(new Intent(getContext(), MainActivity.class));
                    getActivity().finish();
                });
    }

    // ================== CLICK LISTENERS & UI ==================

    private void initViews(View view) {
        profileImage = view.findViewById(R.id.profileImage);
        userName = view.findViewById(R.id.userName);
        userEmail = view.findViewById(R.id.userEmail);
        btnEditProfile = view.findViewById(R.id.btnEditProfile);
        logoutButton = view.findViewById(R.id.logoutButton);
        btnGoPremium = view.findViewById(R.id.btnGoPremium);

        tvTotalTrans = view.findViewById(R.id.tvTotalTrans);
        tvTotalIncome = view.findViewById(R.id.tvIncomeVal);
        tvTotalExpense = view.findViewById(R.id.tvExpenseVal);

        btnAppLock = view.findViewById(R.id.btnAppLock);
        switchBiometric = view.findViewById(R.id.switchBiometric);
        btnForgotPin = view.findViewById(R.id.btnForgotPin);
        switchDarkMode = view.findViewById(R.id.switchDarkMode);
        btnCurrency = view.findViewById(R.id.btnCurrency);
        btnNotification = view.findViewById(R.id.btnNotification);
        //btnShare = view.findViewById(R.id.btnShare);
        btnPrivacy = view.findViewById(R.id.btnPrivacy);
        btnRateUs = view.findViewById(R.id.btnRateUs);
        btnDeleteAccount = view.findViewById(R.id.btnDeleteAccount);
    }

    private void setupClickListeners() {
        // *** PREMIUM CLICK -> DIRECT GOOGLE BILLING ***
        if (btnGoPremium != null) {
            btnGoPremium.setOnClickListener(v -> launchPurchaseFlow());
        }

        btnAppLock.setOnClickListener(v -> showSetPinDialog());

        switchBiometric.setOnCheckedChangeListener((bv, isChecked) ->
                sharedPreferences.edit().putBoolean(KEY_BIOMETRIC, isChecked).apply());

        switchDarkMode.setOnCheckedChangeListener((bv, isChecked) -> {
            sharedPreferences.edit().putBoolean(KEY_DARK_MODE, isChecked).apply();
            AppCompatDelegate.setDefaultNightMode(isChecked ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
        });

        btnCurrency.setOnClickListener(v -> showCurrencyDialog());

        btnNotification.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().getPackageName())));

        if (btnShare != null) btnShare.setOnClickListener(v -> shareApp());
        if (btnPrivacy != null) btnPrivacy.setOnClickListener(v -> openPrivacyPolicy());
        if (btnRateUs != null) btnRateUs.setOnClickListener(v -> rateApp());

        btnDeleteAccount.setOnClickListener(v -> showDeleteConfirmationDialog());
        logoutButton.setOnClickListener(v -> performLogout());

        if(btnEditProfile != null) {
            btnEditProfile.setOnClickListener(v -> Toast.makeText(getContext(), "Coming Soon", Toast.LENGTH_SHORT).show());
        }
    }

    // ================== HELPER METHODS ==================

    private void loadUserProfile() {
        firestore.collection("Users").document(currentUser.getUid()).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        String name = documentSnapshot.getString("name");
                        String email = documentSnapshot.getString("email");
                        String photoUrl = documentSnapshot.getString("profilePic");
                        if (name != null) userName.setText(name);
                        if (email != null) userEmail.setText(email);
                        if (photoUrl != null && !photoUrl.isEmpty() && profileImage != null) {
                            Glide.with(getContext()).load(photoUrl).placeholder(R.drawable.ic_launcher_background).into(profileImage);
                        }
                    }
                });
    }

    private void calculateQuickInfo() {
        firestore.collection("Users").document(currentUser.getUid()).collection("Books")
                .get().addOnSuccessListener(qs -> {
                    double totalIn = 0; double totalOut = 0;
                    for (DocumentSnapshot doc : qs) {
                        Double in = doc.getDouble("totalIn");
                        Double out = doc.getDouble("totalOut");
                        if(in != null) totalIn += in;
                        if(out != null) totalOut += out;
                    }
                    String cur = sharedPreferences.getString(KEY_CURRENCY, "৳");
                    if(tvTotalIncome!=null) tvTotalIncome.setText(cur + String.format("%.0f", totalIn));
                    if(tvTotalExpense!=null) tvTotalExpense.setText(cur + String.format("%.0f", totalOut));
                    if(tvTotalTrans!=null) tvTotalTrans.setText(String.valueOf(qs.size()));
                });
    }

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
            } else Toast.makeText(getContext(), "Must be 4 digits", Toast.LENGTH_SHORT).show();
        });
        builder.setNegativeButton("Cancel", null).show();
    }

    private void showForgotPinDialog() {
        new AlertDialog.Builder(getContext()).setTitle("Reset PIN")
                .setMessage("Login again to reset PIN. Logout now?")
                .setPositiveButton("Yes", (dialog, which) -> {
                    sharedPreferences.edit().remove(KEY_PIN).apply();
                    performLogout();
                }).setNegativeButton("No", null).show();
    }

    private void showCurrencyDialog() {
        String[] currencies = {"Taka (৳)", "Dollar ($)", "Rupee (₹)", "Euro (€)"};
        new AlertDialog.Builder(getContext()).setTitle("Select Currency")
                .setItems(currencies, (dialog, which) -> {
                    String symbol = which == 0 ? "৳" : which == 1 ? "$" : which == 2 ? "₹" : "€";
                    sharedPreferences.edit().putString(KEY_CURRENCY, symbol).apply();
                    Toast.makeText(getContext(), "Set to " + symbol, Toast.LENGTH_SHORT).show();
                    calculateQuickInfo();
                }).show();
    }

    private void showDeleteConfirmationDialog() {
        new AlertDialog.Builder(getContext()).setTitle("Delete Account")
                .setMessage("Are you sure? This is permanent.")
                .setPositiveButton("Delete", (dialog, which) -> deleteUserAccount())
                .setNegativeButton("Cancel", null).show();
    }

    private void deleteUserAccount() {
        if (currentUser == null) return;
        ProgressDialog pd = new ProgressDialog(getContext());
        pd.setMessage("Deleting...");
        pd.show();
        firestore.collection("Users").document(currentUser.getUid()).delete()
                .addOnSuccessListener(aVoid -> currentUser.delete().addOnSuccessListener(aVoid1 -> {
                    pd.dismiss();
                    sharedPreferences.edit().clear().apply();
                    performLogout();
                }));
    }

    private void performLogout() {
        firebaseAuth.signOut();
        startActivity(new Intent(getContext(), LogIn.class));
        if(getActivity()!=null) getActivity().finish();
    }

    private void shareApp() {
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(Intent.EXTRA_TEXT, "Check this app: https://play.google.com/store/apps/details?id=" + requireActivity().getPackageName());
        startActivity(Intent.createChooser(share, "Share"));
    }

    private void rateApp() {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + requireActivity().getPackageName()))); }
        catch (Exception e) { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=" + requireActivity().getPackageName()))); }
    }

    private void openPrivacyPolicy() {
        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://google.com")));
    }
}