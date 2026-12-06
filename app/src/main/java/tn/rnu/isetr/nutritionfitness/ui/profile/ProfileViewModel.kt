package tn.rnu.isetr.nutritionfitness.ui.profile

import androidx.lifecycle.*
import kotlinx.coroutines.launch
import tn.rnu.isetr.nutritionfitness.data.NetworkResult
import tn.rnu.isetr.nutritionfitness.data.local.UserEntity
import tn.rnu.isetr.nutritionfitness.data.repository.ProfileRepository

class ProfileViewModel(private val repository: ProfileRepository) : ViewModel() {

    // ── Load profile ──────────────────────────────────────────────────────────
    private val _profileState = MutableLiveData<NetworkResult<UserEntity>>()
    val profileState: LiveData<NetworkResult<UserEntity>> = _profileState

    fun loadProfile() {
        _profileState.value = NetworkResult.Loading
        viewModelScope.launch {
            _profileState.value = repository.getProfile()
        }
    }

    // ── Update profile ────────────────────────────────────────────────────────
    private val _updateState = MutableLiveData<NetworkResult<Unit>>()
    val updateState: LiveData<NetworkResult<Unit>> = _updateState

    fun updateProfile(
        nom: String, prenom: String, age: Int,
        poids: Double, taille: Double, sexe: String, objectif: String,
        numTel: String = ""
    ) {
        _updateState.value = NetworkResult.Loading
        viewModelScope.launch {
            _updateState.value = repository.updateProfile(
                nom, prenom, age, poids, taille, sexe, objectif, numTel
            )
        }
    }

    // ── Delete account ────────────────────────────────────────────────────────
    private val _deleteState = MutableLiveData<NetworkResult<Unit>>()
    val deleteState: LiveData<NetworkResult<Unit>> = _deleteState

    fun deleteAccount() {
        _deleteState.value = NetworkResult.Loading
        viewModelScope.launch {
            _deleteState.value = repository.deleteAccount()
        }
    }
}
