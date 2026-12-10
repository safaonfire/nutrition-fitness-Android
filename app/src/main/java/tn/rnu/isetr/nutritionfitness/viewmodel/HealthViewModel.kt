package tn.rnu.isetr.nutritionfitness.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import tn.rnu.isetr.nutritionfitness.data.local.WeightLogEntity
import tn.rnu.isetr.nutritionfitness.data.repository.HealthTrackingRepository
import tn.rnu.isetr.nutritionfitness.data.repository.ProfileRepository
import tn.rnu.isetr.nutritionfitness.model.HealthSummary
import tn.rnu.isetr.nutritionfitness.model.HealthTip
import tn.rnu.isetr.nutritionfitness.model.NutritionCalculator
import tn.rnu.isetr.nutritionfitness.model.Resource
import java.time.LocalDate
import kotlin.math.roundToInt

enum class WeightPeriodFilter(val days: Long?) {
    ALL(null),
    LAST_7_DAYS(7),
    LAST_30_DAYS(30)
}

@OptIn(ExperimentalCoroutinesApi::class)
class HealthViewModel(
    private val profileRepository: ProfileRepository,
    private val healthTrackingRepository: HealthTrackingRepository
) : ViewModel() {

    private val weightPeriodFilter = MutableStateFlow(WeightPeriodFilter.ALL)
    private val weightSearchQuery = MutableStateFlow("")
    private val tipCategoryFilter = MutableStateFlow("Tous")
    private val tipSearchQuery = MutableStateFlow("")

    val healthSummary: LiveData<HealthSummary?> =
        profileRepository.profileFlow
            .map { user -> user?.let { NutritionCalculator.buildHealthSummary(it) } }
            .asLiveData()

    private val allUserLogsFlow = profileRepository.profileFlow
        .flatMapLatest { user ->
            val email = user?.email.orEmpty()
            if (email.isBlank()) flowOf(emptyList())
            else healthTrackingRepository.observeWeightLogs(email)
        }

    val allWeightLogs: LiveData<List<WeightLogEntity>> = allUserLogsFlow.asLiveData()

    val filteredWeightLogs: LiveData<List<WeightLogEntity>> =
        combine(allUserLogsFlow, weightPeriodFilter, weightSearchQuery) { logs, period, query ->
            val cutoffDate = period.days?.let { LocalDate.now().minusDays(it) }
            val q = query.trim().lowercase()
            logs.filter { log ->
                val matchesPeriod = if (cutoffDate == null) true else {
                    try {
                        !LocalDate.parse(log.dateIso).isBefore(cutoffDate)
                    } catch (_: Exception) {
                        true
                    }
                }
                val matchesQuery = q.isEmpty() ||
                    log.note.lowercase().contains(q) ||
                    log.dateIso.contains(q) ||
                    log.weightKg.toString().contains(q)
                matchesPeriod && matchesQuery
            }
        }.asLiveData()

    /**
     * Variation entre la mesure la plus récente et la plus ancienne dans la liste filtrée.
     */
    val weightDeltaKg: LiveData<Double?> =
        combine(allUserLogsFlow, weightPeriodFilter) { logs, period ->
            val cutoffDate = period.days?.let { LocalDate.now().minusDays(it) }
            val scoped = if (cutoffDate == null) logs else logs.filter {
                try { !LocalDate.parse(it.dateIso).isBefore(cutoffDate) } catch (_: Exception) { true }
            }
            if (scoped.size < 2) null
            else {
                val newest = scoped.first().weightKg
                val oldest = scoped.last().weightKg
                ((newest - oldest) * 10.0).roundToInt() / 10.0
            }
        }.asLiveData()

    val filteredTips: LiveData<List<HealthTip>> =
        combine(profileRepository.profileFlow, tipCategoryFilter, tipSearchQuery) { user, category, query ->
            val userObj = user?.objectif.orEmpty()
            val q = query.trim().lowercase()
            NutritionCalculator.defaultRecommendations()
                .filter { tip ->
                    val matchesCategory = category == "Tous" || tip.category.equals(category, ignoreCase = true)
                    val matchesQuery = q.isEmpty() ||
                        tip.title.lowercase().contains(q) ||
                        tip.description.lowercase().contains(q)
                    matchesCategory && matchesQuery
                }
                .sortedByDescending { it.objectiveCode == userObj }
        }.asLiveData()

    private val _logActionState = MutableLiveData<Resource<Unit>?>()
    val logActionState: LiveData<Resource<Unit>?> = _logActionState

    fun setWeightFilter(period: WeightPeriodFilter, query: String) {
        weightPeriodFilter.value = period
        weightSearchQuery.value = query
    }

    fun setTipFilter(category: String, query: String) {
        tipCategoryFilter.value = category
        tipSearchQuery.value = query
    }

    fun addWeightLog(weightKg: Double, dateIso: String, note: String) {
        _logActionState.value = Resource.Loading
        viewModelScope.launch {
            val email = profileRepository.getCurrentCachedProfile()?.email.orEmpty()
            if (email.isBlank()) {
                _logActionState.value = Resource.Error("Aucun utilisateur connecté.")
                return@launch
            }
            _logActionState.value = healthTrackingRepository.addWeightLog(email, weightKg, dateIso, note)
        }
    }

    fun updateWeightLog(log: WeightLogEntity) {
        _logActionState.value = Resource.Loading
        viewModelScope.launch {
            _logActionState.value = healthTrackingRepository.updateWeightLog(log)
        }
    }

    fun deleteWeightLog(log: WeightLogEntity) {
        _logActionState.value = Resource.Loading
        viewModelScope.launch {
            _logActionState.value = healthTrackingRepository.deleteWeightLog(log)
        }
    }

    fun clearLogActionState() {
        _logActionState.value = null
    }
}
