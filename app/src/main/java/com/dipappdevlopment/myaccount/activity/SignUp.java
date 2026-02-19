package com.dipappdevlopment.myaccount.activity;

import android.app.ProgressDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.dipappdevlopment.myaccount.R;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.google.firebase.storage.UploadTask;

import java.util.HashMap;
import java.util.Map;

import de.hdodenhof.circleimageview.CircleImageView;

public class SignUp extends AppCompatActivity {

    TextInputEditText regName, regEmail, regPass;
    MaterialButton btnSignUp;
    TextView tvLogin;
    CircleImageView profileImage;

    FirebaseAuth mAuth;
    FirebaseFirestore firestore;
    FirebaseStorage firebaseStorage;

    Uri imageUri; // ছবি রাখার জন্য
    ProgressDialog progressDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sign_up);

        // Hooks
        regName = findViewById(R.id.regName);
        regEmail = findViewById(R.id.regEmail);
        regPass = findViewById(R.id.regPass);
        btnSignUp = findViewById(R.id.btnSignUp);
        tvLogin = findViewById(R.id.tvLogin);
        profileImage = findViewById(R.id.profileImage);

        // Firebase Init
        mAuth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        firebaseStorage = FirebaseStorage.getInstance();

        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Creating Account...");
        progressDialog.setCancelable(false);

        // ১. ছবি সিলেক্ট করার লজিক
        profileImage.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent();
                intent.setAction(Intent.ACTION_GET_CONTENT);
                intent.setType("image/*");
                startActivityForResult(intent, 100);
            }
        });

        tvLogin.setOnClickListener(v -> {
            startActivity(new Intent(SignUp.this, LogIn.class));
            finish();
        });

        // ২. সাইন আপ বাটন ক্লিক
        btnSignUp.setOnClickListener(v -> {
            String name = regName.getText().toString().trim();
            String email = regEmail.getText().toString().trim();
            String pass = regPass.getText().toString().trim();

            if (name.isEmpty() || email.isEmpty() || pass.isEmpty()) {
                Toast.makeText(SignUp.this, "Please fill all fields", Toast.LENGTH_SHORT).show();
                return;
            }
            if (pass.length() < 6) {
                Toast.makeText(SignUp.this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show();
                return;
            }

            createAccount(email, pass, name);
        });
    }

    // ৩. গ্যালারি থেকে ছবি আসার পর সেট করা
    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 100 && resultCode == RESULT_OK && data != null) {
            imageUri = data.getData();
            profileImage.setImageURI(imageUri); // প্রিভিউ দেখানো
        }
    }

    // ৪. অ্যাকাউন্ট তৈরি করা
    private void createAccount(String email, String pass, String name) {
        progressDialog.show();

        mAuth.createUserWithEmailAndPassword(email, pass)
                .addOnCompleteListener(new OnCompleteListener<AuthResult>() {
                    @Override
                    public void onComplete(@NonNull Task<AuthResult> task) {
                        if (task.isSuccessful()) {
                            // অ্যাকাউন্ট তৈরি হয়েছে, এখন ছবি আপলোড করব
                            uploadImageAndSaveData(name);
                        } else {
                            progressDialog.dismiss();
                            Toast.makeText(SignUp.this, "Error: " + task.getException().getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }

    // ৫. ছবি আপলোড এবং ডাটা সেভ
    private void uploadImageAndSaveData(String name) {
        FirebaseUser user = mAuth.getCurrentUser();
        String uid = user.getUid();

        if (imageUri != null) {
            // যদি ইউজার ছবি সিলেক্ট করে থাকে
            StorageReference storageRef = firebaseStorage.getReference().child("Profile_Images").child(uid);

            storageRef.putFile(imageUri).addOnSuccessListener(new OnSuccessListener<UploadTask.TaskSnapshot>() {
                @Override
                public void onSuccess(UploadTask.TaskSnapshot taskSnapshot) {
                    // ইমেজের ডাউনলোড লিংক নেওয়া
                    storageRef.getDownloadUrl().addOnSuccessListener(new OnSuccessListener<Uri>() {
                        @Override
                        public void onSuccess(Uri uri) {
                            String imageUrl = uri.toString();
                            saveToFirestore(uid, name, user.getEmail(), imageUrl);
                        }
                    });
                }
            }).addOnFailureListener(e -> {
                progressDialog.dismiss();
                Toast.makeText(SignUp.this, "Image Upload Failed", Toast.LENGTH_SHORT).show();
            });

        } else {
            // যদি ছবি সিলেক্ট না করে, তবে ফাঁকা স্ট্রিং যাবে
            saveToFirestore(uid, name, user.getEmail(), "");
        }
    }

    // ৬. ফায়ারস্টোরে ফাইনাল ডাটা সেভ
    private void saveToFirestore(String uid, String name, String email, String profilePic) {
        Map<String, Object> userData = new HashMap<>();
        userData.put("name", name);
        userData.put("email", email);
        userData.put("uid", uid);
        userData.put("profilePic", profilePic); // ইমেজের লিংক সেভ হচ্ছে

        firestore.collection("Users").document(uid)
                .set(userData)
                .addOnSuccessListener(unused -> {
                    progressDialog.dismiss();
                    Toast.makeText(SignUp.this, "Account Created!", Toast.LENGTH_SHORT).show();
                    Intent intent = new Intent(SignUp.this, MainActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                });
    }
}