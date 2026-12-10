package tn.rnu.isetr.nutritionfitness

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import retrofit2.Response
import tn.rnu.isetr.nutritionfitness.data.local.MessagingContactsSource
import tn.rnu.isetr.nutritionfitness.data.local.SavedProContact
import tn.rnu.isetr.nutritionfitness.data.local.SessionStore
import tn.rnu.isetr.nutritionfitness.data.local.UserDao
import tn.rnu.isetr.nutritionfitness.data.local.UserEntity
import tn.rnu.isetr.nutritionfitness.data.local.WeightLogDao
import tn.rnu.isetr.nutritionfitness.data.local.WeightLogEntity
import tn.rnu.isetr.nutritionfitness.data.remote.ApiMessageResponse
import tn.rnu.isetr.nutritionfitness.data.remote.ApiService
import tn.rnu.isetr.nutritionfitness.data.remote.AuthResponse
import tn.rnu.isetr.nutritionfitness.data.remote.DeleteAccountRequest
import tn.rnu.isetr.nutritionfitness.data.remote.EnvoyerMessageRequest
import tn.rnu.isetr.nutritionfitness.data.remote.ForgotPasswordRequest
import tn.rnu.isetr.nutritionfitness.data.remote.GoogleLoginRequest
import tn.rnu.isetr.nutritionfitness.data.remote.LoginRequest
import tn.rnu.isetr.nutritionfitness.data.remote.MessageDto
import tn.rnu.isetr.nutritionfitness.data.remote.NonLusResponse
import tn.rnu.isetr.nutritionfitness.data.remote.NutritionnisteDto
import tn.rnu.isetr.nutritionfitness.data.remote.PlanNutritionnelResponse
import tn.rnu.isetr.nutritionfitness.data.remote.ProfessionnelDto
import tn.rnu.isetr.nutritionfitness.data.remote.ProfileRequest
import tn.rnu.isetr.nutritionfitness.data.remote.RegisterRequest
import tn.rnu.isetr.nutritionfitness.data.remote.ResetPasswordRequest
import tn.rnu.isetr.nutritionfitness.data.remote.UserProfileResponse
import tn.rnu.isetr.nutritionfitness.data.repository.AuthRepository
import tn.rnu.isetr.nutritionfitness.data.repository.HealthTrackingRepository
import tn.rnu.isetr.nutritionfitness.data.repository.MessagingRepository
import tn.rnu.isetr.nutritionfitness.data.repository.ProfileRepository
import tn.rnu.isetr.nutritionfitness.model.Resource
import tn.rnu.isetr.nutritionfitness.viewmodel.AuthViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.HealthViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.MessagingViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.ProfileViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.WeightPeriodFilter
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class RepositoryAndViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()

    private class FakeUserDao : UserDao {
        private val state = MutableStateFlow<UserEntity?>(null)

        override fun observeAuthenticatedUser(): Flow<UserEntity?> =
            state.map { u -> if (u != null && u.isAuthenticated) u else null }

        override suspend fun getCurrentUser(): UserEntity? = state.value

        override suspend fun upsertUser(user: UserEntity) {
            state.value = user
        }

        override suspend fun clearUsers() {
            state.value = null
        }
    }

    private class FakeSessionStore : SessionStore {
        private var loggedIn = false
        private var storedEmail = ""
        private var storedToken = ""

        override fun saveSession(email: String, token: String) {
            loggedIn = true
            storedEmail = email
            storedToken = token
        }

        override fun isLoggedIn(): Boolean = loggedIn
        override fun getUserEmail(): String = storedEmail
        override fun getToken(): String = storedToken
        override fun clearSession() {
            loggedIn = false
            storedEmail = ""
            storedToken = ""
        }
    }

    private class FakeApiService : ApiService {
        var loginHandler: suspend (LoginRequest) -> Response<AuthResponse> = {
            Response.success(AuthResponse(email = it.email, nom = "Ali", prenom = "Safa", token = "jwt-123"))
        }
        var getProfileHandler: suspend () -> Response<UserProfileResponse> = {
            Response.success(UserProfileResponse(email = "safa@mail.com", nom = "Ali", prenom = "Safa", poids = 62.0, taille = 1.68))
        }
        var updateProfileHandler: suspend (ProfileRequest) -> Response<UserProfileResponse> = {
            Response.success(UserProfileResponse(email = "safa@mail.com", nom = it.nom, prenom = it.prenom, poids = it.poids, taille = it.taille, sexe = it.sexe, objectif = it.objectif))
        }
        var logoutHandler: suspend () -> Response<ApiMessageResponse> = {
            Response.success(ApiMessageResponse("OK"))
        }
        var planHandler: suspend () -> Response<PlanNutritionnelResponse> = {
            Response.success(PlanNutritionnelResponse())
        }
        var prosHandler: suspend () -> Response<List<ProfessionnelDto>> = {
            Response.error(404, "{}".toResponseBody("application/json".toMediaType()))
        }
        var conversationHandler: suspend (Int) -> Response<List<MessageDto>> = {
            Response.success(emptyList())
        }
        var sendMessageHandler: suspend (Int, EnvoyerMessageRequest) -> Response<MessageDto> = { proId, req ->
            Response.success(
                MessageDto(
                    id = 99,
                    expediteur = "CLIENT",
                    contenu = req.contenu,
                    dateEnvoi = "2026-12-10T20:55:00",
                    lu = false,
                    proId = proId,
                    clientId = 7
                )
            )
        }
        var nonLusHandler: suspend (Int) -> Response<NonLusResponse> = {
            Response.success(NonLusResponse(0))
        }

        override suspend fun register(request: RegisterRequest) = Response.success(AuthResponse(message = "Created"))
        override suspend fun login(request: LoginRequest) = loginHandler(request)
        override suspend fun loginWithGoogle(request: GoogleLoginRequest) = Response.success(AuthResponse(email = "g@mail.com"))
        override suspend fun logout() = logoutHandler()
        override suspend fun getProfile() = getProfileHandler()
        override suspend fun updateProfile(request: ProfileRequest) = updateProfileHandler(request)
        override suspend fun forgotPassword(request: ForgotPasswordRequest) = Response.success(ApiMessageResponse("Sent"))
        override suspend fun checkResetToken(token: String) = Response.success(ApiMessageResponse("Valid", valid = true))
        override suspend fun resetPassword(request: ResetPasswordRequest) = Response.success(ApiMessageResponse("Done"))
        override suspend fun deleteAccount() = Response.success(ApiMessageResponse("Deleted"))
        override suspend fun deleteAccountWithPassword(request: DeleteAccountRequest) = Response.success(ApiMessageResponse("Deleted"))
        override suspend fun getMonPlanNutritionnel() = planHandler()
        override suspend fun getMesProfessionnels() = prosHandler()
        override suspend fun getConversation(proId: Int) = conversationHandler(proId)
        override suspend fun envoyerMessage(proId: Int, request: EnvoyerMessageRequest) = sendMessageHandler(proId, request)
        override suspend fun getNonLus(proId: Int) = nonLusHandler(proId)
        override suspend fun marquerLus(proId: Int) = Response.success(ApiMessageResponse("OK"))
    }

    private lateinit var api: FakeApiService
    private lateinit var userDao: FakeUserDao
    private lateinit var sessionStore: FakeSessionStore
    private lateinit var authRepo: AuthRepository
    private lateinit var profileRepo: ProfileRepository

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        api = FakeApiService()
        userDao = FakeUserDao()
        sessionStore = FakeSessionStore()
        authRepo = AuthRepository(api, userDao, sessionStore, clearCookies = {})
        profileRepo = ProfileRepository(api, userDao)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun authRepository_loginSuccess_persistsUserAndSession() = runTest {
        val result = authRepo.login("safa@mail.com", "Pass@123")
        assertTrue(result is Resource.Success)
        val cached = userDao.getCurrentUser()
        assertNotNull(cached)
        assertTrue(cached!!.isAuthenticated)
        assertEquals("jwt-123", cached.token)
        assertTrue(sessionStore.isLoggedIn())
        assertEquals("safa@mail.com", sessionStore.getUserEmail())
    }

    @Test
    fun authRepository_loginHttpError_returnsServerMessage() = runTest {
        api.loginHandler = {
            Response.error(
                401,
                """{"message":"Identifiants invalides"}""".toResponseBody("application/json".toMediaType())
            )
        }
        val result = authRepo.login("safa@mail.com", "wrong")
        assertTrue(result is Resource.Error)
        val err = result as Resource.Error
        assertEquals("Identifiants invalides", err.message)
        assertTrue(err.isUnauthorized)
        assertNull(userDao.getCurrentUser())
    }

    @Test
    fun authRepository_loginNetworkException_isCaughtGracefully() = runTest {
        api.loginHandler = { throw IOException("timeout") }
        val result = authRepo.login("safa@mail.com", "Pass@123")
        assertTrue(result is Resource.Error)
        assertFalse((result as Resource.Error).isUnauthorized)
    }

    @Test
    fun authViewModel_loginAndLogout_updatesAuthenticatedUserLiveData() = runTest {
        val authVm = AuthViewModel(authRepo)
        authVm.authenticatedUser.observeForever {}

        authVm.login("safa@mail.com", "Pass@123")
        advanceUntilIdle()

        assertTrue(authVm.loginState.value is Resource.Success)
        assertEquals("safa@mail.com", authVm.authenticatedUser.value?.email)

        authVm.logout()
        advanceUntilIdle()
        assertNull(authVm.authenticatedUser.value)
        assertFalse(sessionStore.isLoggedIn())
    }

    private class FakeWeightLogDao : WeightLogDao {
        private val logs = MutableStateFlow<List<WeightLogEntity>>(emptyList())
        private var nextId = 1L

        override fun observeLogsForUser(email: String): Flow<List<WeightLogEntity>> =
            logs.map { list ->
                list.filter { it.userEmail == email }
                    .sortedWith(compareByDescending<WeightLogEntity> { it.dateIso }.thenByDescending { it.createdAt })
            }

        override suspend fun insertLog(log: WeightLogEntity): Long {
            val id = if (log.id == 0L) nextId++ else log.id
            logs.value = logs.value.filterNot { it.id == id } + log.copy(id = id)
            return id
        }

        override suspend fun updateLog(log: WeightLogEntity) {
            logs.value = logs.value.map { if (it.id == log.id) log else it }
        }

        override suspend fun deleteLog(log: WeightLogEntity) {
            logs.value = logs.value.filterNot { it.id == log.id }
        }

        override suspend fun deleteAllForUser(email: String) {
            logs.value = logs.value.filterNot { it.userEmail == email }
        }
    }

    @Test
    fun profileViewModel_updatePersonalInfo_mergesAndSavesInRoom() = runTest {
        authRepo.login("safa@mail.com", "Pass@123")
        val profileVm = ProfileViewModel(profileRepo)
        profileVm.profile.observeForever {}

        profileVm.updatePersonalInfo(nom = "Ben Ali", prenom = "Safa", numTel = "22334455")
        advanceUntilIdle()

        assertTrue(profileVm.updateState.value is Resource.Success)
        assertEquals("Ben Ali", userDao.getCurrentUser()?.nom)
        assertEquals("22334455", userDao.getCurrentUser()?.numTel)
    }

    @Test
    fun healthViewModel_weightCrudAndFiltering_worksReactively() = runTest {
        authRepo.login("safa@mail.com", "Pass@123")
        val weightRepo = HealthTrackingRepository(FakeWeightLogDao())
        val healthVm = HealthViewModel(profileRepo, weightRepo)
        healthVm.filteredWeightLogs.observeForever {}
        healthVm.weightDeltaKg.observeForever {}

        healthVm.addWeightLog(72.0, "2026-12-01", "Matin")
        healthVm.addWeightLog(70.5, "2026-12-10", "Après séance")
        advanceUntilIdle()

        assertEquals(2, healthVm.filteredWeightLogs.value?.size)
        assertEquals(-1.5, healthVm.weightDeltaKg.value!!, 0.01)

        healthVm.setWeightFilter(WeightPeriodFilter.ALL, "séance")
        advanceUntilIdle()
        assertEquals(1, healthVm.filteredWeightLogs.value?.size)

        val item = healthVm.filteredWeightLogs.value!!.first()
        healthVm.deleteWeightLog(item)
        advanceUntilIdle()
        assertEquals(0, healthVm.filteredWeightLogs.value?.size)
    }

    private class FakeContactsSource : MessagingContactsSource {
        private val items = mutableListOf<SavedProContact>()
        override fun getContacts(): List<SavedProContact> = items.toList()
        override fun saveContact(contact: SavedProContact) {
            items.removeAll { it.proId == contact.proId }
            items.add(contact)
        }
        override fun removeContact(proId: Int) {
            items.removeAll { it.proId == proId }
        }
    }

    @Test
    fun messagingRepository_loadConversations_discoversNutritionistAndUnread() = runTest {
        val contacts = FakeContactsSource()
        contacts.saveContact(SavedProContact(proId = 5, proNom = "Coach Mariem", proType = "coach"))
        api.planHandler = {
            Response.success(
                PlanNutritionnelResponse(
                    id = 10,
                    nutritionniste = NutritionnisteDto(id = 3, nom = "Ben Ahmed", prenom = "Dr.")
                )
            )
        }
        api.nonLusHandler = { proId ->
            Response.success(NonLusResponse(if (proId == 3) 2 else 0))
        }
        api.conversationHandler = { proId ->
            if (proId == 3) {
                Response.success(
                    listOf(
                        MessageDto(id = 1, expediteur = "PRO", contenu = "Bonjour !", dateEnvoi = "2026-12-10T09:00:00", lu = false, proId = 3, clientId = 7)
                    )
                )
            } else {
                Response.success(emptyList())
            }
        }

        val repo = MessagingRepository(api, contacts)
        val result = repo.loadConversations()

        assertTrue(result is Resource.Success)
        val list = (result as Resource.Success).data
        assertEquals(2, list.size)
        assertEquals(3, list[0].proId)
        assertEquals("Dr. Ben Ahmed", list[0].proNom)
        assertEquals(2, list[0].nonLus)
        assertEquals("Bonjour !", list[0].dernierMessage)
    }

    @Test
    fun messagingRepository_sendMessage_validatesBlankAndMaxLength() = runTest {
        val repo = MessagingRepository(api, FakeContactsSource())

        val emptyRes = repo.sendMessage(3, "   ")
        assertTrue(emptyRes is Resource.Error)

        val tooLongRes = repo.sendMessage(3, "a".repeat(2001))
        assertTrue(tooLongRes is Resource.Error)

        val okRes = repo.sendMessage(3, "Merci docteur !")
        assertTrue(okRes is Resource.Success)
        assertEquals("Merci docteur !", (okRes as Resource.Success).data.contenu)
    }

    @Test
    fun messagingViewModel_loadAndSend_updatesLiveDataAndAppendsMessage() = runTest {
        api.conversationHandler = {
            Response.success(
                listOf(
                    MessageDto(id = 1, expediteur = "PRO", contenu = "Bonjour", dateEnvoi = "2026-12-10T09:00:00", lu = true, proId = 3, clientId = 7)
                )
            )
        }
        val vm = MessagingViewModel(MessagingRepository(api, FakeContactsSource()))
        vm.messagesState.observeForever {}
        vm.sendState.observeForever {}

        vm.loadConversation(3, silent = false)
        advanceUntilIdle()
        assertEquals(1, (vm.messagesState.value as? Resource.Success)?.data?.size)

        vm.sendMessage(3, "Bien reçu !")
        advanceUntilIdle()
        val messages = (vm.messagesState.value as? Resource.Success)?.data
        assertEquals(2, messages?.size)
        assertEquals("CLIENT", messages?.last()?.expediteur)
        assertEquals("Bien reçu !", messages?.last()?.contenu)
    }
}
