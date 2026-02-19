package com.dipappdevlopment.myaccount.activity;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dipappdevlopment.myaccount.R;
import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdLoader;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;
import com.google.android.gms.ads.nativead.NativeAd;
import com.google.android.gms.ads.nativead.NativeAdView;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class DebtActivity extends AppCompatActivity {

    RecyclerView recyclerView;
    FloatingActionButton fabAddDebt;
    FirebaseFirestore firestore;
    String uid;

    // Data & Ads
    List<Object> displayList = new ArrayList<>();
    List<HashMap<String, Object>> originalList = new ArrayList<>();
    MixedDebtAdapter adapter;

    // Ad Variables
    NativeAd mNativeAd;
    InterstitialAd mInterstitialAd;
    boolean isPremiumUser = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_debt);

        firestore = FirebaseFirestore.getInstance();
        uid = FirebaseAuth.getInstance().getCurrentUser().getUid();

        recyclerView = findViewById(R.id.debtRecyclerView);
        fabAddDebt = findViewById(R.id.fabAddDebt);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MixedDebtAdapter(displayList);
        recyclerView.setAdapter(adapter);

        // 1. Premium Check & Ad Load
        checkPremiumAndLoad();

        // 2. FAB Click (Show Ad -> Open Dialog)
        fabAddDebt.setOnClickListener(v -> handleFabClick());
    }

    // ********** PREMIUM CHECK & AD LOAD **********
    private void checkPremiumAndLoad() {
        firestore.collection("Users").document(uid).get()
                .addOnSuccessListener(snapshot -> {
                    if(snapshot.exists() && snapshot.contains("isPremium")) {
                        isPremiumUser = Boolean.TRUE.equals(snapshot.getBoolean("isPremium"));
                    }
                    if(!isPremiumUser) {
                        MobileAds.initialize(this, status -> {});
                        loadNativeAd();
                        loadInterstitialAd();
                    }
                    loadDebts();
                });
    }

    private void loadNativeAd() {
        // Test ID
        AdLoader adLoader = new AdLoader.Builder(this, getString(R.string.native_ad_unit_id))
                .forNativeAd(nativeAd -> {
                    mNativeAd = nativeAd;
                    prepareDisplayList();
                }).build();
        adLoader.loadAd(new AdRequest.Builder().build());
    }

    private void loadInterstitialAd() {
        AdRequest adRequest = new AdRequest.Builder().build();
        // Test ID
        InterstitialAd.load(this, getString(R.string.interstitial_ad_unit_id), adRequest,
                new InterstitialAdLoadCallback() {
                    @Override
                    public void onAdLoaded(@NonNull InterstitialAd interstitialAd) {
                        mInterstitialAd = interstitialAd;
                    }
                    @Override
                    public void onAdFailedToLoad(@NonNull LoadAdError loadAdError) {
                        mInterstitialAd = null;
                    }
                });
    }

    // ********** FAB CLICK LOGIC **********
    private void handleFabClick() {
        if (!isPremiumUser && mInterstitialAd != null) {
            mInterstitialAd.show(this);
            mInterstitialAd.setFullScreenContentCallback(new FullScreenContentCallback() {
                @Override
                public void onAdDismissedFullScreenContent() {
                    showAddEditDialog(null); // null means ADD mode
                    mInterstitialAd = null;
                    loadInterstitialAd(); // Reload for next time
                }
                @Override
                public void onAdFailedToShowFullScreenContent(AdError adError) {
                    showAddEditDialog(null);
                }
            });
        } else {
            showAddEditDialog(null);
        }
    }

    // ********** ADD / EDIT DIALOG **********
    private void showAddEditDialog(HashMap<String, Object> dataToEdit) {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        dialog.setContentView(R.layout.bottom_sheet_add_debt);

        TextView title = dialog.findViewById(R.id.sheetTitle);
        EditText edName = dialog.findViewById(R.id.edName);
        EditText edAmount = dialog.findViewById(R.id.edAmount);
        RadioGroup radioGroup = dialog.findViewById(R.id.radioGroup);
        MaterialButton btnSave = dialog.findViewById(R.id.btnSave);
        LinearLayout btnPickDate = dialog.findViewById(R.id.btnPickDate);
        TextView tvSelectedDate = dialog.findViewById(R.id.tvSelectedDate);

        final long[] selectedTimestamp = {System.currentTimeMillis()};

        // --- EDIT MODE CHECK ---
        if (dataToEdit != null) {
            title.setText("Update Debt Info");
            btnSave.setText("Update");

            edName.setText((String) dataToEdit.get("name"));
            edAmount.setText(String.valueOf(dataToEdit.get("amount")));

            String type = (String) dataToEdit.get("type");
            if ("TOOK".equals(type)) radioGroup.check(R.id.radioTook);
            else radioGroup.check(R.id.radioGave);

            selectedTimestamp[0] = (Long) dataToEdit.get("date");
            tvSelectedDate.setText(new SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(new Date(selectedTimestamp[0])));
        } else {
            // Add Mode
            tvSelectedDate.setText(new SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(new Date()));
        }

        // --- DATE PICKER ---
        btnPickDate.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(selectedTimestamp[0]);
            new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
                cal.set(year, month, dayOfMonth);
                selectedTimestamp[0] = cal.getTimeInMillis();
                tvSelectedDate.setText(new SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(cal.getTime()));
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });

        // --- SAVE BUTTON ---
        btnSave.setOnClickListener(v -> {
            String name = edName.getText().toString();
            String amountStr = edAmount.getText().toString();
            int selectedId = radioGroup.getCheckedRadioButtonId();
            String type = (selectedId == R.id.radioGave) ? "GAVE" : "TOOK";

            if (!name.isEmpty() && !amountStr.isEmpty()) {
                double amount = Double.parseDouble(amountStr);

                Map<String, Object> map = new HashMap<>();
                map.put("name", name);
                map.put("amount", amount);
                map.put("type", type);
                map.put("date", selectedTimestamp[0]);

                if (dataToEdit == null) {
                    // Add New
                    map.put("isPaid", false);
                    firestore.collection("Users").document(uid).collection("Debts").add(map)
                            .addOnSuccessListener(doc -> Toast.makeText(this, "Added!", Toast.LENGTH_SHORT).show());
                } else {
                    // Update Existing
                    String docId = (String) dataToEdit.get("id");
                    firestore.collection("Users").document(uid).collection("Debts").document(docId).update(map)
                            .addOnSuccessListener(aVoid -> Toast.makeText(this, "Updated!", Toast.LENGTH_SHORT).show());
                }
                dialog.dismiss();
            } else {
                Toast.makeText(this, "Fill required fields", Toast.LENGTH_SHORT).show();
            }
        });
        dialog.show();
    }

    // ********** DATA LOADING **********
    private void loadDebts() {
        firestore.collection("Users").document(uid).collection("Debts")
                .orderBy("date", Query.Direction.DESCENDING)
                .addSnapshotListener((value, error) -> {
                    if (error != null) return;
                    originalList.clear();
                    for (DocumentSnapshot doc : value.getDocuments()) {
                        HashMap<String, Object> map = new HashMap<>();
                        map.put("id", doc.getId());
                        map.put("name", doc.getString("name"));
                        map.put("amount", doc.getDouble("amount"));
                        map.put("type", doc.getString("type"));
                        map.put("date", doc.getLong("date"));
                        map.put("isPaid", doc.getBoolean("isPaid"));
                        originalList.add(map);
                    }
                    prepareDisplayList();
                });
    }

    private void prepareDisplayList() {
        displayList.clear();
        int count = 0;
        for (HashMap<String, Object> item : originalList) {
            displayList.add(item);
            count++;
            if (!isPremiumUser && mNativeAd != null && count % 5 == 0) {
                displayList.add(mNativeAd); // প্রতি ৫টার পর অ্যাড
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void markAsPaid(String docId, boolean currentStatus) {
        firestore.collection("Users").document(uid).collection("Debts").document(docId)
                .update("isPaid", !currentStatus);
    }

    private void deleteItem(String docId) {
        firestore.collection("Users").document(uid).collection("Debts").document(docId).delete();
    }

    // ********** MIXED ADAPTER **********
    class MixedDebtAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private static final int TYPE_ITEM = 0;
        private static final int TYPE_AD = 1;
        List<Object> list;

        public MixedDebtAdapter(List<Object> list) { this.list = list; }

        @Override
        public int getItemViewType(int position) {
            return (list.get(position) instanceof NativeAd) ? TYPE_AD : TYPE_ITEM;
        }

        @NonNull @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            if (viewType == TYPE_AD) {
                View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_native_ad, parent, false);
                return new AdViewHolder(view);
            } else {
                View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_debt, parent, false);
                return new DebtViewHolder(view);
            }
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (getItemViewType(position) == TYPE_AD) {
                NativeAd nativeAd = (NativeAd) list.get(position);
                AdViewHolder adHolder = (AdViewHolder) holder;
                populateNativeAdView(nativeAd, adHolder.adView);
            } else {
                HashMap<String, Object> item = (HashMap<String, Object>) list.get(position);
                DebtViewHolder dHolder = (DebtViewHolder) holder;

                String name = (String) item.get("name");
                Double amount = (Double) item.get("amount");
                String type = (String) item.get("type");
                Long date = (Long) item.get("date");
                Boolean isPaid = (Boolean) item.get("isPaid");

                dHolder.tvName.setText(name);
                dHolder.tvDate.setText(new SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(new Date(date)));

                if (isPaid != null && isPaid) {
                    dHolder.tvAmount.setText("PAID");
                    dHolder.tvAmount.setTextColor(Color.GRAY);
                    dHolder.tvName.setPaintFlags(dHolder.tvName.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                } else {
                    dHolder.tvName.setPaintFlags(0);
                    if ("GAVE".equals(type)) {
                        dHolder.tvAmount.setText("+ " + amount);
                        dHolder.tvAmount.setTextColor(Color.parseColor("#4CAF50"));
                    } else {
                        dHolder.tvAmount.setText("- " + amount);
                        dHolder.tvAmount.setTextColor(Color.parseColor("#F44336"));
                    }
                }

                // CLICK ACTION (Edit / Delete / Paid)
                dHolder.itemView.setOnClickListener(v -> {
                    String[] options = {"Edit Info", isPaid ? "Mark as Unpaid" : "Mark as Paid", "Delete"};

                    new AlertDialog.Builder(DebtActivity.this)
                            .setTitle("Choose Action")
                            .setItems(options, (dialog, which) -> {
                                if (which == 0) showAddEditDialog(item); // Edit
                                else if (which == 1) markAsPaid((String) item.get("id"), isPaid);
                                else if (which == 2) deleteItem((String) item.get("id"));
                            }).show();
                });
            }
        }

        @Override public int getItemCount() { return list.size(); }

        class DebtViewHolder extends RecyclerView.ViewHolder {
            TextView tvName, tvDate, tvAmount;
            public DebtViewHolder(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tvPersonName);
                tvDate = itemView.findViewById(R.id.tvDate);
                tvAmount = itemView.findViewById(R.id.tvAmount);
            }
        }

        class AdViewHolder extends RecyclerView.ViewHolder {
            NativeAdView adView;
            public AdViewHolder(View v) { super(v); adView = v.findViewById(R.id.nativeAdView); }
        }

        private void populateNativeAdView(NativeAd nativeAd, NativeAdView adView) {
            // ... (Home_View এর মতো একই কোড ব্যবহার করুন) ...
            // কোড ছোট রাখার জন্য এই অংশটি সংক্ষেপে রাখলাম। আপনি Home_View.java এর
            // populateNativeAdView মেথডটি হুবহু কপি করে এখানে বসিয়ে দিবেন।
            // এটি খুবই গুরুত্বপূর্ণ, অন্যথায় অ্যাড শো করবে না।

            adView.setHeadlineView(adView.findViewById(R.id.ad_headline));
            adView.setBodyView(adView.findViewById(R.id.ad_body));
            adView.setCallToActionView(adView.findViewById(R.id.ad_call_to_action));
            adView.setIconView(adView.findViewById(R.id.ad_app_icon));

            ((TextView) adView.getHeadlineView()).setText(nativeAd.getHeadline());
            adView.getBodyView().setVisibility(View.VISIBLE);
            ((TextView) adView.getBodyView()).setText(nativeAd.getBody());
            adView.getCallToActionView().setVisibility(View.VISIBLE);
            ((Button) adView.getCallToActionView()).setText(nativeAd.getCallToAction());

            if (nativeAd.getIcon() != null) {
                adView.getIconView().setVisibility(View.VISIBLE);
                ((ImageView) adView.getIconView()).setImageDrawable(nativeAd.getIcon().getDrawable());
            } else {
                adView.getIconView().setVisibility(View.GONE);
            }
            adView.setNativeAd(nativeAd);
        }
    }
}