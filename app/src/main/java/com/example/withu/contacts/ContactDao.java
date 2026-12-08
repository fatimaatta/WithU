package com.example.withu.contacts;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface ContactDao {

    @Query("SELECT * FROM trusted_contacts ORDER BY id ASC")
    List<ContactEntity> getAllContacts();

    @Query("SELECT COUNT(*) FROM trusted_contacts")
    int getContactCount();

    @Insert
    long insert(ContactEntity contact);

    @Update
    void update(ContactEntity contact);

    @Delete
    void delete(ContactEntity contact);
}