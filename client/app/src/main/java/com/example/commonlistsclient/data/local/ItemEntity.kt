package com.example.commonlistsclient.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "items",
    foreignKeys = [
        ForeignKey(
            entity = ListEntity::class,
            parentColumns = ["id"],
            childColumns = ["listId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("listId"), Index("categoryId")],
)
data class ItemEntity(
    @PrimaryKey val id: String, // UUID записи
    val listId: String,
    val categoryId: String? = null, // null = пункт без категории
    val text: String,
    val description: String = "",
    val quantity: Double? = null,
    val checked: Boolean = false,
    val position: Int = 0, // порядок внутри своей категории
    val updatedAt: Long = 0L,
    val deleted: Boolean = false,
)
