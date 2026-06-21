package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class PeriodPlan(
    val periodName: String, // e.g., "Sabah", "Öğle", "Akşamüstü", "Akşam"
    val timeRange: String,  // e.g., "09:00 - 11:30"
    val location: String,
    val whyGo: String,
    val recommendation: String
)

@JsonClass(generateAdapter = true)
data class DayPlan(
    val dayNumber: Int,
    val periods: List<PeriodPlan>
)

@JsonClass(generateAdapter = true)
data class ItineraryResponse(
    val city: String,
    val days: List<DayPlan>
)

@Entity(tableName = "saved_itineraries")
data class SavedItinerary(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val city: String,
    val daysCount: Int,
    val budget: String,
    val interests: String,
    val rawJson: String,
    val timestamp: Long = System.currentTimeMillis()
)
