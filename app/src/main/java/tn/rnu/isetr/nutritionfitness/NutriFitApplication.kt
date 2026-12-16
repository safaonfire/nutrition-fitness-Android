package tn.rnu.isetr.nutritionfitness

import android.app.Application
import tn.rnu.isetr.nutritionfitness.data.local.AppDatabase
import tn.rnu.isetr.nutritionfitness.data.local.MessagingContactsStore
import tn.rnu.isetr.nutritionfitness.data.local.SessionPreferences
import tn.rnu.isetr.nutritionfitness.data.remote.RetrofitClient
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
import tn.rnu.isetr.nutritionfitness.viewmodel.AppViewModelFactory

class NutriFitApplication : Application() {

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val sessionPreferences: SessionPreferences by lazy { SessionPreferences(this) }

    val authRepository: AuthRepository by lazy {
        AuthRepository(
            api = RetrofitClient.api,
            userDao = database.userDao(),
            sessionPreferences = sessionPreferences
        )
    }

    val profileRepository: ProfileRepository by lazy {
        ProfileRepository(
            api = RetrofitClient.api,
            userDao = database.userDao()
        )
    }

    val healthTrackingRepository: HealthTrackingRepository by lazy {
        HealthTrackingRepository(
            weightLogDao = database.weightLogDao()
        )
    }

    val nutritionPlanRepository: NutritionPlanRepository by lazy {
        NutritionPlanRepository(
            api = RetrofitClient.api
        )
    }

    val foodAnalysisRepository: FoodAnalysisRepository by lazy {
        FoodAnalysisRepository(api = RetrofitClient.api)
    }

    val scanRepasRepository: ScanRepasRepository by lazy {
        ScanRepasRepository(
            appContext = this,
            scanRepasDao = database.scanRepasDao(),
            profileRepository = profileRepository
        )
    }

    val messagingContactsStore: MessagingContactsStore by lazy {
        MessagingContactsStore(this, sessionPreferences)
    }

    val messagingRepository: MessagingRepository by lazy {
        MessagingRepository(
            api = RetrofitClient.api,
            contactsStore = messagingContactsStore
        )
    }

    val seanceRepository: SeanceRepository by lazy {
        SeanceRepository(api = RetrofitClient.api)
    }

    val sportRepository: SportRepository by lazy {
        SportRepository(api = RetrofitClient.api)
    }

    val statsRepository: StatsRepository by lazy {
        StatsRepository(api = RetrofitClient.api)
    }

    val viewModelFactory: AppViewModelFactory by lazy {
        AppViewModelFactory(
            authRepository = authRepository,
            profileRepository = profileRepository,
            healthTrackingRepository = healthTrackingRepository,
            nutritionPlanRepository = nutritionPlanRepository,
            foodAnalysisRepository = foodAnalysisRepository,
            scanRepasRepository = scanRepasRepository,
            messagingRepository = messagingRepository,
            seanceRepository = seanceRepository,
            sportRepository = sportRepository,
            statsRepository = statsRepository
        )
    }

    override fun onCreate() {
        super.onCreate()
        RetrofitClient.init(this)
    }
}
