package com.dipappdevlopment.myaccount.activity;

import android.app.Application;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;

public class MyApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();

        // ফায়ারবেস অফলাইন পারসিস্টেন্স সেটআপ
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        FirebaseFirestoreSettings settings = new FirebaseFirestoreSettings.Builder()
                .setPersistenceEnabled(true) // অফলাইন মোড অন করা হলো
                .setCacheSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED) // আনলিমিটেড ডাটা জমা রাখবে
                .build();

        db.setFirestoreSettings(settings);
    }
}
