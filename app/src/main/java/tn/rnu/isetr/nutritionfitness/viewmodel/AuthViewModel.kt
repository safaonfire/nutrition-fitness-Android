package tn.rnu.isetr.nutritionfitness.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import tn.rnu.isetr.nutritionfitness.data.local.UserEntity
import tn.rnu.isetr.nutritionfitness.data.remote.RegisterRequest
import tn.rnu.isetr.nutritionfitness.data.repository.AuthRepository
import tn.rnu.isetr.nutritionfitness.model.Resource

class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    /**
     * Source de vérité réactive pour l'état de session de l'utilisateur (Room).
     */
    val authenticatedUser: LiveData<UserEntity?> = authRepository.authenticatedUser.asLiveData()

    private val _loginState = MutableLiveData<Resource<UserEntity>?>()
    val loginState: LiveData<Resource<UserEntity>?> = _loginState

    private val _registerState = MutableLiveData<Resource<String>?>()
    val registerState: LiveData<Resource<String>?> = _registerState

    private val _forgotPasswordState = MutableLiveData<Resource<String>?>()
    val forgotPasswordState: LiveData<Resource<String>?> = _forgotPasswordState

    private val _resetPasswordState = MutableLiveData<Resource<String>?>()
    val resetPasswordState: LiveData<Resource<String>?> = _resetPasswordState

    private val _logoutState = MutableLiveData<Resource<Unit>?>()
    val logoutState: LiveData<Resource<Unit>?> = _logoutState

    private val _deleteAccountState = MutableLiveData<Resource<Unit>?>()
    val deleteAccountState: LiveData<Resource<Unit>?> = _deleteAccountState

    fun login(email: String, password: String) {
        _loginState.value = Resource.Loading
        viewModelScope.launch {
            _loginState.value = authRepository.login(email, password)
        }
    }

    fun loginWithGoogle(idToken: String) {
        _loginState.value = Resource.Loading
        viewModelScope.launch {
            _loginState.value = authRepository.loginWithGoogle(idToken)
        }
    }

    fun register(request: RegisterRequest) {
        _registerState.value = Resource.Loading
        viewModelScope.launch {
            _registerState.value = authRepository.register(request)
        }
    }

    fun forgotPassword(email: String) {
        _forgotPasswordState.value = Resource.Loading
        viewModelScope.launch {
            _forgotPasswordState.value = authRepository.forgotPassword(email)
        }
    }

    fun resetPassword(token: String, newPassword: String, checkTokenFirst: Boolean = false) {
        _resetPasswordState.value = Resource.Loading
        viewModelScope.launch {
            _resetPasswordState.value = authRepository.resetPassword(token, newPassword, checkTokenFirst)
        }
    }

    fun logout() {
        _logoutState.value = Resource.Loading
        viewModelScope.launch {
            _logoutState.value = authRepository.logout()
        }
    }

    fun deleteAccount() {
        _deleteAccountState.value = Resource.Loading
        viewModelScope.launch {
            _deleteAccountState.value = authRepository.deleteAccount()
        }
    }

    fun invalidateLocalSession() {
        viewModelScope.launch {
            authRepository.invalidateLocalSession()
        }
    }

    fun clearLoginState() { _loginState.value = null }
    fun clearRegisterState() { _registerState.value = null }
    fun clearForgotPasswordState() { _forgotPasswordState.value = null }
    fun clearResetPasswordState() { _resetPasswordState.value = null }
    fun clearLogoutState() { _logoutState.value = null }
    fun clearDeleteAccountState() { _deleteAccountState.value = null }
}
