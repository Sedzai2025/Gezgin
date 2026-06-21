package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.SavedItinerary
import kotlinx.coroutines.flow.Flow

@Dao
interface ItineraryDao {
    @Query("SELECT * FROM saved_itineraries ORDER BY timestamp DESC")
    fun getAllItineraries(): Flow<List<SavedItinerary>>

    @Query("SELECT * FROM saved_itineraries WHERE id = :id LIMIT 1")
    fun getItineraryById(id: Int): Flow<SavedItinerary?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItinerary(itinerary: SavedItinerary): Long

    @Query("DELETE FROM saved_itineraries WHERE id = :id")
    suspend fun deleteItineraryById(id: Int)
}
