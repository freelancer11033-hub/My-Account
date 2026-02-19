package com.dipappdevlopment.myaccount.fragment;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.SearchView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dipappdevlopment.myaccount.R;
import com.dipappdevlopment.myaccount.activity.AllTransactionActivity;
import com.dipappdevlopment.myaccount.activity.DebtActivity;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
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
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

public class Transaction extends Fragment {

    // UI Components
    RecyclerView recyclerView;
    SearchView searchView;
    PieChart pieChart;
    MaterialButton btnGoToDebt;
    ImageView btnPdfDownload;

    // Firebase
    FirebaseFirestore firestore;
    String currentUserId;

    // Ads & Premium Logic
    boolean isPremiumUser = false;
    InterstitialAd mInterstitialAd; // Debt বাটনের জন্য
    NativeAd mNativeAd; // লিস্টের জন্য

    // Data Lists
    List<Object> displayList = new ArrayList<>();
    List<HashMap<String, Object>> originalDataList = new ArrayList<>();
    MixedAdapter adapter;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_transaction, container, false);

        firestore = FirebaseFirestore.getInstance();
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        }

        // Init UI
        recyclerView = view.findViewById(R.id.AllT);
        searchView = view.findViewById(R.id.searchView);
        pieChart = view.findViewById(R.id.pieChart);
        btnGoToDebt = view.findViewById(R.id.btnGoToDebt);
        btnPdfDownload = view.findViewById(R.id.btnPdfDownload);

        // RecyclerView Setup
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new MixedAdapter(displayList);
        recyclerView.setAdapter(adapter);

        // 1. Premium Check & Load Data
        checkPremiumStatusAndLoad();

        // ---------------- BUTTON LISTENERS ----------------

        // Debt Button (Interstitial Ad)
        btnGoToDebt.setOnClickListener(v -> {
            if (isPremiumUser) {
                startActivity(new Intent(getContext(), DebtActivity.class));
            } else {
                showInterstitialAndGoToDebt();
            }
        });

        // PDF Button (Premium Only)
        btnPdfDownload.setOnClickListener(v -> {
            if (isPremiumUser) {
                startActivity(new Intent(getContext(), AllTransactionActivity.class));
            } else {
                showPremiumLockDialog();
            }
        });

        // Search Logic
        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) { filterData(query); return false; }
            @Override
            public boolean onQueryTextChange(String newText) { filterData(newText); return false; }
        });

        return view;
    }

    // ********** PREMIUM CHECK **********
    private void checkPremiumStatusAndLoad() {
        if (currentUserId == null) return;

        firestore.collection("Users").document(currentUserId)
                .get().addOnSuccessListener(snapshot -> {
                    if (snapshot.exists() && snapshot.contains("isPremium")) {
                        isPremiumUser = Boolean.TRUE.equals(snapshot.getBoolean("isPremium"));
                    }

                    // ফ্রি ইউজার হলে অ্যাড লোড করো
                    if (!isPremiumUser) {
                        MobileAds.initialize(getContext(), status -> {});
                        loadInterstitialAd();
                        loadNativeAd();
                    }

                    // ডাটা লোড করো
                    loadAllData();
                })
                .addOnFailureListener(e -> loadAllData());
    }

    // ********** AD LOADING **********

    // 1. Interstitial Ad (Debt)
    private void loadInterstitialAd() {
        AdRequest adRequest = new AdRequest.Builder().build();
        // Test ID: ca-app-pub-3940256099942544/1033173712 (strings.xml এ থাকলে getString ব্যবহার করবেন)
        InterstitialAd.load(getContext(), getString(R.string.interstitial_ad_unit_id), adRequest,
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

    private void showInterstitialAndGoToDebt() {
        if (mInterstitialAd != null) {
            mInterstitialAd.show(getActivity());
            mInterstitialAd.setFullScreenContentCallback(new FullScreenContentCallback() {
                @Override
                public void onAdDismissedFullScreenContent() {
                    startActivity(new Intent(getContext(), DebtActivity.class));
                    mInterstitialAd = null;
                    loadInterstitialAd();
                }
                @Override
                public void onAdFailedToShowFullScreenContent(AdError adError) {
                    startActivity(new Intent(getContext(), DebtActivity.class));
                }
            });
        } else {
            startActivity(new Intent(getContext(), DebtActivity.class));
        }
    }

    // 2. Native Ad (List)
    private void loadNativeAd() {
        // Test ID: ca-app-pub-3940256099942544/2247696110
        AdLoader adLoader = new AdLoader.Builder(getContext(), getString(R.string.native_ad_unit_id))
                .forNativeAd(nativeAd -> {
                    mNativeAd = nativeAd;
                    prepareDisplayList(); // অ্যাড লোড হলে লিস্ট আপডেট হবে
                })
                .build();
        adLoader.loadAd(new AdRequest.Builder().build());
    }

    // ********** DATA LOADING **********
    private void loadAllData() {
        firestore.collection("Users").document(currentUserId).collection("Books")
                .get().addOnSuccessListener(bookSnapshots -> {
                    originalDataList.clear();
                    final double[] totalIn = {0};
                    final double[] totalOut = {0};

                    for (DocumentSnapshot bookDoc : bookSnapshots.getDocuments()) {
                        String bookName = bookDoc.getString("bookName");
                        bookDoc.getReference().collection("Transactions").get()
                                .addOnSuccessListener(transSnapshots -> {
                                    for (DocumentSnapshot doc : transSnapshots.getDocuments()) {
                                        HashMap<String, Object> map = new HashMap<>();
                                        map.put("amount", doc.getDouble("amount"));
                                        map.put("reason", doc.getString("reason"));
                                        map.put("type", doc.getString("type"));
                                        map.put("timestamp", doc.get("timestamp"));
                                        map.put("bookName", bookName);
                                        originalDataList.add(map);

                                        Double amount = doc.getDouble("amount");
                                        String type = doc.getString("type");
                                        if (amount != null) {
                                            if ("INCOME".equals(type)) totalIn[0] += amount;
                                            else totalOut[0] += amount;
                                        }
                                    }
                                    Collections.sort(originalDataList, (o1, o2) -> {
                                        Long t1 = (Long) o1.get("timestamp");
                                        Long t2 = (Long) o2.get("timestamp");
                                        return t2.compareTo(t1);
                                    });
                                    prepareDisplayList();
                                    setupPieChart(totalIn[0], totalOut[0]);
                                });
                    }
                });
    }

    private void prepareDisplayList() {
        displayList.clear();
        int count = 0;
        for (HashMap<String, Object> item : originalDataList) {
            displayList.add(item);
            count++;
            // ফ্রি ইউজার হলে প্রতি ৬টি আইটেমের পর অ্যাড ঢুকবে
            if (!isPremiumUser && mNativeAd != null && count % 6 == 0) {
                displayList.add(mNativeAd);
            }
        }
        adapter.notifyDataSetChanged();
    }

    // ********** PIE CHART SETUP **********
    private void setupPieChart(double income, double expense) {
        if (pieChart == null) return;

        ArrayList<PieEntry> entries = new ArrayList<>();
        ArrayList<Integer> colors = new ArrayList<>();

        if (income > 0) {
            entries.add(new PieEntry((float) income, "Income"));
            colors.add(Color.parseColor("#4CAF50")); // Green
        }
        if (expense > 0) {
            entries.add(new PieEntry((float) expense, "Expense"));
            colors.add(Color.parseColor("#F44336")); // Red
        }

        if (entries.isEmpty()) {
            pieChart.setNoDataText("No Data Available");
            pieChart.invalidate();
            return;
        }

        PieDataSet dataSet = new PieDataSet(entries, "");
        dataSet.setColors(colors);
        dataSet.setValueTextColor(Color.WHITE);
        dataSet.setValueTextSize(12f);

        PieData data = new PieData(dataSet);
        pieChart.setData(data);
        pieChart.getDescription().setEnabled(false);
        pieChart.setCenterText("Overview");
        pieChart.animateY(1000);
        pieChart.invalidate();
    }

    // ********** FILTER DATA **********
    private void filterData(String text) {
        displayList.clear();
        if (text.isEmpty()) {
            prepareDisplayList(); // সার্চ না থাকলে অ্যাড সহ দেখাবে
        } else {
            text = text.toLowerCase();
            for (HashMap<String, Object> item : originalDataList) {
                String reason = ((String) item.get("reason")).toLowerCase();
                if (reason.contains(text)) displayList.add(item);
            }
            adapter.notifyDataSetChanged();
        }
    }

    // ********** PREMIUM DIALOG **********
    private void showPremiumLockDialog() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(getContext());
        builder.setTitle("👑 Premium Feature");
        builder.setMessage("Unlock PDF Export & Remove Ads by upgrading to Premium.");
        builder.setIcon(R.drawable.ic_launcher_foreground); // আপনার আইকন দিন

        builder.setPositiveButton("Upgrade", (dialog, which) -> {
            Toast.makeText(getContext(), "Payment System Coming Soon!", Toast.LENGTH_SHORT).show();
        });
        builder.setNegativeButton("Later", (dialog, which) -> dialog.dismiss());
        builder.show();
    }

    // ********** ADAPTER (MIXED) **********
    class MixedAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private static final int TYPE_ITEM = 0;
        private static final int TYPE_AD = 1;
        List<Object> list;

        public MixedAdapter(List<Object> list) { this.list = list; }

        @Override
        public int getItemViewType(int position) {
            return (list.get(position) instanceof NativeAd) ? TYPE_AD : TYPE_ITEM;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            if (viewType == TYPE_AD) {
                // Native Ad Layout Inflate
                View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_native_ad, parent, false);
                return new AdViewHolder(view);
            } else {
                // Transaction Item Inflate
                View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.tranjection_cashin_item, parent, false);
                return new TransactionViewHolder(view);
            }
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (getItemViewType(position) == TYPE_AD) {
                NativeAd nativeAd = (NativeAd) list.get(position);
                AdViewHolder adHolder = (AdViewHolder) holder;

                // Populate Ad Views
                ((TextView) adHolder.adView.findViewById(R.id.ad_headline)).setText(nativeAd.getHeadline());
                ((TextView) adHolder.adView.findViewById(R.id.ad_body)).setText(nativeAd.getBody());
                ((Button) adHolder.adView.findViewById(R.id.ad_call_to_action)).setText(nativeAd.getCallToAction());
                if (nativeAd.getIcon() != null) {
                    ((ImageView) adHolder.adView.findViewById(R.id.ad_app_icon)).setImageDrawable(nativeAd.getIcon().getDrawable());
                }
                adHolder.adView.setNativeAd(nativeAd);
            } else {
                HashMap<String, Object> item = (HashMap<String, Object>) list.get(position);
                TransactionViewHolder tHolder = (TransactionViewHolder) holder;

                tHolder.reason.setText((String) item.get("reason"));
                tHolder.bookName.setText((String) item.get("bookName"));

                Double amount = (Double) item.get("amount");
                String type = (String) item.get("type");
                SimpleDateFormat sdf = new SimpleDateFormat("dd MMM", Locale.getDefault());
                Long ts = (Long) item.get("timestamp");
                tHolder.time.setText(sdf.format(new Date(ts)));

                if ("INCOME".equals(type)) {
                    tHolder.amount.setText("+ " + amount);
                    tHolder.amount.setTextColor(Color.parseColor("#4CAF50"));
                } else {
                    tHolder.amount.setText("- " + amount);
                    tHolder.amount.setTextColor(Color.RED);
                }
            }
        }

        @Override public int getItemCount() { return list.size(); }

        class TransactionViewHolder extends RecyclerView.ViewHolder {
            TextView reason, amount, bookName, time;
            public TransactionViewHolder(@NonNull View itemView) {
                super(itemView);
                reason = itemView.findViewById(R.id.cIReason);
                amount = itemView.findViewById(R.id.cashInAmount);
                bookName = itemView.findViewById(R.id.itemPayment);
                time = itemView.findViewById(R.id.itemTime);
            }
        }

        class AdViewHolder extends RecyclerView.ViewHolder {
            NativeAdView adView;
            public AdViewHolder(@NonNull View itemView) {
                super(itemView);
                adView = itemView.findViewById(R.id.nativeAdView);
            }
        }
    }
}