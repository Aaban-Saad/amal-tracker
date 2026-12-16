package app.amaltracker.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Built-in categories, seeded on first launch. Full schema arrives in M1. */
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val key: String,
    val name: String,
    val sortOrder: Int,
)
