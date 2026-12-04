package com.example.commonlistsclient.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "categories",
    foreignKeys = [
        ForeignKey(
            entity = ListEntity::class,
            parentColumns = ["id"],
            childColumns = ["listId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("listId")],
)
data class CategoryEntity(
    @PrimaryKey val id: String, // UUID категории, как и у остальных записей — приходит с клиента
    val listId: String,
    val title: String,
    val position: Int = 0, // порядок групп на экране
    val updatedAt: Long = 0L,
    val deleted: Boolean = false,
)
