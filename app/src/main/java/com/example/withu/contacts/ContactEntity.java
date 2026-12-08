package com.example.withu.contacts;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "trusted_contacts")
public class ContactEntity {

    @PrimaryKey(autoGenerate = true)
    public int id;

    public String firebaseKey;
    public String name;
    public String phone;

    public ContactEntity(String firebaseKey, String name, String phone) {
        this.firebaseKey = firebaseKey;
        this.name = name;
        this.phone = phone;
    }
}