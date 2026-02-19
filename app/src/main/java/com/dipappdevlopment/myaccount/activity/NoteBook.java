package com.dipappdevlopment.myaccount.activity;

import android.os.Bundle;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.dipappdevlopment.myaccount.R;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class NoteBook extends AppCompatActivity {

    EditText noteTitle, noteBody;
    FloatingActionButton saveBtn; // XML ID: nfloatingActionButton

    FirebaseAuth mAuth;
    FirebaseFirestore firestore;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_note_book); // আপনার XML লেআউট নাম

        // 1. Init UI
        noteTitle = findViewById(R.id.noteTitle);
        noteBody = findViewById(R.id.noteBody);
        saveBtn = findViewById(R.id.nfloatingActionButton); // XML এ আইডি চেক করবেন

        // 2. Init Firebase
        mAuth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();

        // 3. Save Button Logic
        saveBtn.setOnClickListener(v -> {
            String title = noteTitle.getText().toString().trim();
            String body = noteBody.getText().toString().trim();

            if (title.isEmpty() && body.isEmpty()) {
                Toast.makeText(NoteBook.this, "খালি নোট সেভ করা যাবে না", Toast.LENGTH_SHORT).show();
                return;
            }

            saveNoteToFirestore(title, body);
        });
    }

    private void saveNoteToFirestore(String title, String body) {
        String uid = mAuth.getCurrentUser().getUid();

        Map<String, Object> noteMap = new HashMap<>();
        noteMap.put("title", title);
        noteMap.put("body", body);
        noteMap.put("timestamp", System.currentTimeMillis());

        // ডাটা সেভ হবে: Users -> UID -> Notes
        firestore.collection("Users").document(uid)
                .collection("Notes")
                .add(noteMap)
                .addOnSuccessListener(documentReference -> {
                    Toast.makeText(NoteBook.this, "নোট সেভ হয়েছে!", Toast.LENGTH_SHORT).show();
                    finish(); // সেভ হওয়ার পর পেজ বন্ধ হয়ে যাবে
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(NoteBook.this, "সেভ হয়নি: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }
}