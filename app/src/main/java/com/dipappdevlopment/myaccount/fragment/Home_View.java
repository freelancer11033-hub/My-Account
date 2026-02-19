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
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.dipappdevlopment.myaccount.R;
import com.dipappdevlopment.myaccount.activity.TrangactionView;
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

import de.hdodenhof.circleimageview.CircleImageView;

public class Home_View extends Fragment {

    FirebaseAuth firebaseAuth;
    FirebaseFirestore firestore;
    String currentUserId;

    FloatingActionButton hvFloatingActionButton;
    RecyclerView hRecylerView;
    CircleImageView headerProfileImage;
    TextView tvUserNameHeader, tvNetBalance, tvTotalIn, tvTotalOut;

    // Data Lists (Mixed for Ads & Books)
    List<Object> displayList = new ArrayList<>();
    List<HashMap<String, Object>> originalBookList = new ArrayList<>();
    HomeBookAdapter adapter;

    SharedPreferences sharedPreferences;

    // AdMob & Premium Logic
    NativeAd mNativeAd; // List এর জন্য
    InterstitialAd mInterstitialAd; // Book Open এর জন্য
    boolean isPremiumUser = false;

    // SharedPreferences Constants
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

        // 1. Premium Check & Ad Load
        checkPremiumStatusAndLoad();

        // 2. Add Book Button (Limit Check included)
        hvFloatingActionButton.setOnClickListener(v -> checkLimitAndAddBook());

