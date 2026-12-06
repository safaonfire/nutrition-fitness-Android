package tn.rnu.isetr.nutritionfitness.ui.home

import androidx.lifecycle.*
import kotlinx.coroutines.launch
import tn.rnu.isetr.nutritionfitness.data.local.UserEntity
import tn.rnu.isetr.nutritionfitness.data.repository.NutritionRepository
import tn.rnu.isetr.nutritionfitness.data.repository.ProfileRepository

/**
 * HomeViewModel drives the dashboard screen.
 *
 * Advanced business features:
 *  - Daily calorie goal (Mifflin-St Jeor BMR × activity multiplier)
 *  - Macro breakdown (carbs / protein / fat) derived from objective
 *  - BMI calculation with category label
 *  - Personalised water goal based on body weight
 *  - Water glass counter (in-session state)
 *  - Daily motivational tip keyed on objective
 *  - Calories-consumed vs goal tracking
 */
class HomeViewModel(
    private val profileRepository: ProfileRepository,
    private val nutritionRepository: NutritionRepository
) : ViewModel() {

    // ── Current user (loaded from cache) ─────────────────────────────────────
    private val _user = MutableLiveData<UserEntity?>()
    val user: LiveData<UserEntity?> = _user

    // ── Nutrition dashboard ───────────────────────────────────────────────────
    private val _calorieGoal = MutableLiveData<Int>()
    val calorieGoal: LiveData<Int> = _calorieGoal

    private val _macros = MutableLiveData<Triple<Int, Int, Int>>()   // carbs, protein, fat
    val macros: LiveData<Triple<Int, Int, Int>> = _macros

    private val _bmi = MutableLiveData<Pair<Double, String>>()        // value, category
    val bmi: LiveData<Pair<Double, String>> = _bmi

    private val _waterGoal = MutableLiveData<Int>()
    val waterGoal: LiveData<Int> = _waterGoal

    private val _dailyTip = MutableLiveData<String>()
    val dailyTip: LiveData<String> = _dailyTip

    // ── Water counter (in-memory, resets on restart) ─────────────────────────
    private val _waterCount = MutableLiveData(0)
    val waterCount: LiveData<Int> = _waterCount

    // ── Calories consumed (manual tracking for the session) ──────────────────
    private val _caloriesConsumed = MutableLiveData(0)
    val caloriesConsumed: LiveData<Int> = _caloriesConsumed

    // ── Greeting ──────────────────────────────────────────────────────────────
    private val _greeting = MutableLiveData<String>()
    val greeting: LiveData<String> = _greeting

    init {
        loadDashboard()
    }

    fun loadDashboard() {
        viewModelScope.launch {
            val cached = profileRepository.getCachedProfile()
            _user.value = cached
            if (cached != null) {
                computeNutritionData(cached)
            }
        }
    }

    private fun computeNutritionData(user: UserEntity) {
        _greeting.value = if (user.prenom.isNotBlank()) "Bonjour, ${user.prenom} !" else "Bonjour !"
        _calorieGoal.value = nutritionRepository.calculateDailyCalories(user)
        _macros.value     = nutritionRepository.calculateMacros(user)
        _bmi.value        = nutritionRepository.calculateBmi(user)
        _waterGoal.value  = nutritionRepository.calculateWaterGoal(user)
        _dailyTip.value   = nutritionRepository.getDailyTip(user.objectif)
    }

    // ── Water interactions ────────────────────────────────────────────────────
    fun addWater() {
        val goal = _waterGoal.value ?: NutritionRepository.WATER_GOAL_GLASSES
        val current = _waterCount.value ?: 0
        if (current < goal) _waterCount.value = current + 1
    }

    fun removeWater() {
        val current = _waterCount.value ?: 0
        if (current > 0) _waterCount.value = current - 1
    }

    // ── Calorie tracking ──────────────────────────────────────────────────────
    /** Add a manual calorie entry (from quick-add or meal logging). */
    fun addCalories(kcal: Int) {
        _caloriesConsumed.value = (_caloriesConsumed.value ?: 0) + kcal
    }

    fun resetCalories() {
        _caloriesConsumed.value = 0
    }

    // ── Computed values (exposed for the UI) ─────────────────────────────────
    val caloriesRemaining: LiveData<Int> = MediatorLiveData<Int>().apply {
        fun update() {
            val goal     = _calorieGoal.value ?: 0
            val consumed = _caloriesConsumed.value ?: 0
            value = maxOf(0, goal - consumed)
        }
        addSource(_calorieGoal) { update() }
        addSource(_caloriesConsumed) { update() }
    }
}
