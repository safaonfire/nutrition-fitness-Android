package tn.rnu.isetr.nutritionfitness.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import tn.rnu.isetr.nutritionfitness.data.remote.PlanNutritionnelResponse
import tn.rnu.isetr.nutritionfitness.data.repository.NutritionPlanRepository
import tn.rnu.isetr.nutritionfitness.model.Resource

/**
 * État UI de l'écran « Mon Plan Nutritionnel ».
 */
sealed class PlanUiState {
    data object Loading : PlanUiState()
    data class Ready(val plan: PlanNutritionnelResponse) : PlanUiState()
    data class Empty(val message: String? = null) : PlanUiState()
    data class Error(val message: String, val isUnauthorized: Boolean) : PlanUiState()
}

class NutritionPlanViewModel(
    private val nutritionPlanRepository: NutritionPlanRepository
) : ViewModel() {

    private val _planState = MutableLiveData<PlanUiState>()
    val planState: LiveData<PlanUiState> = _planState

    /** Dernier plan chargé avec succès (pour éviter un rechargement à chaque rotation). */
    private var currentPlan: PlanNutritionnelResponse? = null

    init {
        refresh()
    }

    fun refresh() {
        if (_planState.value is PlanUiState.Loading) return
        _planState.value = PlanUiState.Loading
        viewModelScope.launch {
            when (val result = nutritionPlanRepository.fetchMonPlan()) {
                is Resource.Success -> {
                    currentPlan = result.data
                    _planState.value = if (result.data != null) {
                        PlanUiState.Ready(result.data)
                    } else {
                        PlanUiState.Empty(result.message)
                    }
                }
                is Resource.Error -> {
                    _planState.value = PlanUiState.Error(result.message, result.isUnauthorized)
                }
                else -> Unit
            }
        }
    }

    /** Recharge systématiquement (reprise de l'écran / pull-to-refresh). */
    fun refreshIfNoData() {
        refresh()
    }
}
