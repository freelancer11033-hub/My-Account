package com.dipappdevlopment.myaccount.activity;



import android.Manifest;
import android.annotation.SuppressLint;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dipappdevlopment.myaccount.R;
import com.google.android.gms.ads.AdLoader;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.nativead.NativeAd;
import com.google.android.gms.ads.nativead.NativeAdView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

public class AllTransactionActivity extends AppCompatActivity {

    RecyclerView recyclerView;
    ImageView btnBack, btnFilterDate, btnDownloadPdf;
    TextView tvDateRange;

    FirebaseFirestore firestore;
    String currentUserId, userEmail = "", userName = "";

    // List এ ট্রানজেকশন এবং অ্যাড দুটোই থাকবে তাই Object টাইপ নেওয়া হলো
    List<Object> mixedList = new ArrayList<>();
    List<HashMap<String, Object>> originalTransactionList = new ArrayList<>(); // ফিল্টারিং এর জন্য মেইন ডাটা

    MixedAdapter adapter;
    NativeAd mNativeAd; // অ্যাড লোড করার জন্য

    @SuppressLint("MissingInflatedId")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_all_transaction1);

        // Init
        firestore = FirebaseFirestore.getInstance();
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            currentUserId = user.getUid();
            userEmail = user.getEmail();
            userName = user.getDisplayName() != null ? user.getDisplayName() : "User";
        }

        // Initialize Ads
        MobileAds.initialize(this, status -> {});

        // UI
        recyclerView = findViewById(R.id.rvAllTransactions);
        btnBack = findViewById(R.id.btnBack);
        btnFilterDate = findViewById(R.id.btnFilterDate);
        btnDownloadPdf = findViewById(R.id.btnDownloadPdf);
        tvDateRange = findViewById(R.id.tvDateRange);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MixedAdapter(mixedList);
        recyclerView.setAdapter(adapter);

        loadAllData(); // ডাটা লোড

        // Listeners
        btnBack.setOnClickListener(v -> finish());

        btnFilterDate.setOnClickListener(v -> showDatePicker());

        btnDownloadPdf.setOnClickListener(v -> {
            if(checkPermission()) generatePDF();
            else requestPermission();
        });
    }

    // ********** 1. DATA LOADING **********
    private void loadAllData() {
        firestore.collection("Users").document(currentUserId).collection("Books")
                .get().addOnSuccessListener(bookSnapshots -> {
                    originalTransactionList.clear();

                    if(bookSnapshots.isEmpty()){
                        updateRecyclerView(originalTransactionList);
                        return;
                    }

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
                                        originalTransactionList.add(map);
                                    }
                                    // সব লুপ শেষ হলে সর্ট এবং আপডেট
                                    sortAndShow(originalTransactionList);
                                });
                    }
                });
    }

    private void sortAndShow(List<HashMap<String, Object>> list) {
        Collections.sort(list, (o1, o2) -> {
            Long t1 = (Long) o1.get("timestamp");
            Long t2 = (Long) o2.get("timestamp");
            return t2.compareTo(t1); // Newest first
        });
        updateRecyclerView(list);
    }

    // ********** 2. NATIVE ADS INTEGRATION **********
    private void updateRecyclerView(List<HashMap<String, Object>> transactions) {
        mixedList.clear();

        // গুগলের টেস্ট নেটিভ অ্যাড আইডি
        String adUnitId = "ca-app-pub-3940256099942544/2247696110";

        AdLoader adLoader = new AdLoader.Builder(this, adUnitId)
                .forNativeAd(nativeAd -> {
                    mNativeAd = nativeAd;
                    // অ্যাড লোড হলে লিস্টে অ্যাড ঢোকানো হবে
                    insertAdsIntoList(transactions);
                })
                .build();

        adLoader.loadAd(new AdRequest.Builder().build());

        // অ্যাড লোড হতে সময় লাগলে আপাতত ডাটা দেখাই
        insertAdsIntoList(transactions);
    }

    private void insertAdsIntoList(List<HashMap<String, Object>> transactions) {
        mixedList.clear();
        int count = 0;
        for (HashMap<String, Object> item : transactions) {
            mixedList.add(item);
            count++;
            // প্রতি ৬টি আইটেমের পর একটি করে অ্যাড (যদি অ্যাড লোড হয়ে থাকে)
            if (count % 6 == 0 && mNativeAd != null) {
                mixedList.add(mNativeAd);
            }
        }
        adapter.notifyDataSetChanged();
    }

    // ********** 3. DATE FILTER **********
    private void showDatePicker() {
        Calendar cal = Calendar.getInstance();
        int year = cal.get(Calendar.YEAR);
        int month = cal.get(Calendar.MONTH);
        int day = cal.get(Calendar.DAY_OF_MONTH);

        // এখানে আমি শুধু মাস এবং বছর দিয়ে ফিল্টার করছি (সহজ করার জন্য)
        // আপনি চাইলে RangePicker ব্যবহার করতে পারেন
        DatePickerDialog picker = new DatePickerDialog(this, (view, year1, month1, dayOfMonth) -> {
            filterByMonth(month1, year1);
        }, year, month, day);
        picker.show();
    }

    private void filterByMonth(int month, int year) {
        List<HashMap<String, Object>> filtered = new ArrayList<>();
        Calendar cal = Calendar.getInstance();

        for (HashMap<String, Object> item : originalTransactionList) {
            Long ts = (Long) item.get("timestamp");
            cal.setTimeInMillis(ts);
            if (cal.get(Calendar.MONTH) == month && cal.get(Calendar.YEAR) == year) {
                filtered.add(item);
            }
        }

        String monthName = new SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.getTime());
        tvDateRange.setText("Showing: " + monthName);

        // ফিল্টার করা ডাটা দেখাও (অ্যাড সহ)
        sortAndShow(filtered);
    }

    // ********** 4. PDF GENERATION (Fixed) **********
    private void generatePDF() {
        if(mixedList.isEmpty()) {
            Toast.makeText(this, "No data to print!", Toast.LENGTH_SHORT).show();
            return;
        }

        PdfDocument pdfDocument = new PdfDocument();
        Paint paint = new Paint();
        Paint titlePaint = new Paint();

        PdfDocument.PageInfo myPageInfo = new PdfDocument.PageInfo.Builder(595, 842, 1).create();
        PdfDocument.Page myPage = pdfDocument.startPage(myPageInfo);
        Canvas canvas = myPage.getCanvas();

        // --- Header ---
        titlePaint.setTextSize(20);
        titlePaint.setFakeBoldText(true);
        titlePaint.setColor(Color.BLUE);
        canvas.drawText("My Account Report", 200, 50, titlePaint);

        paint.setTextSize(12);
        paint.setColor(Color.BLACK);
        canvas.drawText("User: " + userName, 20, 90, paint);
        canvas.drawText("Email: " + userEmail, 20, 110, paint);
        canvas.drawText("Date: " + new SimpleDateFormat("dd/MM/yyyy").format(new Date()), 400, 90, paint);

        // Table Header
        int y = 150;
        paint.setFakeBoldText(true);
        canvas.drawText("Date", 20, y, paint);
        canvas.drawText("Reason", 120, y, paint);
        canvas.drawText("Type", 350, y, paint);
        canvas.drawText("Amount", 450, y, paint);
        y += 20;
        canvas.drawLine(20, y, 550, y, paint);
        y += 20;
        paint.setFakeBoldText(false);

        // Data Loop
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yy");

        for (Object obj : mixedList) {
            // অ্যাড স্কিপ করা হবে
            if (obj instanceof NativeAd) continue;

            HashMap<String, Object> item = (HashMap<String, Object>) obj;
            String reason = (String) item.get("reason");
            Double amount = (Double) item.get("amount");
            String type = (String) item.get("type");
            Long ts = (Long) item.get("timestamp");

            if(reason.length() > 20) reason = reason.substring(0, 18) + "..";

            canvas.drawText(sdf.format(new Date(ts)), 20, y, paint);
            canvas.drawText(reason, 120, y, paint);

            if ("INCOME".equals(type)) paint.setColor(Color.parseColor("#4CAF50"));
            else paint.setColor(Color.RED);

            canvas.drawText(type, 350, y, paint);

            paint.setColor(Color.BLACK);
            canvas.drawText(String.format("%.2f", amount), 450, y, paint);

            y += 25;
            if(y > 800) { // Page Break Logic
                pdfDocument.finishPage(myPage);
                myPage = pdfDocument.startPage(myPageInfo);
                canvas = myPage.getCanvas();
                y = 50;
            }
        }

        pdfDocument.finishPage(myPage);

        // Save
        String fileName = "Report_" + System.currentTimeMillis() + ".pdf";
        File file = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), fileName);

        try {
            pdfDocument.writeTo(new FileOutputStream(file));
            Toast.makeText(this, "PDF Downloaded: " + fileName, Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
        pdfDocument.close();
    }

    private boolean checkPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) return true;
        return ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }
    private void requestPermission() {
        ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 100);
    }

    // ********** 5. MIXED ADAPTER (Items + Ads) **********
    class MixedAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private static final int TYPE_ITEM = 0;
        private static final int TYPE_AD = 1;
        List<Object> list;

        public MixedAdapter(List<Object> list) { this.list = list; }

        @Override
        public int getItemViewType(int position) {
            if (list.get(position) instanceof NativeAd) return TYPE_AD;
            return TYPE_ITEM;
        }

        @NonNull @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            if (viewType == TYPE_AD) {
                View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_native_ad, parent, false);
                return new AdViewHolder(view);
            } else {
                View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.tranjection_cashin_item, parent, false);
                return new TransactionViewHolder(view);
            }
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (getItemViewType(position) == TYPE_AD) {
                // Bind Native Ad
                NativeAd nativeAd = (NativeAd) list.get(position);
                AdViewHolder adHolder = (AdViewHolder) holder;

                // Populate Ad Views
                ((TextView) adHolder.adView.findViewById(R.id.ad_headline)).setText(nativeAd.getHeadline());
                ((TextView) adHolder.adView.findViewById(R.id.ad_body)).setText(nativeAd.getBody());
                ((Button) adHolder.adView.findViewById(R.id.ad_call_to_action)).setText(nativeAd.getCallToAction());

                if (nativeAd.getIcon() != null) {
                    ((ImageView) adHolder.adView.findViewById(R.id.ad_app_icon)).setImageDrawable(nativeAd.getIcon().getDrawable());
                }

                // Register Views
                adHolder.adView.setHeadlineView(adHolder.adView.findViewById(R.id.ad_headline));
                adHolder.adView.setBodyView(adHolder.adView.findViewById(R.id.ad_body));
                adHolder.adView.setCallToActionView(adHolder.adView.findViewById(R.id.ad_call_to_action));
                adHolder.adView.setIconView(adHolder.adView.findViewById(R.id.ad_app_icon));
                adHolder.adView.setNativeAd(nativeAd);

            } else {
                // Bind Transaction
                HashMap<String, Object> item = (HashMap<String, Object>) list.get(position);
                TransactionViewHolder tHolder = (TransactionViewHolder) holder;

                tHolder.reason.setText((String) item.get("reason"));
                tHolder.bookName.setText((String) item.get("bookName"));

                Double amount = (Double) item.get("amount");
                String type = (String) item.get("type");

                SimpleDateFormat sdf = new SimpleDateFormat("dd MMM", Locale.getDefault());
                tHolder.time.setText(sdf.format(new Date((Long) item.get("timestamp"))));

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