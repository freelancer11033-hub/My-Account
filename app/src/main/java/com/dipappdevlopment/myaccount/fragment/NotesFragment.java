package com.dipappdevlopment.myaccount.fragment;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.SearchView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dipappdevlopment.myaccount.R;
import com.dipappdevlopment.myaccount.activity.NoteBook;
import com.dipappdevlopment.myaccount.activity.NoteUpdateAndView;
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
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

public class NotesFragment extends Fragment {

    // UI Components
    SearchView searchView;
    RecyclerView recyclerView;
    FloatingActionButton floatingActionButton;
    LinearLayout emptyStateLayout;

    // Firebase
    FirebaseAuth mAuth;
    FirebaseFirestore firestore;
    String currentUserId;
    SharedPreferences sharedPreferences;

    // Data Lists
    List<Object> displayList = new ArrayList<>();
    List<HashMap<String, Object>> originalNoteList = new ArrayList<>();
    NoteAdapter adapter;

    // Ads & Premium Logic
    NativeAd mNativeAd;        // লিস্টের জন্য
    InterstitialAd mInterstitialAd; // নতুন নোট তৈরি করার জন্য
    boolean isPremiumUser = false;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View nView = inflater.inflate(R.layout.fragment_notes, container, false);

        // 1. Init Firebase
        mAuth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        sharedPreferences = getActivity().getSharedPreferences("UserPrefs", Context.MODE_PRIVATE);

        if (mAuth.getCurrentUser() != null) {
            currentUserId = mAuth.getCurrentUser().getUid();
        }

        // 2. Init UI
        searchView = nView.findViewById(R.id.searchView);
        floatingActionButton = nView.findViewById(R.id.floatingActionButton);
        recyclerView = nView.findViewById(R.id.recyleView);
        emptyStateLayout = nView.findViewById(R.id.emptyStateLayout);

        // 3. Setup Adapter
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new NoteAdapter(displayList);
        recyclerView.setAdapter(adapter);

        // 4. Check Premium & Load Data/Ads
        checkPremiumStatusAndLoad();

        // 5. Add Note Button (Limit Check + Ad Show)
        floatingActionButton.setOnClickListener(v -> checkLimitAndAddNote());

