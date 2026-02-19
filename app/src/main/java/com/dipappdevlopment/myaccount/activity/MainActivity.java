package com.dipappdevlopment.myaccount.activity;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.dipappdevlopment.myaccount.R;
import com.dipappdevlopment.myaccount.fragment.Home_View;
import com.dipappdevlopment.myaccount.fragment.NotesFragment;
import com.dipappdevlopment.myaccount.fragment.Profile;
import com.dipappdevlopment.myaccount.fragment.Transaction;
import com.google.android.gms.ads.MobileAds;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity {

    BottomNavigationView bottomNavigationView;
    SharedPreferences sharedPreferences;

    // Constants
    private static final String PREF_NAME = "UserPrefs";
    private static final String KEY_DARK_MODE = "DARK_MODE";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // 1. Theme Setup (অবশ্যই super.onCreate এর আগে)
        sharedPreferences = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        boolean isDarkMode = sharedPreferences.getBoolean(KEY_DARK_MODE, false);

        if (isDarkMode) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        }

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // 2. Initialize AdMob
        MobileAds.initialize(this, initializationStatus -> {});

        bottomNavigationView = findViewById(R.id.bottomnavigation);

        // 3. সরাসরি অ্যাপ চালু হবে (কোনো লক নেই)
        initApp(savedInstanceState);
    }

    private void initApp(Bundle savedInstanceState) {
        // ডিফল্ট ফ্র্যাগমেন্ট লোড (শুধু প্রথমবার)
        if (savedInstanceState == null) {
            replaceFragment(new Home_View());
            bottomNavigationView.setSelectedItemId(R.id.home); // মেনু আইডির সাথে মিল থাকতে হবে
        }

        // নেভিগেশন বাটনের ক্লিক লিসেনার
        bottomNavigationView.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();

            if (itemId == R.id.home) {
                replaceFragment(new Home_View());
            } else if (itemId == R.id.transaction) {
                replaceFragment(new Transaction());
            } else if (itemId == R.id.noteBook) {
                // নোট: আপনার মেনু ফাইলের আইডি অনুযায়ী নাম দিবেন (note অথবা noteBook)
                replaceFragment(new NotesFragment());
            } else if (itemId == R.id.profile) {
                replaceFragment(new Profile());
            }
            return true;
        });
    }

    // ফ্র্যাগমেন্ট পরিবর্তন করার মেথড
    private void replaceFragment(Fragment fragment) {
        FragmentManager fragmentManager = getSupportFragmentManager();
        FragmentTransaction fragmentTransaction = fragmentManager.beginTransaction();
        fragmentTransaction.replace(R.id.framelayout, fragment);
        fragmentTransaction.commit();
    }
}