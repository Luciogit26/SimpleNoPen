package com.nopenna.reperibilita.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.Serializable

@Entity(tableName = "call_records")
data class CallRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long,
    val formattedDateTime: String,
    val userName: String,
    val userPhone: String,
    val location: String,
    val problem: String
) : Serializable
