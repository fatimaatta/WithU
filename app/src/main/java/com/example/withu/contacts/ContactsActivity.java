package com.example.withu.contacts;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.withu.R;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ContactsActivity extends AppCompatActivity implements ContactAdapter.OnContactActionListener {

    private RecyclerView rvContacts;
    private TextView tvEmptyContacts;
    private ContactAdapter adapter;
    private final List<ContactEntity> contactList = new ArrayList<>();
    private AppDatabase db;
    private DatabaseReference firebaseContactsRef;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_contacts);

        db = AppDatabase.getInstance(this);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            firebaseContactsRef = FirebaseDatabase.getInstance()
                    .getReference("users")
                    .child(user.getUid())
                    .child("contacts");
        }

        TextView tvBackContacts = findViewById(R.id.tvBackContacts);
        rvContacts = findViewById(R.id.rvContacts);
        tvEmptyContacts = findViewById(R.id.tvEmptyContacts);
        AppCompatButton btnAddContact = findViewById(R.id.btnAddContact);
        RelativeLayout cardPolice = findViewById(R.id.cardPolice);
        RelativeLayout cardRescue = findViewById(R.id.cardRescue);

        rvContacts.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ContactAdapter(contactList, this);
        rvContacts.setAdapter(adapter);

        tvBackContacts.setOnClickListener(v -> finish());
        btnAddContact.setOnClickListener(v -> showContactDialog(null));
        cardPolice.setOnClickListener(v -> dialPhoneNumber(getString(R.string.emergency_police_num)));
        cardRescue.setOnClickListener(v -> dialPhoneNumber(getString(R.string.emergency_rescue_num)));

        loadContactsFromRoom();
    }

    private void loadContactsFromRoom() {
        contactList.clear();
        contactList.addAll(db.contactDao().getAllContacts());
        adapter.notifyDataSetChanged();
        tvEmptyContacts.setVisibility(contactList.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void showContactDialog(ContactEntity existingContact) {
        boolean isEdit = existingContact != null;

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);

        EditText etName = new EditText(this);
        etName.setHint(R.string.hint_contact_name);
        etName.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);

        EditText etPhone = new EditText(this);
        etPhone.setHint(R.string.hint_contact_phone);
        etPhone.setInputType(InputType.TYPE_CLASS_PHONE);

        if (isEdit) {
            etName.setText(existingContact.name);
            etPhone.setText(existingContact.phone);
        }

        container.addView(etName);
        container.addView(etPhone);

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(isEdit ? R.string.dialog_edit_contact_title : R.string.dialog_add_contact_title)
                .setView(container)
                .setPositiveButton(R.string.btn_save, null)
                .setNegativeButton(R.string.btn_cancel, null);

        if (isEdit) {
            builder.setNeutralButton(R.string.btn_delete, (dialog, which) -> deleteContact(existingContact));
        }

        AlertDialog dialog = builder.create();
        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            String phone = etPhone.getText().toString().trim();

            if (TextUtils.isEmpty(name)) {
                etName.setError(getString(R.string.err_contact_name));
                return;
            }
            if (phone.length() < 10) {
                etPhone.setError(getString(R.string.err_contact_phone));
                return;
            }

            if (isEdit) {
                existingContact.name = name;
                existingContact.phone = phone;
                db.contactDao().update(existingContact);
                syncContactToFirebase(existingContact);
                Toast.makeText(this, R.string.msg_contact_updated, Toast.LENGTH_SHORT).show();
            } else {
                String key = firebaseContactsRef != null ? firebaseContactsRef.push().getKey() : null;
                ContactEntity newContact = new ContactEntity(key, name, phone);
                db.contactDao().insert(newContact);
                syncContactToFirebase(newContact);
                Toast.makeText(this, R.string.msg_contact_saved, Toast.LENGTH_SHORT).show();
            }

            loadContactsFromRoom();
            dialog.dismiss();
        });
    }

    private void deleteContact(ContactEntity contact) {
        db.contactDao().delete(contact);
        if (firebaseContactsRef != null && contact.firebaseKey != null) {
            firebaseContactsRef.child(contact.firebaseKey).removeValue();
        }
        loadContactsFromRoom();
        Toast.makeText(this, R.string.msg_contact_deleted, Toast.LENGTH_SHORT).show();
    }

    private void syncContactToFirebase(ContactEntity contact) {
        if (firebaseContactsRef == null || contact.firebaseKey == null) return;
        Map<String, Object> data = new HashMap<>();
        data.put("name", contact.name);
        data.put("phone", contact.phone);
        firebaseContactsRef.child(contact.firebaseKey).setValue(data);
    }

    private void dialPhoneNumber(String phoneNumber) {
        Intent intent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phoneNumber));
        startActivity(intent);
    }

    @Override
    public void onCallClick(ContactEntity contact) {
        dialPhoneNumber(contact.phone);
    }

    @Override
    public void onEditClick(ContactEntity contact) {
        showContactDialog(contact);
    }
}