package com.techpalle.rythm.ui.home

import androidx.lifecycle.ViewModel
import com.techpalle.rythm.data.HomeRepository
import com.techpalle.rythm.domain.HomeData
import kotlinx.coroutines.flow.StateFlow

/** Observes the live For You home snapshot; actions are wired by the host. */
class HomeViewModel(repository: HomeRepository) : ViewModel() {
    val state: StateFlow<HomeData> = repository.state
}
