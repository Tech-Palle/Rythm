package com.techpalle.rythm.ui.favourites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techpalle.rythm.domain.repository.FavouriteRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface FavouriteEvent {
    data class Toggle(val songId: Long) : FavouriteEvent
}

class FavouriteViewModel(
    private val repository: FavouriteRepository,
) : ViewModel() {

    val favouriteIds: StateFlow<Set<Long>> = repository.favouriteIds

    fun onEvent(event: FavouriteEvent) {
        when (event) {
            is FavouriteEvent.Toggle -> viewModelScope.launch { repository.toggle(event.songId) }
        }
    }
}