        return mView;
    }

    // ================== PREMIUM & AD LOADING ==================
    private void checkPremiumStatusAndLoad() {
        if (currentUserId == null) return;

        firestore.collection("Users").document(currentUserId).get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.exists() && snapshot.contains("isPremium")) {
                        isPremiumUser = Boolean.TRUE.equals(snapshot.getBoolean("isPremium"));
                    }

                    // ফ্রি ইউজার হলে অ্যাড লোড করো
                    if (!isPremiumUser) {
                        MobileAds.initialize(getContext(), status -> {});
                        loadNativeAd(); // লিস্টের জন্য
                        loadInterstitialAd(); // বই ওপেন করার জন্য
                    }

                    loadBooksAndCalculateTotals();
                })
                .addOnFailureListener(e -> loadBooksAndCalculateTotals());
    }

    private void loadNativeAd() {
        // Test ID (Replace in Release)
        AdLoader adLoader = new AdLoader.Builder(getContext(), getString(R.string.native_ad_unit_id))
                .forNativeAd(nativeAd -> {
                    mNativeAd = nativeAd;
                    prepareDisplayList();
                })
                .build();
        adLoader.loadAd(new AdRequest.Builder().build());
    }

    private void loadInterstitialAd() {
        AdRequest adRequest = new AdRequest.Builder().build();
        // Test ID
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

    // ================== DATA LOADING & DASHBOARD ==================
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

    // ================== BOOK CREATION (LIMIT 5) ==================
    private void checkLimitAndAddBook() {
        if (!isPremiumUser && originalBookList.size() >= 5) {
            showPremiumDialog();
        } else {
            showAddBookDialog();
        }
    }

    private void showPremiumDialog() {
        new AlertDialog.Builder(getContext())
                .setTitle("Limit Reached")
                .setMessage("Free users can create up to 5 books.\n\nUpgrade to Premium for Unlimited Books & No Ads!")
                .setPositiveButton("Upgrade", (dialog, which) -> {
                    Toast.makeText(getContext(), "Payment System Coming Soon!", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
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

        firestore.collection("Users").document(currentUserId).collection("Books").document(newBookId)
                .set(bookData)
                .addOnSuccessListener(aVoid -> {
                    // Success callback
                });

        dialog.dismiss();
        showAdAndNavigate(newBookId, bookName);
    }

    // ================== BOOK OPENING & AD LOGIC ==================
    private void showAdAndNavigate(String bookId, String bookName) {
        // নতুন বই তৈরি হলে এই মেথড কল হয়
        // অথবা বই ওপেন করার সময় showAdAndOpenBook কল হয় (নিচে আছে)
        // দুই ক্ষেত্রেই লজিক একই, তাই একই মেথড ব্যবহার করা হলো।
        showAdAndOpenBook(bookId, bookName);
    }

    private void showAdAndOpenBook(String bookId, String bookName) {
        if (!isPremiumUser && mInterstitialAd != null) {
            mInterstitialAd.show(getActivity());

            mInterstitialAd.setFullScreenContentCallback(new FullScreenContentCallback() {
                @Override
                public void onAdDismissedFullScreenContent() {
                    openBook(bookId, bookName);
                    mInterstitialAd = null;
                    loadInterstitialAd();
                }

                @Override
                public void onAdFailedToShowFullScreenContent(AdError adError) {
                    openBook(bookId, bookName);
                }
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

    // ================== HELPER METHODS (User Data, Pin, Rename) ==================
    private void loadUserDataLocally() {
        String savedName = sharedPreferences.getString(KEY_NAME, "Your Book");
        String savedPhoto = sharedPreferences.getString(KEY_PHOTO, "");
        tvUserNameHeader.setText(savedName);
        if (!savedPhoto.isEmpty()) {
            Glide.with(getContext()).load(savedPhoto).placeholder(R.drawable.ic_launcher_background).into(headerProfileImage);
        }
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
            String enteredPin = input.getText().toString().trim();
            String savedPin = sharedPreferences.getString(KEY_PIN, "");

            if (enteredPin.equals(savedPin)) {
                if (type.equals("OPEN")) {
                    showAdAndOpenBook(id, name);
                } else if (type.equals("UNLOCK")) {
                    updateLockStatus(id, false, "Books");
                }
            } else {
                Toast.makeText(getContext(), "Wrong PIN!", Toast.LENGTH_SHORT).show();
            }
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showRenameDialog(String id, String oldName) {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle("Rename Book");

        final EditText input = new EditText(getContext());
        input.setText(oldName);
        input.setHint("Enter new name");
        builder.setView(input);

        builder.setPositiveButton("Update", (dialog, which) -> {
            String newName = input.getText().toString().trim();
            if (!newName.isEmpty()) {
                firestore.collection("Users").document(currentUserId)
                        .collection("Books").document(id)
                        .update("bookName", newName)
                        .addOnSuccessListener(aVoid -> Toast.makeText(getContext(), "Renamed Successfully", Toast.LENGTH_SHORT).show());
            }
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void updateLockStatus(String id, boolean lock, String collection) {
        firestore.collection("Users").document(currentUserId)
                .collection(collection).document(id)
                .update("isLocked", lock)
                .addOnSuccessListener(a -> {
                    String msg = lock ? "Locked Successfully" : "Unlocked Successfully";
                    Toast.makeText(getContext(), msg, Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> Toast.makeText(getContext(), "Failed to update lock", Toast.LENGTH_SHORT).show());
    }

    // ================== ADAPTER CLASS ==================
    public class HomeBookAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private static final int TYPE_BOOK = 0;
        private static final int TYPE_AD = 1;
        List<Object> list;

        public HomeBookAdapter(List<Object> list) { this.list = list; }

        @Override
        public int getItemViewType(int position) {
            if (list.get(position) instanceof NativeAd) return TYPE_AD;
            return TYPE_BOOK;
        }

        @NonNull
        @Override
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

                SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());
                Object ts = item.get("timestamp");
                String dateStr = (ts != null) ? sdf.format(new Date((Long) ts)) : "";

                bookHolder.tvHomeBookName.setText(title);
                bookHolder.tvHomeTime.setText("Created: " + dateStr);

                // Lock Icon Logic (XML এ আইডি থাকলে আনকমেন্ট কর5ুন)
                // if (isLocked) bookHolder.ivLockStatus.setVisibility(View.VISIBLE);
                // else bookHolder.ivLockStatus.setVisibility(View.GONE);

                boolean finalIsLocked = isLocked;
                bookHolder.bookItem.setOnClickListener(v -> {
                    if (finalIsLocked) showPinDialog(bookId, title, "OPEN");
                    else showAdAndOpenBook(bookId, title); // Interstitial Ad Logic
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
                            if (pin.isEmpty()) {
                                Toast.makeText(getContext(), "Set PIN in Profile first!", Toast.LENGTH_SHORT).show();
                            } else {
                                if (finalIsLocked) showPinDialog(bookId, null, "UNLOCK");
                                else updateLockStatus(bookId, true, "Books");
                            }
                        }
                        return false;
                    });
                    popupMenu.show();
                });
            }
        }

        @Override public int getItemCount() { return list.size(); }

        class BookViewHolder extends RecyclerView.ViewHolder {
            TextView tvHomeBookName, tvHomeTime;
            ImageView homePopupMenu, ivLockStatus;
            MaterialCardView bookItem;
            public BookViewHolder(@NonNull View itemView) {
                super(itemView);
                tvHomeBookName = itemView.findViewById(R.id.tvHomeBookName);
                tvHomeTime = itemView.findViewById(R.id.tvHomeTime);
                bookItem = itemView.findViewById(R.id.bookItem);
                homePopupMenu = itemView.findViewById(R.id.homePopupMenu);
                //ivLockStatus = itemView.findViewById(R.id.ivLockStatus); // Make sure XML has this ID
            }
        }

        class AdViewHolder extends RecyclerView.ViewHolder {
            NativeAdView adView;
            public AdViewHolder(@NonNull View itemView) {
                super(itemView);
                adView = itemView.findViewById(R.id.nativeAdView);
            }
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
}