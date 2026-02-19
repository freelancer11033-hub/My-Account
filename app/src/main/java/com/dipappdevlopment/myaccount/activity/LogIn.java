package com.dipappdevlopment.myaccount.activity;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;

import com.dipappdevlopment.myaccount.R;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;

public class LogIn extends AppCompatActivity {

    TextInputEditText loginEmail, loginPass;
    MaterialButton btnLogin;
    MaterialCardView googleLoginCard;
    TextView tvSignUp;

    FirebaseAuth mAuth;
    FirebaseFirestore firestore;
    CredentialManager credentialManager;
    GetCredentialRequest requests;

    @Override
    protected void onStart() {
        super.onStart();
        // ইউজার আগে থেকে লগইন করা থাকলে সরাসরি মেইন অ্যাক্টিভিটিতে যাবে
        if (mAuth.getCurrentUser() != null) {
            goToMainActivity();
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_log_in);

        // UI হুকস
        loginEmail = findViewById(R.id.loginEmail);
        loginPass = findViewById(R.id.loginPass);
        btnLogin = findViewById(R.id.btnLogin);
        googleLoginCard = findViewById(R.id.googleLoginCard);
        tvSignUp = findViewById(R.id.tvSignUp);

        // ফায়ারবেস ও ক্রেডেনশিয়াল ম্যানেজার সেটআপ
        mAuth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        credentialManager = CredentialManager.create(this);

        // গুগলের অপশন সেটআপ (Strings.xml এ সঠিক Web Client ID থাকতে হবে)
        GetSignInWithGoogleOption googleOption = new GetSignInWithGoogleOption.Builder(getString(R.string.GoogleLogin_Client_ID))
                .build();

        requests = new GetCredentialRequest.Builder()
                .addCredentialOption(googleOption)
                .build();

        // রেজিস্ট্রেশন পেজে যাওয়ার বাটন
        tvSignUp.setOnClickListener(v -> startActivity(new Intent(LogIn.this, SignUp.class)));

        // সাধারণ ইমেইল পাসওয়ার্ড লগইন
        btnLogin.setOnClickListener(v -> {
            String email = loginEmail.getText().toString().trim();
            String pass = loginPass.getText().toString().trim();

            if (email.isEmpty() || pass.isEmpty()) {
                Toast.makeText(LogIn.this, "ইমেইল এবং পাসওয়ার্ড দিন", Toast.LENGTH_SHORT).show();
                return;
            }

            btnLogin.setEnabled(false);
            btnLogin.setText("অপেক্ষা করুন...");

            mAuth.signInWithEmailAndPassword(email, pass)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            goToMainActivity();
                        } else {
                            btnLogin.setEnabled(true);
                            btnLogin.setText("Log In");
                            Toast.makeText(LogIn.this, "লগইন ব্যর্থ হয়েছে: " + task.getException().getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    });
        });

        // গুগল লগইন বাটন
        googleLoginCard.setOnClickListener(v -> requestGoogleLogin());
    }

    // ১. গুগলের পপ-আপ শো করা
    private void requestGoogleLogin() {
        credentialManager.getCredentialAsync(LogIn.this, requests, null, Runnable::run, new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
            @Override
            public void onResult(GetCredentialResponse getCredentialResponse) {
                try {
                    Credential credential = getCredentialResponse.getCredential();
                    GoogleIdTokenCredential idTokenCredential = GoogleIdTokenCredential.createFrom(credential.getData());
                    String idToken = idTokenCredential.getIdToken();

                    // টোকেন পাওয়ার পর ফায়ারবেসে পাঠানো
                    firebaseAuthWithGoogle(idToken);
                } catch (Exception e) {
                    Log.e("GoogleLogin", "Error", e);
                    Toast.makeText(LogIn.this, "গুগল অথেন্টিকেশন এরর", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onError(@NonNull GetCredentialException e) {
                Toast.makeText(LogIn.this, "লগইন বাতিল করা হয়েছে", Toast.LENGTH_SHORT).show();
            }
        });
    }

    // ২. ফায়ারবেসে অথেন্টিকেশন করা
    private void firebaseAuthWithGoogle(String idToken) {
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        mAuth.signInWithCredential(credential)
                .addOnSuccessListener(authResult -> {
                    // সফল হলে ইউজার ডাটা সেভ করব
                    FirebaseUser user = mAuth.getCurrentUser();
                    saveGoogleUserToFirestore(user);
                })
                .addOnFailureListener(e -> Toast.makeText(LogIn.this, "ফায়ারবেস লগইন ব্যর্থ", Toast.LENGTH_SHORT).show());
    }

    // ৩. Firestore এ নাম, ইমেইল এবং ছবি সেভ করা
    private void saveGoogleUserToFirestore(FirebaseUser user) {
        if (user != null) {
            Map<String, Object> userData = new HashMap<>();

            // গুগল থেকে আসা তথ্যগুলো নেওয়া হচ্ছে
            userData.put("name", user.getDisplayName());
            userData.put("email", user.getEmail());
            userData.put("uid", user.getUid());

            // গুগল অ্যাকাউন্টের ছবির লিংক নেওয়া হচ্ছে
            // যদি ছবি না থাকে তবে ফাঁকা স্ট্রিং যাবে
            String photoUrl = user.getPhotoUrl() != null ? user.getPhotoUrl().toString() : "";

            // ছবির রেজোলিউশন বাড়ানোর জন্য ট্রিক (অপশনাল)
            // photoUrl = photoUrl.replace("s96-c", "s400-c");

            userData.put("profilePic", photoUrl);

            // SetOptions.merge() ব্যবহার করায় পুরনো ডাটা (যেমন নোটস) মুছবে না
            firestore.collection("Users").document(user.getUid())
                    .set(userData, SetOptions.merge())
                    .addOnSuccessListener(unused -> goToMainActivity())
                    .addOnFailureListener(e -> {
                        // ডাটাবেসে সেভ না হলেও অ্যাপ যেন আটকে না থাকে
                        goToMainActivity();
                    });
        }
    }

    // ৪. মেইন অ্যাক্টিভিটিতে যাওয়া
    private void goToMainActivity() {
        Intent intent = new Intent(LogIn.this, MainActivity.class);
        // ব্যাক বাটন চাপলে যাতে আবার লগইন পেজে না আসে
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}