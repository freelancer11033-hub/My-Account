package com.dipappdevlopment.myaccount.activity;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.dipappdevlopment.myaccount.R;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class NoteUpdateAndView extends AppCompatActivity {

    EditText noteTitle, noteBody;
    FloatingActionButton updateButton; // XML id: updateButton

    FirebaseAuth mAuth;
    FirebaseFirestore firestore;
    String currentUserId, noteId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_note_update_and_view);

        // 1. Initialize UI
        noteTitle = findViewById(R.id.noteTitle);
        noteBody = findViewById(R.id.noteBody);
        updateButton = findViewById(R.id.updateButton); // Check XML ID

        // 2. Initialize Firebase
        mAuth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();

        if (mAuth.getCurrentUser() != null) {
            currentUserId = mAuth.getCurrentUser().getUid();
        }

        // 3. Receive Data
        noteId = getIntent().getStringExtra("NOTE_ID");
        String title = getIntent().getStringExtra("TITLE");
        String body = getIntent().getStringExtra("BODY");

        if (noteId != null) {
            noteTitle.setText(title);
            noteBody.setText(body);
        }

        // 4. Update Button Logic
        updateButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String sTitle = noteTitle.getText().toString().trim();
                String sBody = noteBody.getText().toString().trim();

                if (sTitle.isEmpty() && sBody.isEmpty()) {
                    Toast.makeText(NoteUpdateAndView.this, "Empty note!", Toast.LENGTH_SHORT).show();
                    return;
                }
                updateNoteInFirestore(sTitle, sBody);
            }
        });

        /*
        // Optional Back Button
        View backBtn = findViewById(R.id.backBtn);
        if(backBtn != null){
            backBtn.setOnClickListener(v -> finish());
        }

         */
    }

    private void updateNoteInFirestore(String newTitle, String newBody) {
        Map<String, Object> noteData = new HashMap<>();
        noteData.put("title", newTitle);
        noteData.put("body", newBody);
        noteData.put("timestamp", System.currentTimeMillis());

        firestore.collection("Users").document(currentUserId)
                .collection("Notes").document(noteId)
                .update(noteData)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(NoteUpdateAndView.this, "Updated", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(NoteUpdateAndView.this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }
}