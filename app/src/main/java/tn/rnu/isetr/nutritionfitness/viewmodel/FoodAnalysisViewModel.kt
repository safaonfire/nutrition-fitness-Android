package tn.rnu.isetr.nutritionfitness.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import tn.rnu.isetr.nutritionfitness.data.remote.FoodAnalysisResponse
import tn.rnu.isetr.nutritionfitness.data.repository.FoodAnalysisRepository
import tn.rnu.isetr.nutritionfitness.data.repository.ScanRepasRepository
import tn.rnu.isetr.nutritionfitness.model.Resource

/**
 * État UI de l'écran « Scanner un repas ».
 */
sealed class FoodAnalysisUiState {
    data object Idle : FoodAnalysisUiState()
    data object Analyzing : FoodAnalysisUiState()
    data class Result(val analysis: FoodAnalysisResponse, val savedToHistory: Boolean) : FoodAnalysisUiState()
    data class Error(val message: String, val isUnauthorized: Boolean) : FoodAnalysisUiState()
}

class FoodAnalysisViewModel(
    private val foodAnalysisRepository: FoodAnalysisRepository,
    private val scanRepasRepository: ScanRepasRepository
) : ViewModel() {

    private val _state = MutableLiveData<FoodAnalysisUiState>(FoodAnalysisUiState.Idle)
    val state: LiveData<FoodAnalysisUiState> = _state

    private var dernieresImageBytes: ByteArray? = null

    fun analyser(imageBytes: ByteArray, fileName: String) {
        if (_state.value is FoodAnalysisUiState.Analyzing) return
        dernieresImageBytes = imageBytes
        _state.value = FoodAnalysisUiState.Analyzing
        viewModelScope.launch {
            when (val result = foodAnalysisRepository.analyserRepas(imageBytes, fileName)) {
                is Resource.Success -> {
                    val body = result.data
                    val sansAliment = body.success == false || body.is_food == false
                    if (sansAliment || body.foods.isEmpty()) {
                        _state.value = FoodAnalysisUiState.Error(
                            message = if (body.is_food == false) {
                                "Aucun aliment n'a été détecté sur cette image. Essayez une photo plus nette de votre assiette."
                            } else {
                                body.error ?: body.message
                                ?: "Aucun aliment n'a été détecté sur cette image."
                            },
                            isUnauthorized = false
                        )
                    } else {
                        // Historisation locale : image + réponse complète
                        val bytes = dernieresImageBytes ?: imageBytes
                        val idInsere = scanRepasRepository.sauvegarderScan(bytes, body)
                        _state.value = FoodAnalysisUiState.Result(
                            body,
                            savedToHistory = idInsere != null
                        )
                    }
                }
                is Resource.Error -> {
                    _state.value = FoodAnalysisUiState.Error(result.message, result.isUnauthorized)
                }
                else -> Unit
            }
        }
    }

    fun reset() {
        _state.value = FoodAnalysisUiState.Idle
    }
}
