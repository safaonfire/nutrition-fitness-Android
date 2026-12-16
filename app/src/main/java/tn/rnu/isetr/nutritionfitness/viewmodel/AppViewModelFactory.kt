package tn.rnu.isetr.nutritionfitness.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import tn.rnu.isetr.nutritionfitness.data.repository.AuthRepository
import tn.rnu.isetr.nutritionfitness.data.repository.FoodAnalysisRepository
import tn.rnu.isetr.nutritionfitness.data.repository.HealthTrackingRepository
import tn.rnu.isetr.nutritionfitness.data.repository.MessagingRepository
import tn.rnu.isetr.nutritionfitness.data.repository.NutritionPlanRepository
import tn.rnu.isetr.nutritionfitness.data.repository.ProfileRepository
import tn.rnu.isetr.nutritionfitness.data.repository.ScanRepasRepository
import tn.rnu.isetr.nutritionfitness.data.repository.SeanceRepository
import tn.rnu.isetr.nutritionfitness.data.repository.SportRepository
import tn.rnu.isetr.nutritionfitness.data.repository.StatsRepository

/**
 * Factory centralisée injectant les Repositories respectifs dans chaque ViewModel.
 */
class AppViewModelFactory(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val healthTrackingRepository: HealthTrackingRepository,
    private val nutritionPlanRepository: NutritionPlanRepository,
    private val foodAnalysisRepository: FoodAnalysisRepository,
    private val scanRepasRepository: ScanRepasRepository,
    private val messagingRepository: MessagingRepository,
    private val seanceRepository: SeanceRepository,
    private val sportRepository: SportRepository,
    private val statsRepository: StatsRepository
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(AuthViewModel::class.java) ->
                AuthViewModel(authRepository) as T
            modelClass.isAssignableFrom(ProfileViewModel::class.java) ->
                ProfileViewModel(profileRepository) as T
            modelClass.isAssignableFrom(HealthViewModel::class.java) ->
                HealthViewModel(profileRepository, healthTrackingRepository) as T
            modelClass.isAssignableFrom(NutritionPlanViewModel::class.java) ->
                NutritionPlanViewModel(nutritionPlanRepository) as T
            modelClass.isAssignableFrom(FoodAnalysisViewModel::class.java) ->
                FoodAnalysisViewModel(foodAnalysisRepository, scanRepasRepository) as T
            modelClass.isAssignableFrom(ScanHistoryViewModel::class.java) ->
                ScanHistoryViewModel(scanRepasRepository) as T
            modelClass.isAssignableFrom(MessagingViewModel::class.java) ->
                MessagingViewModel(messagingRepository) as T
            modelClass.isAssignableFrom(SeanceViewModel::class.java) ->
                SeanceViewModel(seanceRepository) as T
            modelClass.isAssignableFrom(ExercicesViewModel::class.java) ->
                ExercicesViewModel(sportRepository) as T
            modelClass.isAssignableFrom(ActivitesViewModel::class.java) ->
                ActivitesViewModel(sportRepository) as T
            modelClass.isAssignableFrom(StatistiquesViewModel::class.java) ->
                StatistiquesViewModel(statsRepository) as T
            modelClass.isAssignableFrom(ProgressViewModel::class.java) ->
                ProgressViewModel(statsRepository) as T
            else -> throw IllegalArgumentException("ViewModel inconnu : ${modelClass.name}")
        }
    }
}
