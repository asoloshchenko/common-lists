package com.example.commonlistsclient.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "lists")
data class ListEntity(
    @PrimaryKey val id: String,
    val title: String,
    val position: Int = 0,
    val updatedAt: Long = 0L,
    val deleted: Boolean = false,
)