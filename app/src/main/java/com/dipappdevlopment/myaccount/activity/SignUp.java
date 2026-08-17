package com.dipappdevlopment.myaccount.activity;

import android.app.ProgressDialog;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.util.Patterns;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import com.dipappdevlopment.myaccount.R;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;
import java.util.Random;

public class SignUp extends AppCompatActivity {

    private TextInputEditText regName, regEmail, regPass;
    private MaterialButton btnSignUp;
    private MaterialCardView googleSignUpCard;
    private TextView tvLogin;
    private ProgressDialog progressDialog;
    private CredentialManager credentialManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sign_up);

        // Hooks
        regName = findViewById(R.id.regName);
        regEmail = findViewById(R.id.regEmail);
        regPass = findViewById(R.id.regPass);
        btnSignUp = findViewById(R.id.btnSignUp);
        googleSignUpCard = findViewById(R.id.googleSignUpCard);
        tvLogin = findViewById(R.id.tvLogin);

        credentialManager = CredentialManager.create(this);
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("অনুগ্রহ করে অপেক্ষা করুন...");

        // Login Link
        tvLogin.setOnClickListener(v -> finish());

        // Normal Email Sign Up
        btnSignUp.setOnClickListener(v -> {
            String name = regName.getText().toString().trim();
            String email = regEmail.getText().toString().trim();
            String pass = regPass.getText().toString().trim();

            if (name.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches() || pass.length() < 6) {
                Toast.makeText(this, "সব তথ্য সঠিকভাবে দিন (পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের)", Toast.LENGTH_SHORT).show();
                return;
            }
            sendOtpAndMove(name, email, pass, "");
        });

        // Google Sign Up
        googleSignUpCard.setOnClickListener(v -> googleAuth());
    }

    private void googleAuth() {
        GetSignInWithGoogleOption googleOption = new GetSignInWithGoogleOption.Builder(getString(R.string.GoogleLogin_Client_ID)).build();
        GetCredentialRequest request = new GetCredentialRequest.Builder().addCredentialOption(googleOption).build();

        credentialManager.getCredentialAsync(this, request, null, Runnable::run, new androidx.credentials.CredentialManagerCallback<GetCredentialResponse, androidx.credentials.exceptions.GetCredentialException>() {
            @Override
            public void onResult(GetCredentialResponse result) {
                try {
                    Credential credential = result.getCredential();
                    GoogleIdTokenCredential googleToken = GoogleIdTokenCredential.createFrom(credential.getData());

                    String name = googleToken.getDisplayName();
                    String email = googleToken.getId();
                    String profilePic = googleToken.getProfilePictureUri() != null ? googleToken.getProfilePictureUri().toString() : "";

                    // গুগল দিয়ে করলে ওটিপি পাঠিয়ে ভেরিফাই করা হবে
                    sendOtpAndMove(name, email, "GoogleUser@123", profilePic);
                } catch (Exception e) {
                    Log.e("GoogleAuth", "Error: " + e.getMessage());
                }
            }

            @Override
            public void onError(@NonNull androidx.credentials.exceptions.GetCredentialException e) {
                Toast.makeText(SignUp.this, "গুগল সাইন-আপ ব্যর্থ", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void sendOtpAndMove(String name, String email, String pass, String profilePic) {
        progressDialog.show();

        // ৬ ডিজিটের ওটিপি তৈরি
        String otp = String.valueOf(new Random().nextInt(899999) + 100000);

        // ইমেইল পাঠানোর টাস্ক
        String subject = "Verification Code for My Account";
        String message = "প্রিয় " + name + ",\n\nআপনার রেজিস্ট্রেশন কোডটি হলো: " + otp + "\nধন্যবাদ।";

        JavaMailAPI javaMailAPI = new JavaMailAPI(email, subject, message);
        javaMailAPI.execute();

        progressDialog.dismiss();

        // OtpVerifyActivity-তে ডাটা পাঠানো
        Intent intent = new Intent(SignUp.this, OtpVerifyActivity.class);
        intent.putExtra("otp", otp);
        intent.putExtra("name", name);
        intent.putExtra("email", email);
        intent.putExtra("pass", pass);
        intent.putExtra("profilePic", profilePic);
        startActivity(intent);
    }
}