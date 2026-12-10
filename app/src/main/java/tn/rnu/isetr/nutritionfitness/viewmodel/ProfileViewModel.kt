package tn.rnu.isetr.nutritionfitness.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import tn.rnu.isetr.nutritionfitness.data.local.UserEntity
import tn.rnu.isetr.nutritionfitness.data.remote.ProfileRequest
import tn.rnu.isetr.nutritionfitness.data.repository.ProfileRepository
import tn.rnu.isetr.nutritionfitness.model.Resource

class ProfileViewModel(
    private val profileRepository: ProfileRepository
) : ViewModel() {

    val profile: LiveData<UserEntity?> = profileRepository.profileFlow.asLiveData()

    private val _loadState = MutableLiveData<Resource<UserEntity>?>()
    val loadState: LiveData<Resource<UserEntity>?> = _loadState

    private val _updateState = MutableLiveData<Resource<UserEntity>?>()
    val updateState: LiveData<Resource<UserEntity>?> = _updateState

    fun refreshProfile() {
        _loadState.value = Resource.Loading
        viewModelScope.launch {
            _loadState.value = profileRepository.refreshProfile()
        }
    }

    fun updatePersonalInfo(nom: String, prenom: String, numTel: String) {
        _updateState.value = Resource.Loading
        viewModelScope.launch {
            val current = profileRepository.getCurrentCachedProfile()
            val request = ProfileRequest(
                nom = nom,
                prenom = prenom,
                dateNaissance = current?.dateNaissance.orEmpty(),
                poids = current?.poids ?: 0.0,
                taille = current?.taille ?: 0.0,
                sexe = current?.sexe?.ifBlank { "HOMME" } ?: "HOMME",
                objectif = current?.objectif?.ifBlank { "perdre_poids" } ?: "perdre_poids",
                numTel = numTel
            )
            _updateState.value = profileRepository.updateProfile(request)
        }
    }

    fun updatePhysicalInfo(dateNaissanceIso: String, poids: Double, taille: Double, sexe: String) {
        _updateState.value = Resource.Loading
        viewModelScope.launch {
            val current = profileRepository.getCurrentCachedProfile()
            val request = ProfileRequest(
                nom = current?.nom.orEmpty(),
                prenom = current?.prenom.orEmpty(),
                dateNaissance = dateNaissanceIso,
                poids = poids,
                taille = taille,
                sexe = sexe,
                objectif = current?.objectif?.ifBlank { "perdre_poids" } ?: "perdre_poids",
                numTel = current?.numTel.orEmpty()
            )
            _updateState.value = profileRepository.updateProfile(request)
        }
    }

    fun updateObjective(objectifCode: String) {
        _updateState.value = Resource.Loading
        viewModelScope.launch {
            val current = profileRepository.getCurrentCachedProfile()
            val request = ProfileRequest(
                nom = current?.nom.orEmpty(),
                prenom = current?.prenom.orEmpty(),
                dateNaissance = current?.dateNaissance.orEmpty(),
                poids = current?.poids ?: 0.0,
                taille = current?.taille ?: 0.0,
                sexe = current?.sexe?.ifBlank { "HOMME" } ?: "HOMME",
                objectif = objectifCode,
                numTel = current?.numTel.orEmpty()
            )
            _updateState.value = profileRepository.updateProfile(request)
        }
    }

    fun updateFullProfile(request: ProfileRequest) {
        _updateState.value = Resource.Loading
        viewModelScope.launch {
            _updateState.value = profileRepository.updateProfile(request)
        }
    }

    fun clearUpdateState() {
        _updateState.value = null
    }

    fun clearLoadState() {
        _loadState.value = null
    }
}
