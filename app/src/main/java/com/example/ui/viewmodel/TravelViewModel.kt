package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.ItineraryResponse
import com.example.data.model.SavedItinerary
import com.example.data.remote.RetrofitClient
import com.example.repository.TravelRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class GenerationState {
    object Idle : GenerationState()
    object Loading : GenerationState()
    data class Success(val itinerary: ItineraryResponse) : GenerationState()
    data class Error(val message: String) : GenerationState()
}

class TravelViewModel(private val repository: TravelRepository) : ViewModel() {

    val savedItineraries: StateFlow<List<SavedItinerary>> = repository.allSavedItineraries
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _generationState = MutableStateFlow<GenerationState>(GenerationState.Idle)
    val generationState: StateFlow<GenerationState> = _generationState

    private val _selectedSavedId = MutableStateFlow<Int?>(null)
    val selectedSavedId: StateFlow<Int?> = _selectedSavedId

    fun generateTrip(
        city: String,
        days: Int,
        budget: String,
        interests: List<String>
    ) {
        viewModelScope.launch {
            _generationState.value = GenerationState.Loading
            _selectedSavedId.value = null
            
            repository.generateItinerary(city, days, budget, interests)
                .onSuccess { itinerary ->
                    _generationState.value = GenerationState.Success(itinerary)
                }
                .onFailure { exception ->
                    _generationState.value = GenerationState.Error(
                        exception.localizedMessage ?: "Seyahat planı oluşturulurken bir hata oluştu."
                    )
                }
        }
    }

    fun selectSavedItinerary(saved: SavedItinerary) {
        viewModelScope.launch {
            try {
                val moshi = RetrofitClient.moshiInstance
                val adapter = moshi.adapter(ItineraryResponse::class.java)
                val parsed = adapter.fromJson(saved.rawJson)
                if (parsed != null) {
                    _selectedSavedId.value = saved.id
                    _generationState.value = GenerationState.Success(parsed)
                } else {
                    _generationState.value = GenerationState.Error("Kayıtlı plan çözümlenemedi.")
                }
            } catch (e: Exception) {
                _generationState.value = GenerationState.Error("Hata: ${e.message}")
            }
        }
    }

    fun deleteSavedItinerary(id: Int) {
        viewModelScope.launch {
            repository.deleteItinerary(id)
            if (_selectedSavedId.value == id) {
                resetToIdle()
            }
        }
    }

    fun resetToIdle() {
        _generationState.value = GenerationState.Idle
        _selectedSavedId.value = null
    }
}

class TravelViewModelFactory(private val repository: TravelRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TravelViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return TravelViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
