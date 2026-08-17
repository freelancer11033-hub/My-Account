package com.dipappdevlopment.myaccount.fragment;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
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
import android.widget.PopupMenu;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.dipappdevlopment.myaccount.R;
import com.dipappdevlopment.myaccount.activity.TrangactionView;
import com.google.android.gms.ads.AdLoader;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.nativead.NativeAd;
import com.google.android.gms.ads.nativead.NativeAdView;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

import de.hdodenhof.circleimageview.CircleImageView;

public class Home_View extends Fragment {

    FirebaseAuth firebaseAuth;
    FirebaseFirestore firestore;
    String currentUserId;

    FloatingActionButton hvFloatingActionButton;
    RecyclerView hRecylerView;
    CircleImageView headerProfileImage;
    TextView tvUserNameHeader, tvNetBalance, tvTotalIn, tvTotalOut;

    // Data Lists
    List<Object> displayList = new ArrayList<>();
    List<HashMap<String, Object>> originalBookList = new ArrayList<>();
    HomeBookAdapter adapter;

    SharedPreferences sharedPreferences;

    // Ads & Premium
    NativeAd mNativeAd;
    InterstitialAd mInterstitialAd;
    boolean isPremiumUser = false;

    // Prefs Keys
    private static final String PREF_NAME = "UserPrefs";
    private static final String KEY_NAME = "userName";
    private static final String KEY_PHOTO = "userPhoto";
    private static final String KEY_PIN = "APP_PIN";
    private static final String KEY_CURRENCY = "CURRENCY_SYMBOL";

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View mView = inflater.inflate(R.layout.fragment_home__view, container, false);

