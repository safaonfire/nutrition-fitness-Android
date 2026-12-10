package tn.rnu.isetr.nutritionfitness.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import tn.rnu.isetr.nutritionfitness.data.remote.SeanceDto
import tn.rnu.isetr.nutritionfitness.data.repository.SeanceRepository
import tn.rnu.isetr.nutritionfitness.model.Resource

sealed class SeanceUiState {
    object Loading : SeanceUiState()
    data class Ready(val seances: List<SeanceDto>) : SeanceUiState()
    object Empty : SeanceUiState()
    data class Error(val message: String, val isUnauthorized: Boolean = false) : SeanceUiState()
}

class SeanceViewModel(private val repository: SeanceRepository) : ViewModel() {

    private val _state = MutableLiveData<SeanceUiState>(SeanceUiState.Loading)
    val state: LiveData<SeanceUiState> = _state

    init { load() }

    fun refresh() { load() }

    private fun load() {
        _state.value = SeanceUiState.Loading
        viewModelScope.launch {
            _state.value = when (val result = repository.fetchMesSeances()) {
                is Resource.Success -> {
                    if (result.data.isEmpty()) SeanceUiState.Empty
                    else SeanceUiState.Ready(result.data)
                }
                is Resource.Error -> SeanceUiState.Error(result.message, result.isUnauthorized)
                else -> SeanceUiState.Loading
            }
        }
    }
}
