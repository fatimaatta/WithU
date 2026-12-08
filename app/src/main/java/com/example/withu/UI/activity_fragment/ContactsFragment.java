package com.example.withu.UI.activity_fragment;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.text.InputType;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.withu.R;
import com.example.withu.contacts.AppDatabase;
import com.example.withu.contacts.ContactAdapter;
import com.example.withu.contacts.ContactEntity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ContactsFragment extends Fragment implements ContactAdapter.OnContactActionListener {

    private TextView tvEmptyContacts;
    private ContactAdapter adapter;
    private final List<ContactEntity> contactList = new ArrayList<>();
    private AppDatabase db;
    private DatabaseReference firebaseContactsRef;

    private final ActivityResultLauncher<Intent> pickContactLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Uri contactUri = result.getData().getData();
                    if (contactUri != null) {
                        handlePickedContact(contactUri);
                    }
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_contacts, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        db = AppDatabase.getInstance(requireContext());
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            firebaseContactsRef = FirebaseDatabase.getInstance()
                    .getReference("users")
                    .child(user.getUid())
                    .child("contacts");
        }

        RecyclerView rvContacts = view.findViewById(R.id.rvContacts);
        tvEmptyContacts = view.findViewById(R.id.tvEmptyContacts);

        rvContacts.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new ContactAdapter(contactList, this);
        rvContacts.setAdapter(adapter);

        view.findViewById(R.id.btnAddContact).setOnClickListener(v -> openForegroundContactPicker());
        view.findViewById(R.id.cardPolice).setOnClickListener(v ->
                dialPhoneNumber(getString(R.string.emergency_police_num)));
        view.findViewById(R.id.cardRescue).setOnClickListener(v ->
                dialPhoneNumber(getString(R.string.emergency_rescue_num)));

        loadContacts();
    }

    private void openForegroundContactPicker() {
        Intent intent = new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI);
        pickContactLauncher.launch(intent);
    }

    private void handlePickedContact(Uri contactUri) {
        String[] projection = {
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
        };

        try (Cursor cursor = requireContext().getContentResolver()
                .query(contactUri, projection, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int nameCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME);
                int phoneCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER);

                String name = nameCol >= 0 ? cursor.getString(nameCol) : "";
                String rawPhone = phoneCol >= 0 ? cursor.getString(phoneCol) : "";
                String phone = rawPhone != null ? rawPhone.replaceAll("[\\s\\-()]", "") : "";

                if (!TextUtils.isEmpty(name) && !TextUtils.isEmpty(phone)) {
                    String key = firebaseContactsRef != null ? firebaseContactsRef.push().getKey() : null;
                    ContactEntity newContact = new ContactEntity(key, name.trim(), phone);
                    db.contactDao().insert(newContact);
                    syncContactToFirebase(newContact);
                    loadContacts();
                    Toast.makeText(getContext(), R.string.msg_contact_saved, Toast.LENGTH_SHORT).show();
                }
            }
        }
    }

    private void loadContacts() {
        contactList.clear();
        contactList.addAll(db.contactDao().getAllContacts());
        adapter.notifyDataSetChanged();
        tvEmptyContacts.setVisibility(contactList.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void showContactDialog(ContactEntity existingContact) {
        boolean isEdit = existingContact != null;

        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);

        EditText etName = new EditText(requireContext());
        etName.setHint(R.string.hint_contact_name);
        etName.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);

        EditText etPhone = new EditText(requireContext());
        etPhone.setHint(R.string.hint_contact_phone);
        etPhone.setInputType(InputType.TYPE_CLASS_PHONE);

        if (isEdit) {
            etName.setText(existingContact.name);
            etPhone.setText(existingContact.phone);
        }

        container.addView(etName);
        container.addView(etPhone);

        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext())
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
                Toast.makeText(getContext(), R.string.msg_contact_updated, Toast.LENGTH_SHORT).show();
            } else {
                String key = firebaseContactsRef != null ? firebaseContactsRef.push().getKey() : null;
                ContactEntity newContact = new ContactEntity(key, name, phone);
                db.contactDao().insert(newContact);
                syncContactToFirebase(newContact);
                Toast.makeText(getContext(), R.string.msg_contact_saved, Toast.LENGTH_SHORT).show();
            }

            loadContacts();
            dialog.dismiss();
        });
    }

    private void deleteContact(ContactEntity contact) {
        db.contactDao().delete(contact);
        if (firebaseContactsRef != null && contact.firebaseKey != null) {
            firebaseContactsRef.child(contact.firebaseKey).removeValue();
        }
        loadContacts();
        Toast.makeText(getContext(), R.string.msg_contact_deleted, Toast.LENGTH_SHORT).show();
    }

    private void syncContactToFirebase(ContactEntity contact) {
        if (firebaseContactsRef == null || contact.firebaseKey == null) return;
        Map<String, Object> data = new HashMap<>();
        data.put("name", contact.name);
        data.put("phone", contact.phone);
        firebaseContactsRef.child(contact.firebaseKey).setValue(data);
    }

    private void dialPhoneNumber(String phoneNumber) {
        startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phoneNumber)));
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