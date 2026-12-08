package com.example.withu.contacts;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.withu.R;

import java.util.List;
import java.util.Locale;

public class ContactAdapter extends RecyclerView.Adapter<ContactAdapter.ContactViewHolder> {

    public interface OnContactActionListener {
        void onCallClick(ContactEntity contact);
        void onEditClick(ContactEntity contact);
    }

    private final List<ContactEntity> contactList;
    private final OnContactActionListener listener;

    public ContactAdapter(List<ContactEntity> contactList, OnContactActionListener listener) {
        this.contactList = contactList;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ContactViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_contact, parent, false);
        return new ContactViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ContactViewHolder holder, int position) {
        ContactEntity contact = contactList.get(position);
        holder.tvContactName.setText(contact.name);
        holder.tvContactPhone.setText(contact.phone);

        String initial = "?";
        if (contact.name != null && !contact.name.trim().isEmpty()) {
            initial = contact.name.trim().substring(0, 1).toUpperCase(Locale.getDefault());
        }
        holder.tvContactInitial.setText(initial);

        holder.btnItemCall.setOnClickListener(v -> listener.onCallClick(contact));
        holder.btnItemEdit.setOnClickListener(v -> listener.onEditClick(contact));
    }

    @Override
    public int getItemCount() {
        return contactList.size();
    }

    static class ContactViewHolder extends RecyclerView.ViewHolder {
        TextView tvContactInitial, tvContactName, tvContactPhone, btnItemCall, btnItemEdit;

        ContactViewHolder(@NonNull View itemView) {
            super(itemView);
            tvContactInitial = itemView.findViewById(R.id.tvContactInitial);
            tvContactName = itemView.findViewById(R.id.tvContactName);
            tvContactPhone = itemView.findViewById(R.id.tvContactPhone);
            btnItemCall = itemView.findViewById(R.id.btnItemCall);
            btnItemEdit = itemView.findViewById(R.id.btnItemEdit);
        }
    }
}