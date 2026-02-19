package com.dipappdevlopment.myaccount.activity;

import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat; // Color এর জন্য
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dipappdevlopment.myaccount.R;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.EventListener;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import javax.annotation.Nullable;

public class TrangactionView extends AppCompatActivity {

    // UI Components
    TextView toolBarText;
    RecyclerView tRecyclerView;
    MaterialButton cashInBtn, cashOutBtn;
    TextView cashInAmountTV, cashOutAmountTV, totalAmountTV;

    // Firebase
    FirebaseAuth mAuth;
    FirebaseFirestore firestore;
    String currentUserId;
    String currentBookId;
    String currentBookName;

    // Data List
    ArrayList<HashMap<String, Object>> transactionList = new ArrayList<>();
    TransactionAdapter adapter;

    // Dropdown Data
    String[] paymentMethods = {"Cash", "Online", "Bank", "Debit Card", "Credit Card", "Mobile Bank"};
    String[] categories = {"Salary", "Business", "Food", "Transport", "Shopping", "Bills", "Rent", "Health", "Others"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trangaction_view);

        // 1. Initialize Firebase
        mAuth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        if (mAuth.getCurrentUser() != null) {
            currentUserId = mAuth.getCurrentUser().getUid();
        }

        // 2. Get Data from Intent
        currentBookId = getIntent().getStringExtra("BOOK_ID");
        currentBookName = getIntent().getStringExtra("BOOK_NAME");

        if (currentBookId == null) {
            Toast.makeText(this, "Error: Book not found!", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // 3. Initialize UI
        initViews();

        // 4. Load Data
        loadTransactions();

        // 5. Button Listeners
        cashInBtn.setOnClickListener(v -> showAddDialog("INCOME"));
        cashOutBtn.setOnClickListener(v -> showAddDialog("EXPENSE"));

        /*
        // Back Button (Optional)
        View back = findViewById(R.id.backBtn); // যদি XML এ থাকে
        if(back != null) {
            back.setOnClickListener(v -> finish());
        }

         */
    }

    private void initViews() {
        toolBarText = findViewById(R.id.toolBarText);
        toolBarText.setText(currentBookName);

        tRecyclerView = findViewById(R.id.tRecylerView);
        tRecyclerView.setLayoutManager(new LinearLayoutManager(this));

        // XML এর আইডির সাথে মিল থাকতে হবে
        cashInBtn = findViewById(R.id.cashIn);
        cashOutBtn = findViewById(R.id.cashOut);

        cashInAmountTV = findViewById(R.id.cashInAmount);
        cashOutAmountTV = findViewById(R.id.cashOutAmount);
        totalAmountTV = findViewById(R.id.totalAmount);

        adapter = new TransactionAdapter(transactionList);
        tRecyclerView.setAdapter(adapter);
    }

    // ***************** LOAD DATA *****************
    private void loadTransactions() {
        firestore.collection("Users").document(currentUserId)
                .collection("Books").document(currentBookId)
                .collection("Transactions")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .addSnapshotListener(new EventListener<QuerySnapshot>() {
                    @Override
                    public void onEvent(@Nullable QuerySnapshot value, @Nullable FirebaseFirestoreException error) {
                        if (error != null) return;

                        transactionList.clear();
                        double totalIn = 0;
                        double totalOut = 0;

                        for (DocumentSnapshot doc : value.getDocuments()) {
                            HashMap<String, Object> map = new HashMap<>();
                            map.put("id", doc.getId());
                            map.put("amount", doc.getDouble("amount"));
                            map.put("reason", doc.getString("reason"));
                            map.put("type", doc.getString("type"));
                            map.put("payment", doc.getString("payment"));
                            map.put("category", doc.getString("category"));
                            map.put("timestamp", doc.get("timestamp"));

                            Double amount = doc.getDouble("amount");
                            String type = doc.getString("type");

                            if (amount != null && type != null) {
                                if (type.equals("INCOME")) {
                                    totalIn += amount;
                                } else {
                                    totalOut += amount;
                                }
                            }
                            transactionList.add(map);
                        }

                        adapter.notifyDataSetChanged();
                        updateSummaryCard(totalIn, totalOut);
                        updateBookParentTotals(totalIn, totalOut);
                    }
                });
    }

    private void updateSummaryCard(double in, double out) {
        double net = in - out;
        cashInAmountTV.setText("+ " + String.format("%.0f", in));
        cashOutAmountTV.setText("- " + String.format("%.0f", out));
        totalAmountTV.setText(String.format("%.0f", net));
    }

    private void updateBookParentTotals(double totalIn, double totalOut) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("totalIn", totalIn);
        updates.put("totalOut", totalOut);

        firestore.collection("Users").document(currentUserId)
                .collection("Books").document(currentBookId)
                .update(updates);
    }