        // 6. Search Logic
        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) { filterNotes(query); return false; }
            @Override
            public boolean onQueryTextChange(String newText) { filterNotes(newText); return false; }
        });

        return nView;
    }

    // ************* PREMIUM & ADS LOGIC *************
    private void checkPremiumStatusAndLoad() {
        if (currentUserId == null) return;

        firestore.collection("Users").document(currentUserId).get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.exists() && snapshot.contains("isPremium")) {
                        isPremiumUser = Boolean.TRUE.equals(snapshot.getBoolean("isPremium"));
                    }

                    // ফ্রি ইউজার হলে অ্যাড লোড হবে
                    if (!isPremiumUser) {
                        MobileAds.initialize(getContext(), status -> {});
                        loadNativeAd();       // লিস্টের জন্য
                        loadInterstitialAd(); // পপ-আপ (নতুন নোট) এর জন্য
                    }

                    // ডাটা লোড শুরু
                    loadNotesFromFirestore();
                })
                .addOnFailureListener(e -> loadNotesFromFirestore());
    }

    // --- Native Ad Load ---
    private void loadNativeAd() {
        AdLoader adLoader = new AdLoader.Builder(getContext(), getString(R.string.native_ad_unit_id))
                .forNativeAd(nativeAd -> {
                    mNativeAd = nativeAd;
                    prepareDisplayList();
                })
                .build();
        adLoader.loadAd(new AdRequest.Builder().build());
    }

    // --- Interstitial Ad Load (New) ---
    private void loadInterstitialAd() {
        AdRequest adRequest = new AdRequest.Builder().build();
        // Google Test ID (রিলিজের সময় strings.xml এর আইডি ব্যবহার করবেন)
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

    // ************* DATA LOAD & PREPARE LIST *************
    private void loadNotesFromFirestore() {
        if (currentUserId == null) return;
        firestore.collection("Users").document(currentUserId).collection("Notes")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .addSnapshotListener((value, error) -> {
                    if (error != null) return;

                    originalNoteList.clear();
                    for (DocumentSnapshot doc : value.getDocuments()) {
                        HashMap<String, Object> note = new HashMap<>();
                        note.put("id", doc.getId());
                        note.put("title", doc.getString("title"));
                        note.put("body", doc.getString("body"));
                        note.put("timestamp", doc.get("timestamp"));
                        note.put("isLocked", doc.getBoolean("isLocked"));
                        originalNoteList.add(note);
                    }
                    prepareDisplayList();
                    checkEmptyState();
                });
    }

    private void prepareDisplayList() {
        displayList.clear();
        int count = 0;
        for (HashMap<String, Object> item : originalNoteList) {
            displayList.add(item);
            count++;

            // ফ্রি ইউজার হলে প্রতি ৪টি নোটের পর একটি অ্যাড
            if (!isPremiumUser && mNativeAd != null && count % 4 == 0) {
                displayList.add(mNativeAd);
            }
        }
        adapter.notifyDataSetChanged();
    }

    // ************* NOTE LIMIT & AD SHOW LOGIC *************
    private void checkLimitAndAddNote() {
        // ফ্রি ইউজাররা ৫টির বেশি নোট বানাতে পারবে না
        if (!isPremiumUser && originalNoteList.size() >= 5) {
            new AlertDialog.Builder(getContext())
                    .setTitle("Limit Reached")
                    .setMessage("Free users can create up to 5 notes.\n\nUpgrade to Premium for Unlimited Notes & No Ads!")
                    .setPositiveButton("Upgrade", (dialog, which) -> {
                        Toast.makeText(getContext(), "Payment System Coming Soon", Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        } else {
            // লিমিট ঠিক থাকলে অ্যাড দেখাবে এবং তারপর পেজে যাবে
            showAdAndCreateNote();
        }
    }

    private void showAdAndCreateNote() {
        if (!isPremiumUser && mInterstitialAd != null) {
            mInterstitialAd.show(getActivity());

            mInterstitialAd.setFullScreenContentCallback(new FullScreenContentCallback() {
                @Override
                public void onAdDismissedFullScreenContent() {
                    // ১. ইউজার অ্যাড কেটে দিলে নোট পেজে যাবে
                    startActivity(new Intent(getContext(), NoteBook.class));
                    mInterstitialAd = null;
                    loadInterstitialAd(); // পরের বারের জন্য আবার লোড
                }

                @Override
                public void onAdFailedToShowFullScreenContent(AdError adError) {
                    // ২. অ্যাড দেখাতে ফেইল করলে সরাসরি যাবে
                    startActivity(new Intent(getContext(), NoteBook.class));
                }
            });
        } else {
            // প্রিমিয়াম বা অ্যাড রেডি না থাকলে সরাসরি যাবে
            startActivity(new Intent(getContext(), NoteBook.class));
        }
    }

    // ************* SEARCH FILTER *************
    private void filterNotes(String text) {
        displayList.clear();
        if (text.isEmpty()) {
            prepareDisplayList(); // অ্যাড সহ দেখাবে
        } else {
            text = text.toLowerCase();
            for (HashMap<String, Object> item : originalNoteList) {
                String title = ((String) item.get("title")).toLowerCase();
                String body = ((String) item.get("body")).toLowerCase();
                Boolean isLocked = (Boolean) item.get("isLocked");
                if (isLocked == null) isLocked = false;

                if (title.contains(text) || (!isLocked && body.contains(text))) {
                    displayList.add(item);
                }
            }
            adapter.notifyDataSetChanged();
        }
    }

    private void checkEmptyState() {
        if (displayList.isEmpty()) {
            emptyStateLayout.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
        } else {
            emptyStateLayout.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
        }
    }

    // ************* MIXED ADAPTER (Notes + Ads) *************
    public class NoteAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private static final int TYPE_ITEM = 0;
        private static final int TYPE_AD = 1;
        List<Object> list;

        public NoteAdapter(List<Object> list) { this.list = list; }

        @Override
        public int getItemViewType(int position) {
            return (list.get(position) instanceof NativeAd) ? TYPE_AD : TYPE_ITEM;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            if (viewType == TYPE_AD) {
                View view = LayoutInflater.from(getContext()).inflate(R.layout.item_native_ad, parent, false);
                return new AdViewHolder(view);
            } else {
                View view = LayoutInflater.from(getContext()).inflate(R.layout.note_item, parent, false);
                return new NoteViewHolder(view);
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
                NoteViewHolder nHolder = (NoteViewHolder) holder;

                String id = (String) item.get("id");
                String title = (String) item.get("title");
                String body = (String) item.get("body");
                Boolean isLocked = (Boolean) item.get("isLocked");
                if (isLocked == null) isLocked = false;

                Object ts = item.get("timestamp");
                SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault());
                String timeStr = (ts != null) ? sdf.format(new Date((Long) ts)) : "";

                if (isLocked) {
                    nHolder.tTitle.setText("🔒 Locked Note");
                    nHolder.tBody.setText("********");
                    nHolder.tBody.setTextColor(getResources().getColor(R.color.text_secondary));
                } else {
                    nHolder.tTitle.setText(title);
                    nHolder.tBody.setText(body);
                }
                nHolder.tTime.setText(timeStr);

                boolean finalIsLocked = isLocked;
                nHolder.noteItem.setOnClickListener(v -> {
                    if (finalIsLocked) showPinDialog(id, title, body, "OPEN");
                    else openNote(id, title, body);
                });

                nHolder.notePopupMenu.setOnClickListener(v -> {
                    PopupMenu popupMenu = new PopupMenu(getContext(), nHolder.notePopupMenu);
                    popupMenu.getMenuInflater().inflate(R.menu.item_menu, popupMenu.getMenu());
                    MenuItem lockItem = popupMenu.getMenu().findItem(R.id.action_lock);
                    if(lockItem != null) lockItem.setTitle(finalIsLocked ? "Unlock Note" : "Lock Note");

                    popupMenu.setOnMenuItemClickListener(menuItem -> {
                        int menuId = menuItem.getItemId();
                        if (menuId == R.id.action_delete) {
                            firestore.collection("Users").document(currentUserId).collection("Notes").document(id).delete();
                        } else if (menuId == R.id.action_rename) {
                            if (finalIsLocked) showPinDialog(id, title, body, "OPEN");
                            else openNote(id, title, body);
                        } else if (menuId == R.id.action_lock) {
                            String pin = sharedPreferences.getString("APP_PIN", "");
                            if (pin.isEmpty()) {
                                Toast.makeText(getContext(), "Please set a PIN in Profile first!", Toast.LENGTH_SHORT).show();
                            } else {
                                if (finalIsLocked) showPinDialog(id, null, null, "UNLOCK");
                                else updateLockStatus(id, true);
                            }
                        }
                        return false;
                    });
                    popupMenu.show();
                });
            }
        }

        @Override public int getItemCount() { return list.size(); }

        class NoteViewHolder extends RecyclerView.ViewHolder {
            TextView tTitle, tBody, tTime;
            ImageView notePopupMenu;
            MaterialCardView noteItem;
            public NoteViewHolder(@NonNull View itemView) {
                super(itemView);
                tTitle = itemView.findViewById(R.id.tvNoteTitle);
                tBody = itemView.findViewById(R.id.tvNotebody);
                tTime = itemView.findViewById(R.id.tvnoteTime);
                notePopupMenu = itemView.findViewById(R.id.notePopupMenu); // XML ID: notePopupMenu
                noteItem = itemView.findViewById(R.id.noteItem);
            }
        }

        class AdViewHolder extends RecyclerView.ViewHolder {
            NativeAdView adView;
            public AdViewHolder(View v) { super(v); adView = v.findViewById(R.id.nativeAdView); }
        }

        private void populateNativeAdView(NativeAd nativeAd, NativeAdView adView) {
            adView.setHeadlineView(adView.findViewById(R.id.ad_headline));
            adView.setBodyView(adView.findViewById(R.id.ad_body));
            adView.setCallToActionView(adView.findViewById(R.id.ad_call_to_action));
            adView.setIconView(adView.findViewById(R.id.ad_app_icon));

            ((TextView) adView.getHeadlineView()).setText(nativeAd.getHeadline());

            if (nativeAd.getBody() == null) adView.getBodyView().setVisibility(View.INVISIBLE);
            else {
                adView.getBodyView().setVisibility(View.VISIBLE);
                ((TextView) adView.getBodyView()).setText(nativeAd.getBody());
            }

            if (nativeAd.getCallToAction() == null) adView.getCallToActionView().setVisibility(View.INVISIBLE);
            else {
                adView.getCallToActionView().setVisibility(View.VISIBLE);
                ((Button) adView.getCallToActionView()).setText(nativeAd.getCallToAction());
            }

            if (nativeAd.getIcon() == null) adView.getIconView().setVisibility(View.GONE);
            else {
                ((ImageView) adView.getIconView()).setImageDrawable(nativeAd.getIcon().getDrawable());
                adView.getIconView().setVisibility(View.VISIBLE);
            }
            adView.setNativeAd(nativeAd);
        }
    }

    // ************* HELPER METHODS *************
    private void openNote(String id, String title, String body) {
        Intent intent = new Intent(getContext(), NoteUpdateAndView.class);
        intent.putExtra("NOTE_ID", id);
        intent.putExtra("TITLE", title);
        intent.putExtra("BODY", body);
        startActivity(intent);
    }

    private void showPinDialog(String id, String title, String body, String type) {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle("Security Check");
        final EditText input = new EditText(getContext());
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setGravity(Gravity.CENTER);
        input.setMaxEms(4);
        builder.setView(input);
        builder.setPositiveButton("Confirm", (dialog, which) -> {
            String pin = input.getText().toString();
            String savedPin = sharedPreferences.getString("APP_PIN", "");
            if (pin.equals(savedPin)) {
                if (type.equals("OPEN")) openNote(id, title, body);
                else if (type.equals("UNLOCK")) updateLockStatus(id, false);
            } else {
                Toast.makeText(getContext(), "Wrong PIN!", Toast.LENGTH_SHORT).show();
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void updateLockStatus(String id, boolean lock) {
        firestore.collection("Users").document(currentUserId).collection("Notes").document(id)
                .update("isLocked", lock)
                .addOnSuccessListener(a -> Toast.makeText(getContext(), lock ? "Note Locked" : "Unlocked", Toast.LENGTH_SHORT).show());
    }
}