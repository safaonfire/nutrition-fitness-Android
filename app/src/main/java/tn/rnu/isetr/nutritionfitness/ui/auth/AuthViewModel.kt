package tn.rnu.isetr.nutritionfitness.ui.auth

import androidx.lifecycle.*
import kotlinx.coroutines.launch
import tn.rnu.isetr.nutritionfitness.data.NetworkResult
import tn.rnu.isetr.nutritionfitness.data.local.UserEntity
import tn.rnu.isetr.nutritionfitness.data.remote.RegisterRequest
import tn.rnu.isetr.nutritionfitness.data.repository.AuthRepository

class AuthViewModel(private val repository: AuthRepository) : ViewModel() {

    // ── Session observation (drives MainActivity routing) ──────────────────────
    /** The active session user. Null = logged out. */
    val authenticatedUser: LiveData<UserEntity?> = repository.authenticatedUser

    // ── Login ─────────────────────────────────────────────────────────────────
    private val _loginState = MutableLiveData<NetworkResult<UserEntity>>()
    val loginState: LiveData<NetworkResult<UserEntity>> = _loginState

    fun login(email: String, password: String) {
        _loginState.value = NetworkResult.Loading
        viewModelScope.launch {
            _loginState.value = repository.login(email, password)
        }
    }

    // ── Register ──────────────────────────────────────────────────────────────
    private val _registerState = MutableLiveData<NetworkResult<Unit>>()
    val registerState: LiveData<NetworkResult<Unit>> = _registerState

    fun register(request: RegisterRequest) {
        _registerState.value = NetworkResult.Loading
        viewModelScope.launch {
            _registerState.value = repository.register(request)
        }
    }

    // ── Logout ────────────────────────────────────────────────────────────────
    private val _logoutState = MutableLiveData<NetworkResult<Unit>>()
    val logoutState: LiveData<NetworkResult<Unit>> = _logoutState

    fun logout() {
        viewModelScope.launch {
            _logoutState.value = repository.logout()
        }
    }

    // ── Forgot password ───────────────────────────────────────────────────────
    private val _forgotState = MutableLiveData<NetworkResult<Unit>>()
    val forgotState: LiveData<NetworkResult<Unit>> = _forgotState

    fun forgotPassword(email: String) {
        _forgotState.value = NetworkResult.Loading
        viewModelScope.launch {
            _forgotState.value = repository.forgotPassword(email)
        }
    }

    // ── Reset password ────────────────────────────────────────────────────────
    private val _resetState = MutableLiveData<NetworkResult<Unit>>()
    val resetState: LiveData<NetworkResult<Unit>> = _resetState

    fun resetPassword(token: String, newPassword: String) {
        _resetState.value = NetworkResult.Loading
        viewModelScope.launch {
            _resetState.value = repository.resetPassword(token, newPassword)
        }
    }
}