        firebaseAuth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        sharedPreferences = getActivity().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);

        hvFloatingActionButton = mView.findViewById(R.id.hvFloatingActionButton);
        hRecylerView = mView.findViewById(R.id.hRecylerView);
        tvNetBalance = mView.findViewById(R.id.tvNetBalance);
        tvTotalIn = mView.findViewById(R.id.tvTotalIn);
        tvTotalOut = mView.findViewById(R.id.tvTotalOut);
        headerProfileImage = mView.findViewById(R.id.headerProfileImage);
        tvUserNameHeader = mView.findViewById(R.id.tvUserNameHeader);

        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user != null) {
            currentUserId = user.getUid();
            loadUserDataLocally();
            fetchUserDataFromFirestore();
        }

        hRecylerView.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new HomeBookAdapter(displayList);
        hRecylerView.setAdapter(adapter);

        // Check Premium & Load Data
        checkPremiumStatusAndLoad();

        hvFloatingActionButton.setOnClickListener(v -> checkLimitAndAddBook());

        return mView;
    }

    // ================== PREMIUM & ADS ==================

    private void checkPremiumStatusAndLoad() {
        if (currentUserId == null) return;

        firestore.collection("Users").document(currentUserId).get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.exists() && snapshot.contains("isPremium")) {
                        isPremiumUser = Boolean.TRUE.equals(snapshot.getBoolean("isPremium"));
                    }

                    if (!isPremiumUser) {
                        MobileAds.initialize(getContext(), status -> {});
                        loadNativeAd();
                        loadInterstitialAd();
                    }
                    loadBooksAndCalculateTotals();
                })
                .addOnFailureListener(e -> loadBooksAndCalculateTotals());
    }

    private void loadNativeAd() {
        AdLoader adLoader = new AdLoader.Builder(getContext(), getString(R.string.native_ad_unit_id))
                .forNativeAd(nativeAd -> {
                    mNativeAd = nativeAd;
                    prepareDisplayList();
                }).build();
        adLoader.loadAd(new AdRequest.Builder().build());
    }

    private void loadInterstitialAd() {
        AdRequest adRequest = new AdRequest.Builder().build();
        InterstitialAd.load(getContext(), getString(R.string.interstitial_ad_unit_id), adRequest,
                new InterstitialAdLoadCallback() {
                    @Override
                    public void onAdLoaded(@NonNull InterstitialAd interstitialAd) { mInterstitialAd = interstitialAd; }
                    @Override
                    public void onAdFailedToLoad(@NonNull LoadAdError loadAdError) { mInterstitialAd = null; }
                });
    }

    // ================== DATA & DASHBOARD ==================

    private void loadBooksAndCalculateTotals() {
        if (currentUserId == null) return;
        firestore.collection("Users").document(currentUserId).collection("Books")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .addSnapshotListener((value, error) -> {
                    if (error != null) return;
                    originalBookList.clear();
                    double globalTotalIn = 0, globalTotalOut = 0;

                    for (DocumentSnapshot doc : value.getDocuments()) {
                        HashMap<String, Object> map = new HashMap<>();
                        map.put("bookId", doc.getId());
                        map.put("bookName", doc.getString("bookName"));
                        map.put("timestamp", doc.get("timestamp"));
                        map.put("isLocked", doc.getBoolean("isLocked"));

                        Double in = doc.getDouble("totalIn");
                        Double out = doc.getDouble("totalOut");
                        double valIn = (in != null) ? in : 0.0;
                        double valOut = (out != null) ? out : 0.0;
                        globalTotalIn += valIn;
                        globalTotalOut += valOut;
                        map.put("totalIn", valIn);
                        map.put("totalOut", valOut);

                        originalBookList.add(map);
                    }
                    prepareDisplayList();
                    updateDashboard(globalTotalIn, globalTotalOut);
                });
    }

    private void prepareDisplayList() {
        displayList.clear();
        int count = 0;
        for (HashMap<String, Object> item : originalBookList) {
            displayList.add(item);
            count++;
            if (!isPremiumUser && mNativeAd != null && count % 4 == 0) {
                displayList.add(mNativeAd);
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void updateDashboard(double in, double out) {
        String symbol = sharedPreferences.getString(KEY_CURRENCY, "৳");
        double net = in - out;
        tvTotalIn.setText("+ " + symbol + " " + String.format("%.0f", in));
        tvTotalOut.setText("- " + symbol + " " + String.format("%.0f", out));
        tvNetBalance.setText(symbol + " " + String.format("%.0f", net));
    }

    // ================== OPERATIONS (ADD/OPEN) ==================

    private void checkLimitAndAddBook() {
        if (!isPremiumUser && originalBookList.size() >= 5) {
            showPremiumDialog();
        } else {
            showAddBookDialog();
        }
    }

    private void showPremiumDialog() {
        new AlertDialog.Builder(getContext()).setTitle("Limit Reached")
                .setMessage("Upgrade to Premium for Unlimited Books!")
                .setPositiveButton("Upgrade", (dialog, which) -> Toast.makeText(getContext(), "Coming Soon", Toast.LENGTH_SHORT).show())
                .setNegativeButton("Cancel", null).show();
    }

    private void showAddBookDialog() {
        final BottomSheetDialog bsDialog = new BottomSheetDialog(getContext());
        bsDialog.setContentView(R.layout.bottom_sheet_add_book_dialog);
        EditText enterBook = bsDialog.findViewById(R.id.Book_name);
        TextView saveBtn = bsDialog.findViewById(R.id.save_contact);

        if (saveBtn != null) {
            saveBtn.setOnClickListener(v -> {
                String bookName = enterBook.getText().toString().trim();
                if (!bookName.isEmpty()) {
                    saveBtn.setEnabled(false);
                    saveBtn.setText("Saving...");
                    saveBookToFirestore(bookName, bsDialog, saveBtn);
                }
            });
        }
        bsDialog.show();
    }

    private void saveBookToFirestore(String bookName, BottomSheetDialog dialog, TextView saveBtn) {
        Map<String, Object> bookData = new HashMap<>();
        bookData.put("bookName", bookName);
        bookData.put("timestamp", System.currentTimeMillis());
        bookData.put("totalIn", 0.00);
        bookData.put("totalOut", 0.00);
        bookData.put("isLocked", false);

        String newBookId = firestore.collection("Users").document(currentUserId).collection("Books").document().getId();
        firestore.collection("Users").document(currentUserId).collection("Books").document(newBookId).set(bookData);

        dialog.dismiss();
        showAdAndNavigate(newBookId, bookName);
    }

    private void showAdAndNavigate(String bookId, String bookName) {
        if (!isPremiumUser && mInterstitialAd != null) {
            mInterstitialAd.show(getActivity());
            mInterstitialAd.setFullScreenContentCallback(new FullScreenContentCallback() {
                @Override
                public void onAdDismissedFullScreenContent() {
                    openBook(bookId, bookName);
                    mInterstitialAd = null;
                    loadInterstitialAd();
                }
                @Override public void onAdFailedToShowFullScreenContent(AdError adError) { openBook(bookId, bookName); }
            });
        } else {
            openBook(bookId, bookName);
        }
    }

    private void openBook(String id, String name) {
        Intent intent = new Intent(getContext(), TrangactionView.class);
        intent.putExtra("BOOK_ID", id);
        intent.putExtra("BOOK_NAME", name);
        startActivity(intent);
    }

    // ================== HELPER METHODS ==================

    private void loadUserDataLocally() {
        String savedName = sharedPreferences.getString(KEY_NAME, "Your Book");
        String savedPhoto = sharedPreferences.getString(KEY_PHOTO, "");
        tvUserNameHeader.setText(savedName);
        if (!savedPhoto.isEmpty()) Glide.with(getContext()).load(savedPhoto).placeholder(R.drawable.ic_launcher_background).into(headerProfileImage);
    }

    private void fetchUserDataFromFirestore() {
        firestore.collection("Users").document(currentUserId).get().addOnSuccessListener(documentSnapshot -> {
            if (documentSnapshot.exists()) {
                String name = documentSnapshot.getString("name");
                String photoUrl = documentSnapshot.getString("profilePic");
                SharedPreferences.Editor editor = sharedPreferences.edit();
                if (name != null) {
                    tvUserNameHeader.setText("Hi, " + name);
                    editor.putString(KEY_NAME, "Hi, " + name);
                }
                if (photoUrl != null && !photoUrl.isEmpty()) {
                    Glide.with(getContext()).load(photoUrl).placeholder(R.drawable.ic_launcher_background).into(headerProfileImage);
                    editor.putString(KEY_PHOTO, photoUrl);
                }
                editor.apply();
            }
        });
    }

    private void showPinDialog(String id, String name, String type) {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle("Security Check");
        builder.setMessage("Enter PIN to continue");
        final EditText input = new EditText(getContext());
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setGravity(Gravity.CENTER);
        input.setMaxEms(4);
        builder.setView(input);
        builder.setPositiveButton("Confirm", (dialog, which) -> {
            String pin = input.getText().toString().trim();
            String savedPin = sharedPreferences.getString(KEY_PIN, "");
            if (pin.equals(savedPin)) {
                if (type.equals("OPEN")) showAdAndNavigate(id, name);
                else if (type.equals("UNLOCK")) updateLockStatus(id, false);
            } else Toast.makeText(getContext(), "Wrong PIN!", Toast.LENGTH_SHORT).show();
        });
        builder.setNegativeButton("Cancel", null).show();
    }

    private void showRenameDialog(String id, String oldName) {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle("Rename");
        final EditText input = new EditText(getContext());
        input.setText(oldName);
        builder.setView(input);
        builder.setPositiveButton("Update", (dialog, which) -> {
            firestore.collection("Users").document(currentUserId).collection("Books").document(id)
                    .update("bookName", input.getText().toString().trim());
        });
        builder.setNegativeButton("Cancel", null).show();
    }

    private void updateLockStatus(String id, boolean lock) {
        firestore.collection("Users").document(currentUserId).collection("Books").document(id)
                .update("isLocked", lock)
                .addOnSuccessListener(a -> Toast.makeText(getContext(), lock ? "Locked" : "Unlocked", Toast.LENGTH_SHORT).show());
    }

    // ================== ADAPTER CLASS ==================
    public class HomeBookAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private static final int TYPE_BOOK = 0;
        private static final int TYPE_AD = 1;
        List<Object> list;

        public HomeBookAdapter(List<Object> list) { this.list = list; }

        @Override
        public int getItemViewType(int position) {
            return (list.get(position) instanceof NativeAd) ? TYPE_AD : TYPE_BOOK;
        }

        @NonNull @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            if (viewType == TYPE_AD) {
                View view = LayoutInflater.from(getContext()).inflate(R.layout.item_native_ad, parent, false);
                return new AdViewHolder(view);
            } else {
                View hView = LayoutInflater.from(getContext()).inflate(R.layout.book_item_home, parent, false);
                return new BookViewHolder(hView);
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
                BookViewHolder bookHolder = (BookViewHolder) holder;
                String title = (String) item.get("bookName");
                String bookId = (String) item.get("bookId");
                Boolean isLocked = (Boolean) item.get("isLocked");
                if (isLocked == null) isLocked = false;

                Object ts = item.get("timestamp");
                long timestamp = (ts instanceof Long) ? (long) ts : 0;
                SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());
                String dateStr = (timestamp != 0) ? sdf.format(new Date(timestamp)) : "";

                bookHolder.tvHomeBookName.setText(title);
                bookHolder.tvHomeTime.setText("Created: " + dateStr);

                // --- First Letter Icon Logic ---
                if (title != null && !title.isEmpty()) {
                    bookHolder.tvFirstLetter.setText(title.substring(0, 1).toUpperCase());
                    int color = getMatColor(title);
                    GradientDrawable bg = (GradientDrawable) bookHolder.iconContainer.getBackground();
                    bg.setColor(color);
                }

                // --- Click Listeners ---
                boolean finalIsLocked = isLocked;
                bookHolder.bookItem.setOnClickListener(v -> {
                    if (finalIsLocked) showPinDialog(bookId, title, "OPEN");
                    else showAdAndNavigate(bookId, title);
                });

                bookHolder.homePopupMenu.setOnClickListener(v -> {
                    PopupMenu popupMenu = new PopupMenu(getContext(), bookHolder.homePopupMenu);
                    popupMenu.getMenuInflater().inflate(R.menu.book_popup_menu, popupMenu.getMenu());
                    MenuItem lockItem = popupMenu.getMenu().findItem(R.id.action_lock);
                    if(lockItem != null) lockItem.setTitle(finalIsLocked ? "Unlock Book" : "Lock Book");

                    popupMenu.setOnMenuItemClickListener(menuItem -> {
                        int id = menuItem.getItemId();
                        if (id == R.id.delete) {
                            firestore.collection("Users").document(currentUserId).collection("Books").document(bookId).delete();
                        } else if (id == R.id.action_rename) {
                            showRenameDialog(bookId, title);
                        } else if (id == R.id.action_lock) {
                            String pin = sharedPreferences.getString("APP_PIN", "");
                            if (pin.isEmpty()) Toast.makeText(getContext(), "Set PIN in Profile first!", Toast.LENGTH_SHORT).show();
                            else {
                                if (finalIsLocked) showPinDialog(bookId, null, "UNLOCK");
                                else updateLockStatus(bookId, true);
                            }
                        }
                        return false;
                    });
                    popupMenu.show();
                });
            }
        }

        @Override public int getItemCount() { return list.size(); }

        // --- Color Generator ---
        private int getMatColor(String typeColor) {
            int returnColor = Color.GRAY;
            int arrayId = getResources().getIdentifier("mdcolor_500", "array", getActivity().getPackageName());
            if (arrayId != 0) {
                int[] colors = getResources().getIntArray(arrayId);
                int index = Math.abs(typeColor.hashCode()) % colors.length;
                returnColor = colors[index];
            }
            return returnColor;
        }

        class BookViewHolder extends RecyclerView.ViewHolder {
            TextView tvHomeBookName, tvHomeTime, tvFirstLetter;
            ImageView homePopupMenu;
            MaterialCardView bookItem;
            RelativeLayout iconContainer;
            public BookViewHolder(@NonNull View itemView) {
                super(itemView);
                tvHomeBookName = itemView.findViewById(R.id.tvHomeBookName);
                tvHomeTime = itemView.findViewById(R.id.tvHomeTime);
                tvFirstLetter = itemView.findViewById(R.id.tvFirstLetter);
                iconContainer = itemView.findViewById(R.id.iconContainer);
                bookItem = itemView.findViewById(R.id.bookItem);
                homePopupMenu = itemView.findViewById(R.id.homePopupMenu);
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
            else { adView.getBodyView().setVisibility(View.VISIBLE); ((TextView) adView.getBodyView()).setText(nativeAd.getBody()); }
            if (nativeAd.getCallToAction() == null) adView.getCallToActionView().setVisibility(View.INVISIBLE);
            else { adView.getCallToActionView().setVisibility(View.VISIBLE); ((Button) adView.getCallToActionView()).setText(nativeAd.getCallToAction()); }
            if (nativeAd.getIcon() == null) adView.getIconView().setVisibility(View.GONE);
            else { ((ImageView) adView.getIconView()).setImageDrawable(nativeAd.getIcon().getDrawable()); adView.getIconView().setVisibility(View.VISIBLE); }
            adView.setNativeAd(nativeAd);
        }
    }
}