package com.dipappdevlopment.myaccount.activity;

import android.app.ProgressDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.dipappdevlopment.myaccount.R;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public class OtpVerifyActivity extends AppCompatActivity {

    private EditText[] otpFields;
    private TextView tvEmailInfo, tvTimer;
    private MaterialButton btnVerify, btnResend;
    private String sentOtp, name, email, pass, profilePic;
    private ProgressDialog progressDialog;
    private CountDownTimer countDownTimer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_otp_verify);

        // Data from Intent
        sentOtp = getIntent().getStringExtra("otp");
        name = getIntent().getStringExtra("name");
        email = getIntent().getStringExtra("email");
        pass = getIntent().getStringExtra("pass");
        profilePic = getIntent().getStringExtra("profilePic");

        // Hooks
        tvEmailInfo = findViewById(R.id.tvEmailInfo);
        tvTimer = findViewById(R.id.tvTimer);
        btnVerify = findViewById(R.id.btnVerify);
        btnResend = findViewById(R.id.btnResend);
        tvEmailInfo.setText("Code sent to: " + email);

        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("অ্যাকাউন্ট ভেরিফাই হচ্ছে...");

        otpFields = new EditText[]{
                findViewById(R.id.otp1), findViewById(R.id.otp2),
                findViewById(R.id.otp3), findViewById(R.id.otp4),
                findViewById(R.id.otp5), findViewById(R.id.otp6)
        };

        setupOtpLogic();
        startTimer(); // টাইমার শুরু

        btnVerify.setOnClickListener(v -> {
            StringBuilder typedOtp = new StringBuilder();
            for (EditText et : otpFields) typedOtp.append(et.getText().toString());

            if (typedOtp.toString().equals(sentOtp)) {
                registerUser();
            } else {
                Toast.makeText(this, "ভুল ওটিপি কোড!", Toast.LENGTH_SHORT).show();
            }
        });

        // রিসেন্ড বাটন ক্লিক লজিক
        btnResend.setOnClickListener(v -> {
            resendOtpEmail();
        });
    }

    private void startTimer() {
        btnResend.setEnabled(false); // টাইমার চলাকালীন বাটন বন্ধ থাকবে
        countDownTimer = new CountDownTimer(60000, 1000) { // ৬০ সেকেন্ড
            @Override
            public void onTick(long millisUntilFinished) {
                tvTimer.setText("আবার পাঠানো যাবে: " + millisUntilFinished / 1000 + "s");
            }

            @Override
            public void onFinish() {
                tvTimer.setText("আপনি এখন কোডটি রিসেন্ড করতে পারেন");
                btnResend.setEnabled(true); // বাটন চালু হবে
            }
        }.start();
    }

    private void resendOtpEmail() {
        // নতুন ওটিপি তৈরি
        sentOtp = String.valueOf(new Random().nextInt(899999) + 100000);

        String subject = "New Verification Code";
        String message = "আপনার নতুন ওটিপি কোডটি হলো: " + sentOtp;

        JavaMailAPI javaMailAPI = new JavaMailAPI(email, subject, message);
        javaMailAPI.execute();

        Toast.makeText(this, "নতুন ওটিপি পাঠানো হয়েছে", Toast.LENGTH_SHORT).show();
        startTimer(); // টাইমার রিসেট
    }

    private void setupOtpLogic() {
        for (int i = 0; i < 6; i++) {
            final int index = i;
            otpFields[i].addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    if (s.length() == 1 && index < 5) otpFields[index + 1].requestFocus();
                }
            });

            otpFields[i].setOnKeyListener((v, keyCode, event) -> {
                if (keyCode == KeyEvent.KEYCODE_DEL && event.getAction() == KeyEvent.ACTION_DOWN) {
                    if (otpFields[index].getText().length() == 0 && index > 0) {
                        otpFields[index - 1].requestFocus();
                    }
                }
                return false;
            });
        }
    }

    private void registerUser() {
        progressDialog.show();
        FirebaseAuth mAuth = FirebaseAuth.getInstance();
        mAuth.createUserWithEmailAndPassword(email, pass).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                String uid = mAuth.getUid();
                Map<String, Object> user = new HashMap<>();
                user.put("name", name);
                user.put("email", email);
                user.put("uid", uid);
                user.put("profilePic", profilePic);

                FirebaseFirestore.getInstance().collection("Users").document(uid)
                        .set(user).addOnSuccessListener(unused -> {
                            progressDialog.dismiss();
                            startActivity(new Intent(this, MainActivity.class));
                            finishAffinity();

                        });
            } else {
                progressDialog.dismiss();
                Toast.makeText(this, "Error: " + task.getException().getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (countDownTimer != null) countDownTimer.cancel();
    }
}