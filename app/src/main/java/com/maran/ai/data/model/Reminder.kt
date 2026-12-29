package com.maran.ai.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "remind_at")
    val remindAt: Long,

    @ColumnInfo(name = "is_completed")
    val isCompleted: Boolean = false
)