    // ***************** SHOW ADD DIALOG (FIXED) *****************
    private void showAddDialog(String type) {
        BottomSheetDialog bsDialog = new BottomSheetDialog(this);
        bsDialog.setContentView(R.layout.bottom_sheet_tranjecteon);
        bsDialog.setCanceledOnTouchOutside(true);

        TextView heading = bsDialog.findViewById(R.id.heading);
        TextInputEditText edAmount = bsDialog.findViewById(R.id.edAmount);
        TextInputEditText edReason = bsDialog.findViewById(R.id.edReason);
        AutoCompleteTextView autoPayment = bsDialog.findViewById(R.id.autoCompleteTextView);
        AutoCompleteTextView autoCategory = bsDialog.findViewById(R.id.autoCompleteTextView2);
        MaterialButton saveBtn = bsDialog.findViewById(R.id.save);

        TextView tvAmount = bsDialog.findViewById(R.id.tvAmount);
        TextView tvReason = bsDialog.findViewById(R.id.tvReasony);

        // --- ডার্ক মোড এবং কালার ফিক্স ---
        edAmount.setTextColor(Color.BLACK);
        edReason.setTextColor(Color.BLACK);
        autoPayment.setTextColor(Color.BLACK);
        autoCategory.setTextColor(Color.BLACK);

        autoPayment.setDropDownBackgroundResource(android.R.color.white);
        autoCategory.setDropDownBackgroundResource(android.R.color.white);

        // --- ড্রপডাউন সেটআপ ---
        ArrayAdapter<String> payAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, paymentMethods);
        autoPayment.setAdapter(payAdapter);

        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, categories);
        autoCategory.setAdapter(catAdapter);

        // --- ক্লিক লিসেনার ---
        autoPayment.setOnClickListener(v -> autoPayment.showDropDown());
        autoCategory.setOnClickListener(v -> autoCategory.showDropDown());

        autoPayment.setOnFocusChangeListener((v, hasFocus) -> { if(hasFocus) autoPayment.showDropDown(); });
        autoCategory.setOnFocusChangeListener((v, hasFocus) -> { if(hasFocus) autoCategory.showDropDown(); });

        autoPayment.setInputType(InputType.TYPE_NULL);
        autoCategory.setInputType(InputType.TYPE_NULL);

        if (type.equals("INCOME")) {
            heading.setText("Add Income (+)");
            heading.setTextColor(ContextCompat.getColor(this, R.color.green_income));
        } else {
            heading.setText("Add Expense (-)");
            heading.setTextColor(ContextCompat.getColor(this, R.color.red_expense));
        }

        bsDialog.show();

        saveBtn.setOnClickListener(v -> {
            String amountStr = edAmount.getText().toString();
            String reason = edReason.getText().toString();
            String payment = autoPayment.getText().toString();
            String category = autoCategory.getText().toString();

            if (TextUtils.isEmpty(amountStr)) {
                tvAmount.setVisibility(View.VISIBLE);
                tvAmount.setText("Amount is required");
                return;
            }
            if (TextUtils.isEmpty(reason)) {
                tvReason.setVisibility(View.VISIBLE);
                tvReason.setText("Reason is required");
                return;
            }

            saveBtn.setEnabled(false);
            saveBtn.setText("Saving...");

            double amount = Double.parseDouble(amountStr);
            saveTransactionToFirestore(amount, reason, payment, category, type, bsDialog, saveBtn);
        });
    }

    private void saveTransactionToFirestore(double amount, String reason, String pay, String cat, String type, BottomSheetDialog dialog, MaterialButton saveBtn) {
        Map<String, Object> transMap = new HashMap<>();
        transMap.put("amount", amount);
        transMap.put("reason", reason);
        transMap.put("payment", pay);
        transMap.put("category", cat);
        transMap.put("type", type);
        transMap.put("timestamp", System.currentTimeMillis());

        firestore.collection("Users").document(currentUserId)
                .collection("Books").document(currentBookId)
                .collection("Transactions")
                .add(transMap)
                .addOnSuccessListener(documentReference -> {
                    Toast.makeText(TrangactionView.this, "Saved Successfully", Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(TrangactionView.this, "Failed to save", Toast.LENGTH_SHORT).show();
                    saveBtn.setEnabled(true);
                    saveBtn.setText("Save");
                });
    }

    // ***************** ADAPTER *****************
    public class TransactionAdapter extends RecyclerView.Adapter<TransactionAdapter.ViewHolder> {
        ArrayList<HashMap<String, Object>> list;

        public TransactionAdapter(ArrayList<HashMap<String, Object>> list) {
            this.list = list;
        }

        public class ViewHolder extends RecyclerView.ViewHolder {
            TextView cIReason, cashInAmount, itemPayment, itemCatgary, itemTime;
            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                cIReason = itemView.findViewById(R.id.cIReason);
                cashInAmount = itemView.findViewById(R.id.cashInAmount);
                itemPayment = itemView.findViewById(R.id.itemPayment);
                itemCatgary = itemView.findViewById(R.id.itemCatgary);
                itemTime = itemView.findViewById(R.id.itemTime);
            }
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.tranjection_cashin_item, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            HashMap<String, Object> item = list.get(position);

            String reason = (String) item.get("reason");
            Double amount = (Double) item.get("amount");
            String type = (String) item.get("type");
            String payment = (String) item.get("payment");
            String category = (String) item.get("category");
            Long timestamp = (Long) item.get("timestamp");

            SimpleDateFormat sdf = new SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault());
            String dateStr = (timestamp != null) ? sdf.format(new Date(timestamp)) : "";

            holder.cIReason.setText(reason);
            holder.itemPayment.setText(payment != null && !payment.isEmpty() ? payment : "Cash");
            holder.itemCatgary.setText(category != null && !category.isEmpty() ? category : "General");
            holder.itemTime.setText(dateStr);

            if ("INCOME".equals(type)) {
                holder.cashInAmount.setText("+ " + String.format("%.0f", amount));
                holder.cashInAmount.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.green_income));
            } else {
                holder.cashInAmount.setText("- " + String.format("%.0f", amount));
                holder.cashInAmount.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.red_expense));
            }
        }

        @Override
        public int getItemCount() {
            return list.size();
        }
    }
}