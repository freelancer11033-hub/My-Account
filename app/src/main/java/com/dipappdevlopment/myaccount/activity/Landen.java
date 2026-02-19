package com.dipappdevlopment.myaccount.activity;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AutoCompleteTextView;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dipappdevlopment.myaccount.Databasehelper;
import com.dipappdevlopment.myaccount.R;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.zip.Inflater;

public class Landen extends AppCompatActivity {

    ImageView back, more;
    TextView toolBarText;
    RecyclerView tRecyclerView;
    TextView cashIn, cashOut, cashInAmount, cashOutAmount, totalAmount, tvAmount, tvReasony,
            tvPayment, tvCategory, save, heading;

    public static String tid = "";
    public static String tToolBarTitle = "";
    public static String cInAmount ="";
    public static String cInReson ="";
    public static String id ="";

    TextInputEditText edAmount,edReason;

    HashMap< String, String > hashMap = new HashMap<>();
    ArrayList<HashMap< String, String >> arrayList = new ArrayList<>();

    Databasehelper databasehelper;

    String[] payment = {"Cash","Online", "Bank", "Debit Card","Credit Card"};
    String[] Category = {"Sale", "Buy", "Salary", "Bonus", "Income From Rent", "Profit", "Deposit", "Rent", "Bills", "Helth"};
    AutoCompleteTextView autoCompleteTextView, autoCompleteTextView1;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_landen);





        cashInAmount = findViewById(R.id.cashInAmount);
        tRecyclerView = findViewById(R.id.tRecylerView);

        Adapter adapter = new Adapter();
        tRecyclerView.setAdapter(adapter);
        tRecyclerView.setLayoutManager(new LinearLayoutManager(Landen.this));


        cashInAmount.setText(cInAmount);



    }

    public class Adapter extends RecyclerView.Adapter <Adapter.mHolder>{

        public class mHolder extends RecyclerView.ViewHolder {
            TextView cIReason, cashInAmount,itemPayment, itemCatgary,itemTime;
            public mHolder(@NonNull View itemView) {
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
        public mHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {

            LayoutInflater layoutInflater = getLayoutInflater();
            View view = layoutInflater.inflate(R.layout.tranjection_cashin_item, parent, false);
            return new mHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull mHolder holder, int position) {

            holder.cIReason.setText(cInReson);





        }

        @Override
        public int getItemCount() {
            return 100;
        }


    }

}